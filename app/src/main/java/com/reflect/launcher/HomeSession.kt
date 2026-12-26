package com.reflect.launcher

import java.util.TimeZone

/**
 * Process-local, main-thread only. Keep the visit through an interruption but
 * expose its ID only while the current Activity can safely accept a selection.
 * No Activity or state from a previous process is retained.
 */
internal class HomeSession(
    val processRunId: String = generateProcessRunId()
) {
    data class Observation(
        val event: String,
        val value: Boolean?,
        val wallMs: Long,
        val elapsedRealtimeMs: Long,
        val pid: Int,
        val instanceId: Int,
        val windowFocus: Boolean?,
        val interactive: Boolean?,
        val keyguardLocked: Boolean?,
        val deviceLocked: Boolean?,
        val changingConfigurations: Boolean = false,
        val isFinishing: Boolean = false,
        val timezoneId: String = TimeZone.getDefault().id,
        val utcOffsetMs: Int = TimeZone.getDefault().getOffset(wallMs),
        val bootCount: Int? = null
    )

    private var instanceId: Int? = null
    private var resumed = false
    private var focused = false
    private var screenOff = false
    private var eligible = false
    private var visit: Long? = null
    private var nextSeq = 1L
    private val visitGapFlags = LinkedHashSet<String>()

    fun sessionKey(seq: Long): String = "$processRunId:$seq"

    fun currentSessionId(instance: Int): Long? =
        if (instance == instanceId && eligible) visit else null

    fun currentSessionKey(instance: Int): String? =
        currentSessionId(instance)?.let { sessionKey(it) }

    // Return a local diagnostic only when a boundary or evidence gap occurs.
    fun observe(o: Observation): String? = observeEvent(o)?.diagnostic

    fun observeEvent(o: Observation): SessionObservationResult? {
        fun diagnostic(event: String, includeSession: Boolean = true, reason: String? = null): String {
            val fields = "event=$event pid=${o.pid} instanceId=${o.instanceId} " +
                "wallMs=${o.wallMs} elapsedRealtimeMs=${o.elapsedRealtimeMs}"
            val id = if (includeSession) {
                visit?.let { " sessionId=$it sessionKey=${sessionKey(it)}" }.orEmpty()
            } else {
                ""
            }
            return fields + id + (reason?.let { " reason=$it" }.orEmpty())
        }

        fun gap(reason: String, includeSession: Boolean = true): SessionObservationResult {
            val seq = if (includeSession) visit else null
            if (seq != null) visitGapFlags.add(reason)
            val boundary = SessionBoundaryEvent.Gap(
                processRunId = processRunId,
                sessionSeq = seq,
                sessionKey = seq?.let { sessionKey(it) },
                wallMs = o.wallMs,
                elapsedRealtimeMs = o.elapsedRealtimeMs,
                timezoneId = o.timezoneId,
                utcOffsetMs = o.utcOffsetMs,
                bootCount = o.bootCount,
                code = reason,
                pid = o.pid,
                instanceId = o.instanceId
            )
            return SessionObservationResult(
                diagnostic("sessionGap", includeSession = includeSession, reason = reason),
                boundary
            )
        }

        fun exit(reason: String): SessionObservationResult? {
            eligible = false
            val seq = visit ?: return null
            val boundary = SessionBoundaryEvent.Exit(
                processRunId = processRunId,
                sessionSeq = seq,
                sessionKey = sessionKey(seq),
                wallMs = o.wallMs,
                elapsedRealtimeMs = o.elapsedRealtimeMs,
                timezoneId = o.timezoneId,
                utcOffsetMs = o.utcOffsetMs,
                bootCount = o.bootCount,
                terminationReason = reason,
                exitInstanceId = o.instanceId,
                gapFlags = visitGapFlags.toList()
            )
            val line = diagnostic("homeExit", reason = reason)
            visit = null
            visitGapFlags.clear()
            return SessionObservationResult(line, boundary)
        }

        val first = instanceId == null
        if (o.event == "onCreate") {
            instanceId = o.instanceId
            resumed = false
            focused = false
            eligible = false
            screenOff = false
        } else if (instanceId != o.instanceId) {
            // F1: a stale instance must never attach the newer instance's active visit.
            return gap(SessionGapCodes.STALE_INSTANCE, includeSession = false)
        }

        when (o.event) {
            "onResume" -> {
                resumed = true
                if (o.interactive == true) screenOff = false
            }
            "onPause", "onStop", "onDestroy" -> {
                resumed = false
                focused = false
            }
            "SCREEN_OFF" -> {
                screenOff = true
                focused = false
            }
            "SCREEN_ON" -> screenOff = false
            "USER_PRESENT" -> {
                // F4: USER_PRESENT can confirm unlock when SCREEN_ON was missed.
                // Clear only on explicit unlocked evidence; entry gating stays strict.
                if (o.keyguardLocked == false && o.deviceLocked == false) screenOff = false
            }
        }
        // The callback argument can lead or lag a focus snapshot.
        when (o.event) {
            "onWindowFocusChanged" -> focused = o.value == true
            "onResume", "onNewIntent" -> focused = o.windowFocus == true
            "onTopResumedActivityChanged" -> focused = o.value == true && o.windowFocus == true
        }

        eligible = false
        if (o.keyguardLocked == true || o.deviceLocked == true) {
            if (o.event == SessionGapCodes.RECEIVER_UNREGISTRATION_FAILED) {
                val failure = gap(o.event)
                val lockExit = exit(SessionTerminationReasons.LOCK) ?: return failure
                return lockExit.copy(additionalGap = failure.boundaryEvent as SessionBoundaryEvent.Gap)
            }
            return exit(SessionTerminationReasons.LOCK) ?: if (first) gap(SessionGapCodes.PROCESS_START) else null
        }

        // Provisional C12 rule: a full stop after leaving Home closes the
        // visit. A configuration stop, pause or focus loss alone does not.
        if (o.event == "onStop" && !o.changingConfigurations && visit != null) {
            return exit(SessionTerminationReasons.STOPPED)
        }
        // F2 (provisional until Build 004 C12 trace review): a non-configuration
        // destroy with no prior stop closes any open visit instead of leaking it.
        if (o.event == "onDestroy" && !o.changingConfigurations && visit != null) {
            return exit(SessionTerminationReasons.DESTROYED_WITHOUT_STOP)
        }
        if (first) return gap(SessionGapCodes.PROCESS_START)
        if (o.event == "onDestroy") return gap(SessionGapCodes.RECEIVER_DETACHED)
        if (o.event == "receiverRegistrationFailed" || o.event == "receiverUnregistrationFailed") {
            return gap(o.event)
        }
        if (o.event == "SCREEN_OFF") return gap(SessionGapCodes.SCREEN_OFF_WITHOUT_LOCK_EVIDENCE)

        if (o.interactive == null || o.keyguardLocked == null || o.deviceLocked == null ||
            (o.windowFocus == null && o.event != "onWindowFocusChanged")
        ) return gap(SessionGapCodes.UNKNOWN_STATE)

        if (!resumed || !focused || screenOff || !o.interactive) return null
        if (o.event != "onWindowFocusChanged" && o.windowFocus != true) return null
        // A wake broadcast can confirm unlock only with live foreground
        // evidence. Never infer entry just because the screen lit up.
        if (o.event == "SCREEN_ON") return null
        eligible = true
        if (visit != null) return null
        val seq = nextSeq++
        visit = seq
        visitGapFlags.clear()
        val boundary = SessionBoundaryEvent.Entry(
            processRunId = processRunId,
            sessionSeq = seq,
            sessionKey = sessionKey(seq),
            wallMs = o.wallMs,
            elapsedRealtimeMs = o.elapsedRealtimeMs,
            timezoneId = o.timezoneId,
            utcOffsetMs = o.utcOffsetMs,
            bootCount = o.bootCount,
            entryInstanceId = o.instanceId
        )
        return SessionObservationResult(diagnostic("homeEntry"), boundary)
    }
}
