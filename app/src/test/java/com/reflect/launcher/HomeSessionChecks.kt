package com.reflect.launcher

/** Synthetic JVM checks. Each fixture owns a separate simulated process. */
private class Visit(private val pid: Int = 77) {
    val sessions = HomeSession()
    var instance = 1
    val id get() = sessions.currentSessionId(instance)
    val events = mutableListOf<String>()
    var time = 100L

    fun send(
        event: String, value: Boolean? = null, focus: Boolean? = true,
        interactive: Boolean? = true, keyguard: Boolean? = false, device: Boolean? = false,
        changing: Boolean = false, source: Int = instance
    ): String? {
        time++
        val observation = HomeSession.Observation(
            event, value, 9000L + time, time, pid, source, focus, interactive, keyguard, device, changing
        )
        return sessions.observe(observation)?.also { line ->
            check("wallMs=${time + 9000} elapsedRealtimeMs=$time" in line) { line }
            check("pid=$pid instanceId=$source " in line) { line }
            events.add(line)
        }
    }

    fun create() {
        check(send("onCreate", focus = false)?.endsWith("reason=processStart") == true)
        check(id == null)
    }

    fun enter(expected: Long) {
        check(send("onStart", focus = false) == null)
        check(send("onNewIntent", focus = false) == null)
        check(send("onResume", focus = false) == null)
        check(send("onTopResumedActivityChanged", true, focus = false) == null)
        check(id == null)
        check(send("onWindowFocusChanged", true, focus = false) ==
            "event=homeEntry pid=$pid instanceId=$instance wallMs=${9000 + time} elapsedRealtimeMs=$time sessionId=$expected")
        check(id == expected)
    }

    fun expectExit(line: String?, expected: Long, reason: String) {
        check(line?.startsWith("event=homeExit ") == true &&
            line.endsWith("sessionId=$expected reason=$reason")) { "Unexpected exit $line" }
        check(id == null)
    }
}

fun main() {
    // Return from Settings with and without taps looks identical to the session machine.
    for (focusFirst in listOf(true, false)) with(Visit()) {
        create()
        enter(1)
        repeat(3) {
            check(send("onNewIntent") == null && id == 1L)
            check(send("onWindowFocusChanged", false) == null && id == null)
            check(send("onWindowFocusChanged", true) == null && id == 1L)
        }
        if (focusFirst) send("onWindowFocusChanged", false)
        check(send("onPause") == null && id == null)
        if (!focusFirst) send("onWindowFocusChanged", false)
        check(send("onWindowFocusChanged", true) == null && id == null)
        expectExit(send("onStop"), 1, "stopped")
        check(send("onStop") == null)
        check(send("USER_PRESENT") == null && id == null)
        enter(2)
        check(events.count { it.startsWith("event=homeEntry ") } == 2)
        check(events.count { it.startsWith("event=homeExit ") } == 1)
    }

    with(Visit()) {
        create()
        enter(1)
        check(send("SCREEN_OFF")?.endsWith("reason=screenOffWithoutLockEvidence") == true)
        check(id == null)
        expectExit(send("SCREEN_ON", keyguard = true, device = true), 1, "lock")
        check(send("USER_PRESENT") == null && id == null)
        check(send("onWindowFocusChanged", true)?.startsWith("event=homeEntry ") == true)
        check(id == 2L)
        expectExit(send("onPause", device = true), 2, "lock")
        check(send("onStop", keyguard = true) == null)
        check(send("USER_PRESENT") == null && id == null)
        enter(3)
    }

    with(Visit()) {
        create()
        // Lock flags can clear after focus returns during direct unlock.
        check(send("onResume", keyguard = true) == null)
        check(send("onWindowFocusChanged", true, keyguard = true) == null)
        check(send("USER_PRESENT")?.startsWith("event=homeEntry ") == true)
        check(id == 1L)
        check(send("onPause") == null && id == null)
        check(send("onResume") == null && id == 1L)
        repeat(2) {
            val old = instance
            send("onPause")
            check(send("onStop", changing = true) == null)
            check(send("onDestroy")?.endsWith("reason=receiverDetached") == true)
            instance++
            check(send("onCreate") == null && id == null)
            check(send("onStart") == null)
            check(send("onResume") == null && id == 1L)
            check(send("onStop", source = old)?.endsWith("reason=staleInstance") == true)
            check(id == 1L && sessions.currentSessionId(old) == null)
        }
        check(events.count { it.startsWith("event=homeEntry ") } == 1)
        check(events.none { it.startsWith("event=homeExit ") })
    }

    with(Visit()) {
        create()
        check(send("onWindowFocusChanged", true) == null)
        check(send("onTopResumedActivityChanged", true) == null)
        check(send("onResume", interactive = false) == null)
        check(send("onResume", focus = null)?.endsWith("reason=unknownState") == true)
        check(send("onResume", interactive = null)?.endsWith("reason=unknownState") == true)
        check(send("onResume", keyguard = null)?.endsWith("reason=unknownState") == true)
        check(send("onResume", device = null)?.endsWith("reason=unknownState") == true)
        check(send("receiverRegistrationFailed")?.endsWith("reason=receiverRegistrationFailed") == true)
        check(id == null)
        enter(1)
        check(send("onNewIntent", device = null)?.endsWith("reason=unknownState") == true)
        check(id == null)
        check(send("onWindowFocusChanged", true) == null && id == 1L)
        // Process disappears without an exit. No inherited ID or fabricated exit.
        with(Visit(pid = 88)) {
            create()
            enter(1)
            check(events.none { it.startsWith("event=homeExit ") })
        }
    }
    println("HomeSessionChecks: PASS")
}
