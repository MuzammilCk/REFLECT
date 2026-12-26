package com.reflect.launcher

/** Synthetic JVM checks. Each fixture owns a separate simulated process. */
private class Visit(private val pid: Int = 77, processRunId: String? = null) {
    val sessions = if (processRunId == null) HomeSession() else HomeSession(processRunId = processRunId)
    var instance = 1
    val id get() = sessions.currentSessionId(instance)
    val events = mutableListOf<String>()
    val outputs = mutableListOf<SessionObservationResult>()
    var time = 100L

    fun key(seq: Long) = "${sessions.processRunId}:$seq"

    fun send(
        event: String, value: Boolean? = null, focus: Boolean? = true,
        interactive: Boolean? = true, keyguard: Boolean? = false, device: Boolean? = false,
        changing: Boolean = false, source: Int = instance, finishing: Boolean = false,
        timezoneId: String = "UTC", utcOffsetMs: Int = 0, bootCount: Int? = null
    ): String? {
        time++
        val observation = HomeSession.Observation(
            event, value, 9000L + time, time, pid, source, focus, interactive, keyguard, device,
            changing, finishing, timezoneId, utcOffsetMs, bootCount
        )
        val result = sessions.observeEvent(observation) ?: return null
        outputs.add(result)
        val line = result.diagnostic ?: return null
        check("wallMs=${time + 9000} elapsedRealtimeMs=$time" in line) { line }
        check("pid=$pid instanceId=$source " in line) { line }
        events.add(line)
        return line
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
            "event=homeEntry pid=$pid instanceId=$instance wallMs=${9000 + time} elapsedRealtimeMs=$time " +
            "sessionId=$expected sessionKey=${key(expected)}")
        check(id == expected)
        check(sessions.currentSessionKey(instance) == key(expected))
    }

    fun expectExit(line: String?, expected: Long, reason: String) {
        check(line?.startsWith("event=homeExit ") == true &&
            line.endsWith("sessionId=$expected sessionKey=${key(expected)} reason=$reason")) {
            "Unexpected exit $line"
        }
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
            // F2: a configuration-change onDestroy carries changingConfigurations=true
            // and preserves the visit with a receiverDetached gap.
            check(send("onDestroy", changing = true)?.endsWith("reason=receiverDetached") == true)
            val detached = outputs.last().boundaryEvent as SessionBoundaryEvent.Gap
            check(detached.code == SessionGapCodes.RECEIVER_DETACHED &&
                detached.sessionSeq == 1L && detached.sessionKey == key(1))
            instance++
            check(send("onCreate") == null && id == null)
            check(send("onStart") == null)
            check(send("onResume") == null && id == 1L)
            // F1: staleInstance gap carries no sessionId/sessionKey even while visit 1 is active.
            val stale = send("onStop", source = old)
            check(stale != null && stale.endsWith("reason=staleInstance")) { "Unexpected stale gap $stale" }
            check("sessionId=" !in stale && "sessionKey=" !in stale) { "Stale gap leaked a session: $stale" }
            val staleGap = outputs.last().boundaryEvent as SessionBoundaryEvent.Gap
            check(staleGap.code == SessionGapCodes.STALE_INSTANCE &&
                staleGap.sessionSeq == null && staleGap.sessionKey == null)
            check(id == 1L && sessions.currentSessionId(old) == null)
        }
        check(events.count { it.startsWith("event=homeEntry ") } == 1)
        check(events.none { it.startsWith("event=homeExit ") })
    }

    // F2: non-configuration onDestroy without a prior onStop closes the visit and
    // leaves no ghost visit for the next instance.
    with(Visit()) {
        create()
        enter(1)
        val line = send("onDestroy", finishing = true)
        val exitLine = line ?: error("Missing destroyedWithoutStop exit")
        check(exitLine.startsWith("event=homeExit ")) { exitLine }
        check(exitLine.endsWith("reason=destroyedWithoutStop")) { exitLine }
        check("sessionId=1 sessionKey=${key(1)}" in exitLine) { exitLine }
        check(id == null)
        val exit = outputs.last().boundaryEvent as SessionBoundaryEvent.Exit
        check(exit.terminationReason == SessionTerminationReasons.DESTROYED_WITHOUT_STOP)
        check(exit.sessionSeq == 1L && exit.sessionKey == key(1))
        check(exit.exitInstanceId == 1)
        instance = 2
        check(send("onCreate", focus = false) == null && id == null)
        enter(2)
        check(events.count { it.startsWith("event=homeExit ") } == 1)
        check(events.count { it.startsWith("event=homeEntry ") } == 2)
    }

    // F4: USER_PRESENT clears screenOff on explicit unlock even when SCREEN_ON was missed.
    with(Visit()) {
        create()
        enter(1)
        check(send("SCREEN_OFF")?.endsWith("reason=screenOffWithoutLockEvidence") == true)
        check(events.none { it.startsWith("event=homeExit ") })
        check(id == null)
        // USER_PRESENT while still non-interactive emits no entry but clears screenOff.
        check(send("USER_PRESENT", interactive = false) == null && id == null)
        // A later focus change with interactive=true resumes the visit without onResume clearing screenOff.
        check(send("onWindowFocusChanged", true, interactive = true, focus = false) == null && id == 1L)
        expectExit(send("onStop"), 1, "stopped")
        val exit = outputs.last().boundaryEvent as SessionBoundaryEvent.Exit
        check(exit.gapFlags == listOf(SessionGapCodes.SCREEN_OFF_WITHOUT_LOCK_EVIDENCE))
    }

    // F4: SCREEN_ON alone never creates or resumes a Home entry.
    with(Visit()) {
        create()
        enter(1)
        check(send("SCREEN_OFF")?.endsWith("reason=screenOffWithoutLockEvidence") == true)
        check(send("SCREEN_ON") == null && id == null)
        check(id == null)
    }

    // F5: configuration and finish flags propagate through Observation and the raw line helper.
    val observation = HomeSession.Observation(
        "onStop", null, 1L, 2L, 3, 4, true, true, false, false,
        changingConfigurations = true, isFinishing = true,
        timezoneId = "Asia/Karachi", utcOffsetMs = 18_000_000, bootCount = 5
    )
    check(observation.changingConfigurations && observation.isFinishing)
    check(observation.timezoneId == "Asia/Karachi" &&
        observation.utcOffsetMs == 18_000_000 && observation.bootCount == 5)
    val stopLine = formatRawEventLine(
        10L, 20L, 30, 40, "onStop", null, true, false, false, false,
        changingConfigurations = true, isFinishing = false
    )
    check(stopLine.endsWith("changingConfigurations=true isFinishing=false")) { stopLine }
    val destroyLine = formatRawEventLine(
        10L, 20L, 30, 40, "onDestroy", null, true, false, false, false,
        changingConfigurations = false, isFinishing = true
    )
    check(destroyLine.endsWith("changingConfigurations=false isFinishing=true")) { destroyLine }
    val resumeLine = formatRawEventLine(
        10L, 20L, 30, 40, "onResume", null, true, true, false, false,
        changingConfigurations = false, isFinishing = false
    )
    check("changingConfigurations" !in resumeLine && "isFinishing" !in resumeLine) { resumeLine }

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

    // Durable process-scoped IDs: distinct processRunId and sessionKey even at sessionSeq 1.
    val generatedA = generateProcessRunId()
    val generatedB = generateProcessRunId()
    check(generatedA.isNotBlank() && generatedB.isNotBlank() && generatedA != generatedB)

    var keyA: String? = null
    with(Visit(processRunId = generateProcessRunId { "run-a" })) {
        create()
        enter(1)
        keyA = sessions.currentSessionKey(instance)
        check(sessions.processRunId == "run-a" && keyA == "run-a:1")
    }
    var keyB: String? = null
    with(Visit(processRunId = generateProcessRunId { "run-b" })) {
        create()
        enter(1)
        keyB = sessions.currentSessionKey(instance)
        check(sessions.processRunId == "run-b" && keyB == "run-b:1")
    }
    check(keyA != null && keyB != null && keyA != keyB)

    // Large wall-clock jump does not collide or crash.
    with(Visit(processRunId = "run-clock")) {
        create()
        time = 1_700_000_000_000L
        enter(1)
        expectExit(send("onStop"), 1, "stopped")
    }

    // Timezone/offset/nullable bootCount are preserved; a no-selection visit emits Entry and Exit.
    with(Visit(processRunId = "run-meta")) {
        create()
        check(send("onStart", focus = false, timezoneId = "Asia/Karachi",
            utcOffsetMs = 18_000_000, bootCount = 5) == null)
        check(send("onNewIntent", focus = false) == null)
        check(send("onResume", focus = false) == null)
        check(send("onTopResumedActivityChanged", true, focus = false) == null)
        check(send("onWindowFocusChanged", true, focus = false,
            timezoneId = "Asia/Karachi", utcOffsetMs = 18_000_000, bootCount = 5) != null)
        val entry = outputs.last().boundaryEvent as SessionBoundaryEvent.Entry
        check(entry.sessionSeq == 1L && entry.sessionKey == "run-meta:1")
        check(entry.processRunId == "run-meta" && entry.entryInstanceId == instance)
        check(entry.timezoneId == "Asia/Karachi" &&
            entry.utcOffsetMs == 18_000_000 && entry.bootCount == 5)
        val exitLine = send("onStop", timezoneId = "Asia/Karachi",
            utcOffsetMs = 18_000_000, bootCount = null)
        check(exitLine?.endsWith("reason=stopped") == true)
        val exit = outputs.last().boundaryEvent as SessionBoundaryEvent.Exit
        check(exit.sessionSeq == 1L && exit.sessionKey == "run-meta:1")
        check(exit.terminationReason == SessionTerminationReasons.STOPPED)
        check(exit.timezoneId == "Asia/Karachi" &&
            exit.utcOffsetMs == 18_000_000 && exit.bootCount == null)
        check(exit.gapFlags.isEmpty())
        check(outputs.count { it.boundaryEvent is SessionBoundaryEvent.Entry } == 1)
        check(outputs.count { it.boundaryEvent is SessionBoundaryEvent.Exit } == 1)
    }

    for ((keyguard, device) in listOf(true to false, false to true, true to true)) {
        with(Visit()) {
            create()
            enter(1)
            expectExit(send("receiverUnregistrationFailed", keyguard = keyguard, device = device), 1, "lock")
            val result = outputs.last()
            val gap = checkNotNull(result.additionalGap)
            check(gap.code == SessionGapCodes.RECEIVER_UNREGISTRATION_FAILED && gap.sessionKey == key(1))
            check((result.boundaryEvent as SessionBoundaryEvent.Exit).gapFlags == listOf(gap.code))
            check(send("onStop", keyguard = keyguard, device = device) == null)
            send("onDestroy", keyguard = keyguard, device = device)
            check(send("receiverUnregistrationFailed", keyguard = keyguard, device = device)
                ?.endsWith("reason=receiverUnregistrationFailed") == true)
            check((outputs.last().boundaryEvent as SessionBoundaryEvent.Gap).sessionKey == null)
            check(outputs.count { it.boundaryEvent is SessionBoundaryEvent.Exit } == 1)
        }
    }

    // receiverUnregistrationFailed emits a Gap while listener is attached and keeps bootCount=null.
    val defaultObs = HomeSession.Observation(
        "onStop", null, 1L, 2L, 3, 4, true, true, false, false
    )
    check(defaultObs.bootCount == null)
    with(Visit(processRunId = "run-unreg")) {
        val observedBoundaries = mutableListOf<SessionBoundaryEvent>()
        create()
        enter(1)
        val unregLine = send("receiverUnregistrationFailed", bootCount = null)
        check(unregLine?.endsWith("reason=receiverUnregistrationFailed") == true) {
            "Unexpected unregistration gap line: $unregLine"
        }
        val unregEvent = outputs.last().boundaryEvent as SessionBoundaryEvent.Gap
        observedBoundaries.add(unregEvent)
        check(unregEvent.code == SessionGapCodes.RECEIVER_UNREGISTRATION_FAILED)
        check(unregEvent.sessionSeq == 1L && unregEvent.sessionKey == key(1))
        check(unregEvent.bootCount == null)
        check(observedBoundaries.single() is SessionBoundaryEvent.Gap)

        val exitLine = send("onStop", bootCount = null)
        check(exitLine?.endsWith("reason=stopped") == true)
        val exit = outputs.last().boundaryEvent as SessionBoundaryEvent.Exit
        check(exit.bootCount == null)
        check(exit.gapFlags == listOf(SessionGapCodes.RECEIVER_UNREGISTRATION_FAILED))

        val idleUnregLine = send("receiverUnregistrationFailed", bootCount = null)
        check(idleUnregLine?.endsWith("reason=receiverUnregistrationFailed") == true)
        check("sessionId=" !in idleUnregLine!! && "sessionKey=" !in idleUnregLine)
        val idleUnregEvent = outputs.last().boundaryEvent as SessionBoundaryEvent.Gap
        check(idleUnregEvent.code == SessionGapCodes.RECEIVER_UNREGISTRATION_FAILED)
        check(idleUnregEvent.sessionSeq == null && idleUnregEvent.sessionKey == null)
        check(idleUnregEvent.bootCount == null)
    }

    println("HomeSessionChecks: PASS")
}
