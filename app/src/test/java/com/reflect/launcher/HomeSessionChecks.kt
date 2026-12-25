package com.reflect.launcher

import com.reflect.launcher.HomeSession.Observation
import com.reflect.launcher.HomeSession.SessionState

private var failures = 0

private fun check(name: String, condition: Boolean) {
    if (condition) {
        println("PASS: $name")
    } else {
        println("FAIL: $name")
        failures++
    }
}

private fun obs(
    event: String,
    value: Boolean? = null,
    interactive: Boolean? = null,
    keyguardLocked: Boolean? = null,
    deviceLocked: Boolean? = null,
    wallMs: Long = 1000,
    elapsedMs: Long = 1000,
    pid: Int = 1234,
    instanceId: Int = 1
): Observation = Observation(
    event = event,
    value = value,
    wallMs = wallMs,
    elapsedRealtimeMs = elapsedMs,
    pid = pid,
    instanceId = instanceId,
    windowFocus = null,
    interactive = interactive,
    keyguardLocked = keyguardLocked,
    deviceLocked = deviceLocked
)

private fun expectState(name: String, expected: SessionState) {
    check(name, HomeSession.currentState == expected)
}

private fun expectSessionId(name: String, expected: Long?) {
    check(name, HomeSession.currentSessionId == expected)
}

fun main() {
    HomeSession.reset()

    // T1: Initial state is IDLE with no session.
    expectState("T1 initial IDLE", SessionState.IDLE)
    expectSessionId("T1 initial null sessionId", null)

    // T2: onCreate with interactive + unlocked starts a session.
    HomeSession.observe(obs("onCreate", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T2 onCreate -> ACTIVE", SessionState.ACTIVE)
    val sid1 = HomeSession.currentSessionId!!
    check("T2 sessionId non-null", sid1 > 0)

    // T3: onNewIntent (repeated Home) while active keeps same session.
    HomeSession.observe(obs("onNewIntent", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T3 onNewIntent stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T3 same sessionId", sid1)

    // T4: focus-only loss and regain does not split the session.
    HomeSession.observe(obs("onWindowFocusChanged", value = false, interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T4 focus lost stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T4 same sessionId after focus lost", sid1)
    HomeSession.observe(obs("onWindowFocusChanged", value = true, interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T4 focus regained stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T4 same sessionId after focus regained", sid1)

    // T5: SCREEN_OFF while interactive does not end the session.
    HomeSession.observe(obs("SCREEN_OFF", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T5 SCREEN_OFF interactive stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T5 same sessionId after SCREEN_OFF", sid1)

    // T6: SCREEN_ON while locked flags still true does not start/restart a session.
    HomeSession.observe(obs("SCREEN_ON", interactive = true, keyguardLocked = true, deviceLocked = true))
    expectState("T6 SCREEN_ON locked stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T6 same sessionId after SCREEN_ON locked", sid1)

    // T7: USER_PRESENT alone does not change the session.
    HomeSession.observe(obs("USER_PRESENT", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T7 USER_PRESENT stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T7 same sessionId after USER_PRESENT", sid1)

    // T8: recreation (onDestroy then onCreate) keeps the same session.
    HomeSession.observe(obs("onDestroy", interactive = true, keyguardLocked = false, deviceLocked = false))
    HomeSession.observe(obs("onCreate", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T8 recreation stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T8 same sessionId after recreation", sid1)

    // T9: Lock ends the session.
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = true, deviceLocked = false))
    expectState("T9 lock -> IDLE", SessionState.IDLE)
    expectSessionId("T9 sessionId cleared", null)

    // T10: After lock, unlock directly into Home starts a new session with distinct ID.
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T10 unlock into Home -> ACTIVE", SessionState.ACTIVE)
    val sid2 = HomeSession.currentSessionId!!
    check("T10 new sessionId non-null", sid2 > 0)
    check("T10 distinct sessionId", sid2 != sid1)

    // T11: Unlock into another app is not a Home entry (no Home foreground event).
    HomeSession.reset()
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = false, deviceLocked = false))
    val sid3 = HomeSession.currentSessionId!!
    // A non-Home event with unlocked state while active: no transition (stays ACTIVE).
    HomeSession.observe(obs("onPause", interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T11 onPause stays ACTIVE", SessionState.ACTIVE)
    expectSessionId("T11 same sessionId after onPause", sid3)

    // T12: Unknown readings never fabricate a start.
    HomeSession.reset()
    HomeSession.observe(obs("onCreate", interactive = null, keyguardLocked = null, deviceLocked = null))
    expectState("T12 unknown readings stay IDLE", SessionState.IDLE)
    expectSessionId("T12 unknown readings null sessionId", null)

    // T13: Entry requires interactive == true, not just any foreground event.
    HomeSession.reset()
    HomeSession.observe(obs("onResume", interactive = false, keyguardLocked = false, deviceLocked = false))
    expectState("T13 non-interactive entry stays IDLE", SessionState.IDLE)
    expectSessionId("T13 non-interactive null sessionId", null)

    // T14: Entry requires keyguardLocked == false.
    HomeSession.reset()
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = true, deviceLocked = false))
    expectState("T14 keyguard locked stays IDLE", SessionState.IDLE)
    expectSessionId("T14 keyguard locked null sessionId", null)

    // T15: Entry requires deviceLocked == false.
    HomeSession.reset()
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = false, deviceLocked = true))
    expectState("T15 device locked stays IDLE", SessionState.IDLE)
    expectSessionId("T15 device locked null sessionId", null)

    // T16: Distinct session IDs within a process.
    HomeSession.reset()
    HomeSession.observe(obs("onCreate", interactive = true, keyguardLocked = false, deviceLocked = false))
    val a = HomeSession.currentSessionId!!
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = true, deviceLocked = false))
    HomeSession.observe(obs("onResume", interactive = true, keyguardLocked = false, deviceLocked = false))
    val b = HomeSession.currentSessionId!!
    check("T16 distinct IDs", a != b)

    // T17: onTopResumedActivityChanged(true) can start a session.
    HomeSession.reset()
    HomeSession.observe(obs("onTopResumedActivityChanged", value = true, interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T17 topResumed true -> ACTIVE", SessionState.ACTIVE)
    check("T17 topResumed true non-null sessionId", HomeSession.currentSessionId != null)

    // T18: onTopResumedActivityChanged(false) does not start a session.
    HomeSession.reset()
    HomeSession.observe(obs("onTopResumedActivityChanged", value = false, interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T18 topResumed false stays IDLE", SessionState.IDLE)

    // T19: onWindowFocusChanged(true) can start a session from IDLE.
    HomeSession.reset()
    HomeSession.observe(obs("onWindowFocusChanged", value = true, interactive = true, keyguardLocked = false, deviceLocked = false))
    expectState("T19 focus gained -> ACTIVE", SessionState.ACTIVE)

    // T20: No-selection exit — session ends on lock even without any tap.
    HomeSession.reset()
    HomeSession.observe(obs("onCreate", interactive = true, keyguardLocked = false, deviceLocked = false))
    val pre = HomeSession.currentSessionId
    HomeSession.observe(obs("onPause", interactive = true, keyguardLocked = true, deviceLocked = false))
    expectState("T20 lock exit -> IDLE", SessionState.IDLE)
    expectSessionId("T20 no-selection exit clears sessionId", null)
    check("T20 session existed before exit", pre != null)

    HomeSession.reset()
    println()
    if (failures == 0) {
        println("ALL CHECKS PASSED")
    } else {
        println("$failures CHECK(S) FAILED")
        System.exit(1)
    }
}
