package com.reflect.launcher

/**
 * Process-local, main-thread only. Keep the visit through an interruption but
 * expose its ID only while the current Activity can safely accept a selection.
 * No Activity or state from a previous process is retained.
 */
internal class HomeSession {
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
        val changingConfigurations: Boolean = false
    )

    private var instanceId: Int? = null
    private var resumed = false
    private var focused = false
    private var screenOff = false
    private var eligible = false
    private var visit: Long? = null
    private var nextId = 1L

    fun currentSessionId(instance: Int): Long? =
        if (instance == instanceId && eligible) visit else null

    // Return a local diagnostic only when a boundary or evidence gap occurs.
    fun observe(o: Observation): String? {
        fun diagnostic(event: String, reason: String? = null): String {
            val fields = "event=$event pid=${o.pid} instanceId=${o.instanceId} " +
                "wallMs=${o.wallMs} elapsedRealtimeMs=${o.elapsedRealtimeMs}"
            val id = visit?.let { " sessionId=$it" }.orEmpty()
            return fields + id + (reason?.let { " reason=$it" }.orEmpty())
        }

        fun gap(reason: String) = diagnostic("sessionGap", reason)

        fun exit(reason: String): String? {
            eligible = false
            if (visit == null) return null
            val line = diagnostic("homeExit", reason)
            visit = null
            return line
        }

        val first = instanceId == null
        if (o.event == "onCreate") {
            instanceId = o.instanceId
            resumed = false
            focused = false
            eligible = false
            screenOff = false
        } else if (instanceId != o.instanceId) {
            return gap("staleInstance")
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
        }
        // The callback argument can lead or lag a focus snapshot.
        when (o.event) {
            "onWindowFocusChanged" -> focused = o.value == true
            "onResume", "onNewIntent" -> focused = o.windowFocus == true
            "onTopResumedActivityChanged" -> focused = o.value == true && o.windowFocus == true
        }

        eligible = false
        if (o.keyguardLocked == true || o.deviceLocked == true) {
            return exit("lock") ?: if (first) gap("processStart") else null
        }

        // Provisional C12 rule: a full stop after leaving Home closes the
        // visit. A configuration stop, pause or focus loss alone does not.
        if (o.event == "onStop" && !o.changingConfigurations && visit != null) {
            return exit("stopped")
        }
        if (first) return gap("processStart")
        if (o.event == "onDestroy") return gap("receiverDetached")
        if (o.event == "receiverRegistrationFailed" || o.event == "receiverUnregistrationFailed") {
            return gap(o.event)
        }
        if (o.event == "SCREEN_OFF") return gap("screenOffWithoutLockEvidence")

        if (o.interactive == null || o.keyguardLocked == null || o.deviceLocked == null ||
            (o.windowFocus == null && o.event != "onWindowFocusChanged")
        ) return gap("unknownState")

        if (!resumed || !focused || screenOff || !o.interactive) return null
        if (o.event != "onWindowFocusChanged" && o.windowFocus != true) return null
        // A wake broadcast can confirm unlock only with live foreground
        // evidence. Never infer entry just because the screen lit up.
        if (o.event == "SCREEN_ON") return null
        eligible = true
        if (visit != null) return null
        visit = nextId++
        return diagnostic("homeEntry")
    }
}
