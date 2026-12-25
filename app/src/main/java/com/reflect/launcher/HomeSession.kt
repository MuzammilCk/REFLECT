package com.reflect.launcher

/**
 * In-memory Home session state machine.
 *
 * Pure Kotlin — no Android imports — so transition logic is testable on the JVM
 * without Android. One observation is processed per event; no Logcat parsing.
 *
 * Boundaries are conservative per spec §4 and the recorded C12 observations:
 *   - A Home opportunity starts when Home is visible, interactive and unlocked as a
 *     new interaction; entry is timestamped at qualifying Home evidence, never at tap.
 *   - Lock (deviceLocked or keyguardLocked) ends the opportunity.
 *   - Repeated Home, callback bursts, scroll, rotation, recreation, focus-only
 *     loss/regain, SCREEN_ON/OFF and USER_PRESENT alone do not split visits.
 *   - Unknown/unavailable readings never fabricate a start, end or selection.
 */
object HomeSession {

    enum class SessionState { IDLE, ACTIVE }

    /** One observation fed from ProbeLog per recorded event. */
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
        val deviceLocked: Boolean?
    )

    /** Result of processing one observation. Null when no boundary is crossed. */
    data class Transition(
        val from: SessionState,
        val to: SessionState,
        val sessionId: Long?,
        val reason: String?
    )

    private var state: SessionState = SessionState.IDLE
    private var sessionId: Long? = null
    private var nextSessionId: Long = 1

    /** Current eligible opportunity ID, or null if no safe association exists. */
    val currentSessionId: Long? get() = sessionId

    /** Current state, exposed for synthetic JVM checks. */
    val currentState: SessionState get() = state

    /**
     * Process one observation and return any state transition. Callable on the main thread.
     */
    fun observe(obs: Observation): Transition? {
        val from = state
        return when (state) {
            SessionState.IDLE -> {
                if (isHomeEntry(obs)) {
                    startSession(obs)
                    Transition(SessionState.IDLE, SessionState.ACTIVE, sessionId, "homeEntry")
                } else {
                    null
                }
            }
            SessionState.ACTIVE -> {
                if (isLock(obs)) {
                    endSession(obs)
                    Transition(SessionState.ACTIVE, SessionState.IDLE, null, "lock")
                } else {
                    null
                }
            }
        }
    }

    private fun isHomeEntry(obs: Observation): Boolean {
        return obs.interactive == true
            && obs.keyguardLocked == false
            && obs.deviceLocked == false
            && isHomeForegroundEvent(obs.event, obs.value)
    }

    private fun isHomeForegroundEvent(event: String, value: Boolean?): Boolean {
        return when (event) {
            "onCreate", "onResume", "onNewIntent" -> true
            "onWindowFocusChanged" -> value == true
            "onTopResumedActivityChanged" -> value == true
            else -> false
        }
    }

    private fun isLock(obs: Observation): Boolean {
        return obs.deviceLocked == true || obs.keyguardLocked == true
    }

    private fun startSession(obs: Observation) {
        state = SessionState.ACTIVE
        sessionId = nextSessionId
        nextSessionId += 1
    }

    private fun endSession(obs: Observation) {
        state = SessionState.IDLE
        sessionId = null
    }

    /** Reset all state. Synthetic checks only. */
    fun reset() {
        state = SessionState.IDLE
        sessionId = null
        nextSessionId = 1
    }
}
