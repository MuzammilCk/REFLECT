package com.reflect.launcher

import java.util.UUID

// Pure-Kotlin session boundary contract shared with Wave 2 persistence.
// No Android imports; every helper is JVM-testable.

internal fun generateProcessRunId(provider: () -> String = { UUID.randomUUID().toString() }): String =
    provider()

internal object SessionGapCodes {
    const val PROCESS_START = "processStart"
    const val STALE_INSTANCE = "staleInstance"
    const val RECEIVER_DETACHED = "receiverDetached"
    const val RECEIVER_REGISTRATION_FAILED = "receiverRegistrationFailed"
    const val RECEIVER_UNREGISTRATION_FAILED = "receiverUnregistrationFailed"
    const val SCREEN_OFF_WITHOUT_LOCK_EVIDENCE = "screenOffWithoutLockEvidence"
    const val UNKNOWN_STATE = "unknownState"
}

internal object SessionTerminationReasons {
    const val LOCK = "lock"
    const val STOPPED = "stopped"
    const val DESTROYED_WITHOUT_STOP = "destroyedWithoutStop"
    const val PROCESS_GAP = "processGap"
}

internal data class SessionObservationResult(
    val diagnostic: String?,
    val boundaryEvent: SessionBoundaryEvent? = null,
    // A receiver failure can coincide with a lock exit on the same observation.
    val additionalGap: SessionBoundaryEvent.Gap? = null
)

internal sealed interface SessionBoundaryEvent {
    val processRunId: String
    val sessionSeq: Long?
    val sessionKey: String?
    val wallMs: Long
    val elapsedRealtimeMs: Long
    val timezoneId: String
    val utcOffsetMs: Int
    val bootCount: Int?

    data class Entry(
        override val processRunId: String,
        override val sessionSeq: Long,
        override val sessionKey: String,
        override val wallMs: Long,
        override val elapsedRealtimeMs: Long,
        override val timezoneId: String,
        override val utcOffsetMs: Int,
        override val bootCount: Int?,
        val entryInstanceId: Int
    ) : SessionBoundaryEvent

    data class Exit(
        override val processRunId: String,
        override val sessionSeq: Long,
        override val sessionKey: String,
        override val wallMs: Long,
        override val elapsedRealtimeMs: Long,
        override val timezoneId: String,
        override val utcOffsetMs: Int,
        override val bootCount: Int?,
        val terminationReason: String,
        val exitInstanceId: Int?,
        val gapFlags: List<String>
    ) : SessionBoundaryEvent

    data class Gap(
        override val processRunId: String,
        override val sessionSeq: Long?,
        override val sessionKey: String?,
        override val wallMs: Long,
        override val elapsedRealtimeMs: Long,
        override val timezoneId: String,
        override val utcOffsetMs: Int,
        override val bootCount: Int?,
        val code: String,
        val pid: Int,
        val instanceId: Int
    ) : SessionBoundaryEvent
}

// Raw ReflectHome line formatter. Keeps the Build 001/002 fields and appends
// configuration/finish flags only on onStop and onDestroy (F5).
internal fun formatRawEventLine(
    wallMs: Long,
    elapsedRealtimeMs: Long,
    pid: Int,
    instanceId: Int,
    event: String,
    value: Boolean?,
    windowFocus: Boolean?,
    interactive: Boolean?,
    keyguardLocked: Boolean?,
    deviceLocked: Boolean?,
    changingConfigurations: Boolean = false,
    isFinishing: Boolean = false
): String {
    val argument = if (value == null) "" else " value=$value"
    val base = "wallMs=$wallMs elapsedRealtimeMs=$elapsedRealtimeMs pid=$pid " +
        "instanceId=$instanceId event=$event$argument windowFocus=${windowFocus ?: "unknown"} " +
        "interactive=${interactive ?: "unknown"} keyguardLocked=${keyguardLocked ?: "unknown"} " +
        "deviceLocked=${deviceLocked ?: "unknown"}"
    return if (event == "onStop" || event == "onDestroy") {
        "$base changingConfigurations=$changingConfigurations isFinishing=$isFinishing"
    } else {
        base
    }
}
