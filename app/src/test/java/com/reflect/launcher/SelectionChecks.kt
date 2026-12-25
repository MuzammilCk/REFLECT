package com.reflect.launcher

import java.util.concurrent.atomic.AtomicLong

private class FakeClock(
    private var wall: Long = 1_700_000_000_000L,
    private var elapsed: Long = 50_000L
) {
    fun nextWall(): Long {
        val current = wall
        wall += 10L
        return current
    }

    fun nextElapsed(): Long {
        val current = elapsed
        elapsed += 10L
        return current
    }

    fun asSelectionClock(): SelectionClock = SelectionClock(
        wallMs = ::nextWall,
        elapsedRealtimeMs = ::nextElapsed
    )
}

private class RecordingHarness(
    counter: AtomicLong = AtomicLong(0L),
    private val pid: Int = 4242,
    val clock: FakeClock = FakeClock()
) {
    val events = mutableListOf<String>()
    val records = mutableListOf<SelectionRecord>()
    val requestedTargets = mutableListOf<LaunchTarget>()

    val dispatcher = SelectionDispatcher(
        nextSelectionId = counter::incrementAndGet,
        pidProvider = { pid },
        clock = clock.asSelectionClock(),
        log = { record ->
            events.add("log:${record.event}:${record.selectionId}")
            records.add(record)
        }
    )

    fun invoke(
        target: LaunchTarget,
        sessionId: Long?,
        behavior: (LaunchTarget) -> LaunchRequestResult
    ): LaunchRequestResult = dispatcher.select(target, sessionId) { received ->
        events.add("request:${received.componentRef}")
        requestedTargets.add(received)
        behavior(received)
    }
}

private fun requireCheck(condition: Boolean, message: () -> String) {
    if (!condition) {
        throw AssertionError(message())
    }
}

private fun checkOrderPairAndTargetPreserved() {
    val h = RecordingHarness()
    val target = LaunchTarget("com.example.alpha/com.example.alpha.MainActivity", 0L)

    val outcome = h.invoke(target, sessionId = 7L) { LaunchRequestResult.Requested }

    requireCheck(outcome == LaunchRequestResult.Requested) { "Expected Requested, got $outcome" }
    requireCheck(h.requestedTargets.size == 1) { "Expected exactly 1 launch request" }
    requireCheck(h.requestedTargets[0] === target) { "Expected exact target instance forwarded" }
    requireCheck(h.events == listOf("log:appTap:1", "request:${target.componentRef}", "log:launchResult:1")) {
        "Unexpected event order: ${h.events}"
    }
    requireCheck(h.records.size == 2) { "Expected 2 records, got ${h.records.size}" }

    val tap = h.records[0]
    val res = h.records[1]
    requireCheck(tap.selectionId == 1L && res.selectionId == 1L) { "selectionId mismatch" }
    requireCheck(tap.sessionId == 7L && res.sessionId == 7L) { "sessionId mismatch" }
    requireCheck(tap.pid == 4242 && res.pid == 4242) { "pid mismatch" }
    requireCheck(res.wallMs > tap.wallMs) { "Expected fresh wallMs for launchResult" }
    requireCheck(res.elapsedRealtimeMs > tap.elapsedRealtimeMs) { "Expected fresh elapsedRealtimeMs for launchResult" }

    val tapLine = tap.formatLogLine()
    val resLine = res.formatLogLine()
    requireCheck(
        tapLine == "wallMs=${tap.wallMs} elapsedRealtimeMs=${tap.elapsedRealtimeMs} pid=4242 " +
            "selectionId=1 sessionId=7 event=appTap component=com.example.alpha/com.example.alpha.MainActivity userSerial=0"
    ) { "Unexpected tap line: $tapLine" }
    requireCheck(
        resLine == "wallMs=${res.wallMs} elapsedRealtimeMs=${res.elapsedRealtimeMs} pid=4242 " +
            "selectionId=1 sessionId=7 event=launchResult result=requested"
    ) { "Unexpected result line: $resLine" }
    requireCheck(!tapLine.contains("result=") && !tapLine.contains("failureCategory=")) {
        "Tap line must not contain result fields: $tapLine"
    }
    requireCheck(!resLine.contains("component=") && !resLine.contains("userSerial=") && !resLine.contains("failureCategory=")) {
        "Requested result line has unexpected fields: $resLine"
    }
}

private fun checkNoUnsolicitedEmissions() {
    val h = RecordingHarness()
    requireCheck(h.events.isEmpty()) { "Construction must not emit events" }
    requireCheck(h.records.isEmpty()) { "Construction must not emit records" }
    requireCheck(h.requestedTargets.isEmpty()) { "Construction must not request launches" }
}

private fun checkSeparateRapidActivations() {
    val h = RecordingHarness()
    val target = LaunchTarget("com.example.beta/com.example.beta.Entry", 0L)

    repeat(3) {
        val outcome = h.invoke(target, sessionId = 12L) { LaunchRequestResult.Requested }
        requireCheck(outcome == LaunchRequestResult.Requested) { "Expected Requested on rapid tap" }
    }

    requireCheck(h.requestedTargets.size == 3) { "Separate intentional taps must not be deduplicated" }
    requireCheck(h.records.size == 6) { "Expected 6 records for 3 taps" }
    requireCheck(
        h.events == listOf(
            "log:appTap:1", "request:${target.componentRef}", "log:launchResult:1",
            "log:appTap:2", "request:${target.componentRef}", "log:launchResult:2",
            "log:appTap:3", "request:${target.componentRef}", "log:launchResult:3"
        )
    ) { "Unexpected rapid activation order: ${h.events}" }

    val ids = h.records.map { it.selectionId }
    requireCheck(ids == listOf(1L, 1L, 2L, 2L, 3L, 3L)) { "Unexpected rapid selection IDs: $ids" }
}

private fun checkProcessWideIdUniquenessAcrossRecreations() {
    val sharedCounter = AtomicLong(0L)
    val first = RecordingHarness(counter = sharedCounter)
    val second = RecordingHarness(counter = sharedCounter)
    val target = LaunchTarget("com.example.gamma/com.example.gamma.Main", 0L)

    first.invoke(target, sessionId = 1L) { LaunchRequestResult.Requested }
    second.invoke(target, sessionId = 1L) { LaunchRequestResult.Requested }

    requireCheck(first.records.map { it.selectionId } == listOf(1L, 1L)) {
        "First instance should use selectionId=1"
    }
    requireCheck(second.records.map { it.selectionId } == listOf(2L, 2L)) {
        "Recreated instance in same process must not reuse selectionId=1"
    }
}

private fun checkNullAndZeroSessionAssociation() {
    val h = RecordingHarness()
    val target = LaunchTarget("com.example.delta/com.example.delta.Main", 10L)

    val nullOutcome = h.invoke(target, sessionId = null) { LaunchRequestResult.Requested }
    requireCheck(nullOutcome == LaunchRequestResult.Requested) { "Null session must not block launch request" }
    val nullTap = h.records[0].formatLogLine()
    val nullRes = h.records[1].formatLogLine()
    requireCheck(nullTap.contains("sessionId=unknown") && nullRes.contains("sessionId=unknown")) {
        "Null session must log sessionId=unknown on both records: [$nullTap] [$nullRes]"
    }

    val zeroOutcome = h.invoke(target, sessionId = 0L) { LaunchRequestResult.Requested }
    requireCheck(zeroOutcome == LaunchRequestResult.Requested) { "Zero session must succeed" }
    val zeroTap = h.records[2].formatLogLine()
    val zeroRes = h.records[3].formatLogLine()
    requireCheck(zeroTap.contains("sessionId=0 ") && zeroRes.contains("sessionId=0 ")) {
        "Zero sessionId must be preserved literally: [$zeroTap] [$zeroRes]"
    }
}

private fun checkUserSerialFormatting() {
    val h = RecordingHarness()
    val cases = listOf(
        LaunchTarget("com.example.u/a", 0L) to "userSerial=0",
        LaunchTarget("com.example.u/b", 12L) to "userSerial=12",
        LaunchTarget("com.example.u/c", null) to "userSerial=unknown",
        LaunchTarget("com.example.u/d", -1L) to "userSerial=unknown"
    )

    cases.forEachIndexed { index, (target, expectedToken) ->
        h.invoke(target, sessionId = 5L) { LaunchRequestResult.Requested }
        val tapLine = h.records[index * 2].formatLogLine()
        requireCheck(tapLine.endsWith(" $expectedToken")) {
            "Expected $expectedToken on tap line, got: $tapLine"
        }
    }
}

private fun checkFailureCategoriesPreservedSeparately() {
    val expected = listOf(
        LaunchFailureCategory.SERVICE_UNAVAILABLE to "serviceUnavailable",
        LaunchFailureCategory.ACCESS_DENIED to "accessDenied",
        LaunchFailureCategory.TARGET_NOT_FOUND to "targetNotFound",
        LaunchFailureCategory.INVALID_TARGET to "invalidTarget",
        LaunchFailureCategory.REQUEST_FAILED to "requestFailed"
    )
    val h = RecordingHarness()
    val target = LaunchTarget("com.example.fail/com.example.fail.Main", 0L)

    expected.forEachIndexed { index, (category, expectedLogValue) ->
        val outcome = h.invoke(target, sessionId = 20L + index) { LaunchRequestResult.Failed(category) }
        requireCheck(outcome == LaunchRequestResult.Failed(category)) {
            "Expected Failed($category), got $outcome"
        }
        val tap = h.records[index * 2]
        val res = h.records[index * 2 + 1]
        val expectedSelectionId = index + 1L
        requireCheck(tap.selectionId == expectedSelectionId && res.selectionId == expectedSelectionId) {
            "Failure record must pair to tap selectionId=$expectedSelectionId"
        }
        requireCheck(tap.sessionId == 20L + index && res.sessionId == 20L + index) {
            "Failure record must preserve original sessionId"
        }
        val resLine = res.formatLogLine()
        requireCheck(resLine.endsWith("event=launchResult result=failed failureCategory=$expectedLogValue")) {
            "Unexpected failed result line: $resLine"
        }
    }

    requireCheck(h.requestedTargets.size == expected.size) { "Failed requests must never retry" }
    requireCheck(h.records.size == expected.size * 2) { "Each failed request must emit exactly one tap/result pair" }
}

private fun checkThrownExceptionDoesNotLeakDetailsOrDropResult() {
    val h = RecordingHarness()
    val target = LaunchTarget("com.example.boom/com.example.boom.Main", 0L)
    val secret = "secret-private-detail"

    val outcome = h.invoke(target, sessionId = 99L) {
        throw RuntimeException(secret)
    }

    requireCheck(outcome == LaunchRequestResult.Failed(LaunchFailureCategory.REQUEST_FAILED)) {
        "Thrown RuntimeException must map to REQUEST_FAILED"
    }
    requireCheck(h.records.size == 2) { "Expected paired tap and result despite exception" }
    val tapLine = h.records[0].formatLogLine()
    val resLine = h.records[1].formatLogLine()
    requireCheck(!tapLine.contains(secret) && !resLine.contains(secret)) {
        "Exception message must never appear in diagnostic logs"
    }
    requireCheck(resLine.endsWith("event=launchResult result=failed failureCategory=requestFailed")) {
        "Unexpected result line after exception: $resLine"
    }
}

private fun checkRecoveryAfterFailures() {
    val h = RecordingHarness()
    val broken = LaunchTarget("com.example.stale/com.example.stale.Gone", 0L)
    val healthy = LaunchTarget("com.example.ok/com.example.ok.Main", 0L)

    val r1 = h.invoke(broken, sessionId = 3L) { LaunchRequestResult.Failed(LaunchFailureCategory.TARGET_NOT_FOUND) }
    val r2 = h.invoke(broken, sessionId = 3L) { LaunchRequestResult.Failed(LaunchFailureCategory.ACCESS_DENIED) }
    val r3 = h.invoke(broken, sessionId = 3L) { LaunchRequestResult.Failed(LaunchFailureCategory.SERVICE_UNAVAILABLE) }
    val r4 = h.invoke(broken, sessionId = 3L) { throw IllegalStateException("unavailable") }
    val r5 = h.invoke(healthy, sessionId = 4L) { LaunchRequestResult.Requested }

    requireCheck(r1 is LaunchRequestResult.Failed && r2 is LaunchRequestResult.Failed &&
        r3 is LaunchRequestResult.Failed && r4 is LaunchRequestResult.Failed) {
        "Expected all four broken attempts to fail"
    }
    requireCheck(r5 == LaunchRequestResult.Requested) { "Expected recovery launch to succeed" }
    requireCheck(h.requestedTargets.size == 5) { "Expected 5 distinct request attempts" }
    requireCheck(h.records.size == 10) { "Expected 10 paired records" }
    requireCheck(h.records[8].selectionId == 5L && h.records[9].selectionId == 5L) {
        "Recovery attempt must receive selectionId=5"
    }
    requireCheck(h.records[8].sessionId == 4L && h.records[9].sessionId == 4L) {
        "Recovery attempt must preserve sessionId=4"
    }
    requireCheck(h.records[9].formatLogLine().endsWith("result=requested")) {
        "Recovery result must report requested"
    }
}

private fun checkLogTokenSanitizationAndMissingResultFallback() {
    val h = RecordingHarness()
    val dirty = LaunchTarget("com.example.bad/has space=eq\ntab\t", 0L)
    h.invoke(dirty, sessionId = 1L) { LaunchRequestResult.Requested }

    val tapLine = h.records[0].formatLogLine()
    requireCheck(tapLine.contains("component=com.example.bad/has_space_eq_tab_")) {
        "Expected sanitized component token, got: $tapLine"
    }

    val emptyComponent = LaunchTarget("", 0L)
    h.invoke(emptyComponent, sessionId = 1L) { LaunchRequestResult.Requested }
    requireCheck(h.records[2].formatLogLine().contains("component=unknown")) {
        "Expected empty component sanitized to unknown"
    }

    val missingOutcome = SelectionRecord(
        selectionId = 9L,
        sessionId = null,
        wallMs = 1L,
        elapsedRealtimeMs = 2L,
        pid = 3,
        event = SelectionRecord.EVENT_LAUNCH_RESULT,
        result = null
    )
    requireCheck(
        missingOutcome.formatLogLine().endsWith("event=launchResult result=failed failureCategory=requestFailed")
    ) { "Missing outcome must fail safely, not claim requested" }
}

fun runSelectionChecks(): Int {
    val checks = listOf(
        "orderPairAndTargetPreserved" to ::checkOrderPairAndTargetPreserved,
        "noUnsolicitedEmissions" to ::checkNoUnsolicitedEmissions,
        "separateRapidActivations" to ::checkSeparateRapidActivations,
        "processWideIdUniquenessAcrossRecreations" to ::checkProcessWideIdUniquenessAcrossRecreations,
        "nullAndZeroSessionAssociation" to ::checkNullAndZeroSessionAssociation,
        "userSerialFormatting" to ::checkUserSerialFormatting,
        "failureCategoriesPreservedSeparately" to ::checkFailureCategoriesPreservedSeparately,
        "thrownExceptionDoesNotLeakDetailsOrDropResult" to ::checkThrownExceptionDoesNotLeakDetailsOrDropResult,
        "recoveryAfterFailures" to ::checkRecoveryAfterFailures,
        "logTokenSanitizationAndMissingResultFallback" to ::checkLogTokenSanitizationAndMissingResultFallback
    )
    for ((name, check) in checks) {
        try {
            check()
        } catch (e: Throwable) {
            throw AssertionError("SelectionCheck failed [$name]: ${e.message}", e)
        }
    }
    return checks.size
}

fun main() {
    val count = runSelectionChecks()
    println("SelectionChecks: PASS ($count checks)")
}
