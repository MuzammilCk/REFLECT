package com.reflect.launcher

import java.io.ByteArrayInputStream
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure-Kotlin (zero Android imports) end-to-end integration checks across the
 * integrated Build 003 pipeline:
 * HomeSession + SessionEvents + SelectionDispatcher + CatalogueLogic +
 * UsageImportLogic + CollectorCoordinatorLogic + CollectorSchema + CsvExporter.
 *
 * Scope note: pure-Kotlin checks only (no Android runtime or SQLite).
 * Covers real UTF-8 read-back verification (`CsvExporter.verifyWrittenStream`),
 * unfiltered V05 backward clock-jump (`[300, 150]` around `homeEntry=200`),
 * V02 out-of-order batch exclusion, V03 `skippedEntryCount > 0` GAP safety, and
 * V08 discarded read-back rejection.
 */
private fun requireCheck(condition: Boolean, message: () -> String) {
    if (!condition) {
        throw AssertionError(message())
    }
}

private data class PipelineFixture(
    val usageEvents: List<UsageEventRow>,
    val homeSessions: List<HomeSessionRow>,
    val launchEvents: List<LaunchEventRow>,
    val catalogueHistory: List<CatalogueHistoryRow>,
    val importLogs: List<ImportLogRow>,
    val sessionGaps: List<SessionGapRow>,
)

private fun obs(
    event: String,
    wallMs: Long,
    elapsedMs: Long,
    pid: Int = 1001,
    instanceId: Int = 1,
    value: Boolean? = null,
    windowFocus: Boolean? = true,
    interactive: Boolean? = true,
    keyguardLocked: Boolean? = false,
    deviceLocked: Boolean? = false,
    changingConfigurations: Boolean = false,
    isFinishing: Boolean = false,
    bootCount: Int? = 4,
): HomeSession.Observation = HomeSession.Observation(
    event = event,
    value = value,
    wallMs = wallMs,
    elapsedRealtimeMs = elapsedMs,
    pid = pid,
    instanceId = instanceId,
    windowFocus = windowFocus,
    interactive = interactive,
    keyguardLocked = keyguardLocked,
    deviceLocked = deviceLocked,
    changingConfigurations = changingConfigurations,
    isFinishing = isFinishing,
    timezoneId = "Asia/Kolkata",
    utcOffsetMs = 19_800_000,
    bootCount = bootCount,
)

private fun toHomeSessionRow(
    entry: SessionBoundaryEvent.Entry,
    exit: SessionBoundaryEvent.Exit?,
): HomeSessionRow {
    CollectorSchema.validateTerminationReason(exit?.terminationReason)
    val gapFlag = exit?.gapFlags?.takeIf { it.isNotEmpty() }?.joinToString(",")
    return HomeSessionRow(
        sessionId = entry.sessionKey,
        processRunId = entry.processRunId,
        sessionSeq = entry.sessionSeq,
        entryWallMs = entry.wallMs,
        entryElapsedRealtimeMs = entry.elapsedRealtimeMs,
        exitWallMs = exit?.wallMs,
        exitElapsedRealtimeMs = exit?.elapsedRealtimeMs,
        terminationReason = exit?.terminationReason,
        gapFlag = gapFlag,
        timezoneId = entry.timezoneId,
        utcOffsetMs = entry.utcOffsetMs,
        bootCount = entry.bootCount,
        entryInstanceId = entry.entryInstanceId,
        exitInstanceId = exit?.exitInstanceId,
    )
}

private fun toSessionGapRow(gap: SessionBoundaryEvent.Gap): SessionGapRow = SessionGapRow(
    gapId = null,
    processRunId = gap.processRunId,
    sessionId = gap.sessionKey,
    wallMs = gap.wallMs,
    elapsedRealtimeMs = gap.elapsedRealtimeMs,
    instanceId = gap.instanceId,
    reason = gap.code,
    timezoneId = gap.timezoneId,
    utcOffsetMs = gap.utcOffsetMs,
    bootCount = gap.bootCount,
)

private fun toLaunchEventRow(
    processRunId: String,
    tap: SelectionRecord,
    result: SelectionRecord,
    packageName: String,
    className: String?,
    timezoneId: String = "Asia/Kolkata",
    utcOffsetMs: Int = 19_800_000,
    bootCount: Int? = 4,
): LaunchEventRow {
    val outcome = result.result ?: LaunchRequestResult.Failed(LaunchFailureCategory.REQUEST_FAILED)
    val (launchResult, failureCategory) = when (outcome) {
        LaunchRequestResult.Requested -> "requested" to null
        is LaunchRequestResult.Failed -> "failed" to outcome.category.logValue
    }
    CollectorSchema.validateLaunchOutcome(launchResult, failureCategory)
    val normalizedSerial = CollectorSchema.normalizeUserSerial(tap.userSerial)
    val appId = CatalogueLogic.buildAppId(packageName, className.orEmpty(), normalizedSerial)
    val sessionId = tap.sessionId?.let { CollectorSchema.formatSessionId(processRunId, it) }
    return LaunchEventRow(
        selectionId = CollectorSchema.formatSelectionId(processRunId, tap.selectionId),
        processRunId = processRunId,
        selectionSeq = tap.selectionId,
        sessionId = sessionId,
        tapWallMs = tap.wallMs,
        tapElapsedRealtimeMs = tap.elapsedRealtimeMs,
        resultWallMs = result.wallMs,
        resultElapsedRealtimeMs = result.elapsedRealtimeMs,
        appId = appId,
        packageName = packageName,
        className = className,
        userSerial = normalizedSerial,
        launchResult = launchResult,
        failureCategory = failureCategory,
        timezoneId = timezoneId,
        utcOffsetMs = utcOffsetMs,
        bootCount = bootCount,
    )
}

private fun toCatalogueHistoryRow(historyId: Long, rec: CatalogueEntryRecord): CatalogueHistoryRow {
    CollectorSchema.validateCatalogueRow(rec.changeType, rec.isLaunchable)
    return CatalogueHistoryRow(
        historyId = historyId,
        catalogueSeq = rec.catalogueSeq,
        effectiveWallMs = rec.effectiveWallMs,
        effectiveElapsedRealtimeMs = rec.effectiveElapsedRealtimeMs,
        changeType = rec.changeType,
        appId = rec.appId,
        packageName = rec.packageName,
        className = rec.className,
        userSerial = CollectorSchema.normalizeUserSerial(rec.userSerial),
        historicalLabel = rec.historicalLabel,
        isLaunchable = rec.isLaunchable,
        timezoneId = rec.timezoneId,
        utcOffsetMs = rec.utcOffsetMs,
        bootCount = rec.bootCount,
        gapNote = rec.gapNote,
    )
}

private fun checkMultiSessionLifecycleAndRestartUniqueness(): Pair<List<HomeSessionRow>, List<SessionGapRow>> {
    val sessions = ArrayList<HomeSessionRow>()
    val gaps = ArrayList<SessionGapRow>()

    // --- Process run A ---
    val runA = HomeSession(processRunId = "run-A")
    val startGap = runA.observeEvent(obs("onCreate", wallMs = 10_000L, elapsedMs = 1_000L))
    val startGapEvent = startGap?.boundaryEvent as? SessionBoundaryEvent.Gap
    requireCheck(startGapEvent != null && startGapEvent.code == SessionGapCodes.PROCESS_START && startGapEvent.sessionKey == null) {
        "Expected orphan processStart gap, got $startGap"
    }
    gaps.add(toSessionGapRow(startGapEvent!!))

    // Visit 1: tap visit -> stopped exit
    runA.observeEvent(obs("onResume", wallMs = 12_000L, elapsedMs = 1_200L, windowFocus = true))
        .let { res ->
            val e1 = res?.boundaryEvent as? SessionBoundaryEvent.Entry
            requireCheck(e1 != null && e1.sessionKey == "run-A:1") { "Expected run-A:1 entry, got $res" }
            val exitRes = runA.observeEvent(obs("onStop", wallMs = 15_000L, elapsedMs = 1_500L, windowFocus = false, changingConfigurations = false))
            val x1 = exitRes?.boundaryEvent as? SessionBoundaryEvent.Exit
            requireCheck(x1 != null && x1.terminationReason == SessionTerminationReasons.STOPPED) {
                "Expected stopped exit for run-A:1, got $exitRes"
            }
            val rawStop = formatRawEventLine(
                wallMs = 15_000L,
                elapsedRealtimeMs = 1_500L,
                pid = 1001,
                instanceId = 1,
                event = "onStop",
                value = null,
                windowFocus = false,
                interactive = true,
                keyguardLocked = false,
                deviceLocked = false,
                changingConfigurations = false,
                isFinishing = false,
            )
            requireCheck(rawStop.contains("changingConfigurations=false") && rawStop.contains("isFinishing=false")) {
                "F5 raw onStop flags missing: $rawStop"
            }
            sessions.add(toHomeSessionRow(e1!!, x1))
        }

    // Visit 2: zero-selection visit + staleInstance (F1) + screenOffWithoutLockEvidence + lock exit
    val e2Res = runA.observeEvent(obs("onResume", wallMs = 20_000L, elapsedMs = 2_000L, windowFocus = true))
    val e2 = e2Res?.boundaryEvent as? SessionBoundaryEvent.Entry
    requireCheck(e2 != null && e2.sessionKey == "run-A:2") { "Expected run-A:2 entry, got $e2Res" }

    val staleRes = runA.observeEvent(obs("onPause", wallMs = 20_500L, elapsedMs = 2_050L, instanceId = 999))
    val staleGap = staleRes?.boundaryEvent as? SessionBoundaryEvent.Gap
    requireCheck(staleGap != null && staleGap.code == SessionGapCodes.STALE_INSTANCE && staleGap.sessionKey == null) {
        "F1: staleInstance must have null sessionKey, got $staleRes"
    }
    val staleDiag = staleRes?.diagnostic
    requireCheck(staleDiag != null && !staleDiag.contains("sessionId=") && !staleDiag.contains("sessionKey=")) {
        "F1: staleInstance diagnostic must omit sessionId/sessionKey: $staleDiag"
    }
    gaps.add(toSessionGapRow(staleGap!!))

    val screenOffRes = runA.observeEvent(obs("SCREEN_OFF", wallMs = 21_000L, elapsedMs = 2_100L, windowFocus = false, interactive = false))
    val screenOffGap = screenOffRes?.boundaryEvent as? SessionBoundaryEvent.Gap
    requireCheck(screenOffGap != null && screenOffGap.code == SessionGapCodes.SCREEN_OFF_WITHOUT_LOCK_EVIDENCE && screenOffGap.sessionKey == "run-A:2") {
        "Expected screenOffWithoutLockEvidence on run-A:2, got $screenOffRes"
    }
    gaps.add(toSessionGapRow(screenOffGap!!))

    val lockExitRes = runA.observeEvent(obs("onPause", wallMs = 21_200L, elapsedMs = 2_120L, windowFocus = false, interactive = false, keyguardLocked = true))
    val x2 = lockExitRes?.boundaryEvent as? SessionBoundaryEvent.Exit
    requireCheck(x2 != null && x2.terminationReason == SessionTerminationReasons.LOCK && x2.gapFlags == listOf(SessionGapCodes.SCREEN_OFF_WITHOUT_LOCK_EVIDENCE)) {
        "Expected lock exit carrying screenOffWithoutLockEvidence, got $lockExitRes"
    }
    sessions.add(toHomeSessionRow(e2!!, x2))

    // Visit 3: F4 USER_PRESENT after missed SCREEN_ON -> F2 destroyedWithoutStop
    val unlockNonInteractive = runA.observeEvent(obs("USER_PRESENT", wallMs = 25_000L, elapsedMs = 2_500L, windowFocus = false, interactive = false, keyguardLocked = false, deviceLocked = false))
    requireCheck(unlockNonInteractive == null) { "F4: USER_PRESENT while non-interactive must not emit entry" }

    val e3Res = runA.observeEvent(obs("onResume", wallMs = 25_100L, elapsedMs = 2_510L, windowFocus = true, interactive = true, keyguardLocked = false, deviceLocked = false))
    val e3 = e3Res?.boundaryEvent as? SessionBoundaryEvent.Entry
    requireCheck(e3 != null && e3.sessionKey == "run-A:3") {
        "F4: run-A:3 must open after USER_PRESENT cleared screenOff despite missed SCREEN_ON, got $e3Res"
    }

    val destroyRes = runA.observeEvent(obs("onDestroy", wallMs = 26_000L, elapsedMs = 2_600L, windowFocus = false, changingConfigurations = false, isFinishing = true))
    val x3 = destroyRes?.boundaryEvent as? SessionBoundaryEvent.Exit
    requireCheck(x3 != null && x3.terminationReason == SessionTerminationReasons.DESTROYED_WITHOUT_STOP) {
        "F2: expected destroyedWithoutStop exit, got $destroyRes"
    }
    requireCheck(runA.currentSessionId(1) == null) { "F2: visit must be cleared after destroyedWithoutStop" }
    val rawDestroy = formatRawEventLine(
        wallMs = 26_000L,
        elapsedRealtimeMs = 2_600L,
        pid = 1001,
        instanceId = 1,
        event = "onDestroy",
        value = null,
        windowFocus = false,
        interactive = true,
        keyguardLocked = false,
        deviceLocked = false,
        changingConfigurations = false,
        isFinishing = true,
    )
    requireCheck(rawDestroy.contains("changingConfigurations=false") && rawDestroy.contains("isFinishing=true")) {
        "F5 raw onDestroy flags missing: $rawDestroy"
    }
    sessions.add(toHomeSessionRow(e3!!, x3))

    // --- Simulated process restart: Run B ---
    val runB = HomeSession(processRunId = "run-B")
    val bStart = runB.observeEvent(obs("onCreate", wallMs = 30_000L, elapsedMs = 3_000L, pid = 2002))
    gaps.add(toSessionGapRow(bStart!!.boundaryEvent as SessionBoundaryEvent.Gap))
    val eB1 = runB.observeEvent(obs("onResume", wallMs = 31_000L, elapsedMs = 3_100L, pid = 2002, windowFocus = true))!!.boundaryEvent as SessionBoundaryEvent.Entry
    requireCheck(eB1.sessionKey == "run-B:1" && eB1.sessionKey != "run-A:1") {
        "Restart must produce distinct session_id even at sessionSeq=1"
    }
    // Keep run-B:1 intentionally open (exit_* == null) to exercise NULL exit fields in CSV export.
    sessions.add(toHomeSessionRow(eB1, exit = null))

    requireCheck(sessions.map { it.sessionId }.toSet().size == sessions.size) { "session_id collision detected" }
    return sessions to gaps
}

private fun checkFailedLaunchAndOrphanTapPreserved(): List<LaunchEventRow> {
    val rows = ArrayList<LaunchEventRow>()
    var wall = 12_500L
    var elapsed = 1_250L
    val clock = SelectionClock(
        wallMs = { wall.also { wall += 25L } },
        elapsedRealtimeMs = { elapsed.also { elapsed += 25L } },
    )

    // Run A selections: requested (linked to run-A:1), targetNotFound (linked), orphan requested, orphan exception
    val seqA = AtomicLong(0L)
    val logA = ArrayList<SelectionRecord>()
    val dispA = SelectionDispatcher(seqA::incrementAndGet, { 1001 }, clock, logA::add)

    val t1 = LaunchTarget("com.example.alpha/com.example.alpha.Main", 0L)
    requireCheck(dispA.select(t1, sessionId = 1L) { LaunchRequestResult.Requested } == LaunchRequestResult.Requested) {
        "Expected requested outcome"
    }
    rows.add(toLaunchEventRow("run-A", logA[0], logA[1], "com.example.alpha", "com.example.alpha.Main"))

    val t2 = LaunchTarget("com.example.gone/com.example.gone.Main", 0L)
    requireCheck(dispA.select(t2, sessionId = 1L) { LaunchRequestResult.Failed(LaunchFailureCategory.TARGET_NOT_FOUND) } == LaunchRequestResult.Failed(LaunchFailureCategory.TARGET_NOT_FOUND)) {
        "Expected targetNotFound outcome"
    }
    rows.add(toLaunchEventRow("run-A", logA[2], logA[3], "com.example.gone", "com.example.gone.Main"))

    val t3 = LaunchTarget("com.example.orphan/com.example.orphan.Main", null)
    requireCheck(dispA.select(t3, sessionId = null) { LaunchRequestResult.Requested } == LaunchRequestResult.Requested) {
        "Orphan tap must still dispatch"
    }
    rows.add(toLaunchEventRow("run-A", logA[4], logA[5], "com.example.orphan", "com.example.orphan.Main", bootCount = null))

    val t4 = LaunchTarget("com.example.boom/com.example.boom.Main", null)
    val boomOutcome = dispA.select(t4, sessionId = null) { throw RuntimeException("private-secret-msg") }
    requireCheck(boomOutcome == LaunchRequestResult.Failed(LaunchFailureCategory.REQUEST_FAILED)) {
        "Thrown exception must map to requestFailed"
    }
    requireCheck(!logA[7].formatLogLine().contains("private-secret-msg")) {
        "Exception message must never leak into diagnostic log line"
    }
    rows.add(toLaunchEventRow("run-A", logA[6], logA[7], "com.example.boom", "com.example.boom.Main"))

    // Run B selection starts at selectionSeq=1 but must have a distinct selection_id.
    val seqB = AtomicLong(0L)
    val logB = ArrayList<SelectionRecord>()
    val dispB = SelectionDispatcher(seqB::incrementAndGet, { 2002 }, clock, logB::add)
    dispB.select(LaunchTarget("com.example.gamma/com.example.gamma.Main", 10L), sessionId = 1L) {
        LaunchRequestResult.Requested
    }
    rows.add(toLaunchEventRow("run-B", logB[0], logB[1], "com.example.gamma", "com.example.gamma.Main"))

    requireCheck(rows.map { it.selectionId }.toSet().size == rows.size) { "selection_id collision across restart" }
    requireCheck(rows.count { it.sessionId == null } == 2) { "Both orphan taps must retain session_id=null" }
    requireCheck(rows.any { it.selectionId == "run-A:2" && it.failureCategory == "targetNotFound" }) {
        "targetNotFound failure must be preserved"
    }
    requireCheck(rows.any { it.selectionId == "run-A:3" && it.userSerial == null && it.appId.endsWith("@u_unknown") }) {
        "Unknown serial orphan tap must keep userSerial=null and @u_unknown"
    }
    return rows
}

private fun checkCatalogueLifecyclePartialGapAndZeroFutureLeakage(): List<CatalogueHistoryRow> {
    val history = ArrayList<CatalogueEntryRecord>()

    val initial = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 10_000L,
            effectiveElapsedRealtimeMs = 1_000L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.alpha", "com.example.alpha.Main", 0L, "Alpha"),
                        RawCatalogueEntry("com.example.beta", "com.example.beta.Main", 0L, "Beta"),
                        RawCatalogueEntry("com.example.special", "com.example.special.Main", 0L, "Notes, \"Pro\"\nLite"),
                        RawCatalogueEntry("com.example.formula", "com.example.formula.Main", 0L, "=SUM(1,2)"),
                    ),
                ),
                ProfileScanOutcome(
                    userSerial = 10L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.work", "com.example.work.Main", 10L, "WorkApp"),
                    ),
                ),
            ),
        ),
    )
    requireCheck(initial.catalogueSeq == 1L && initial.rows.size == 5) { "Expected 5 INITIAL rows at seq=1" }
    history.addAll(initial.rows)

    // seq 2: ADDED (Unicode), UPDATED (Alpha -> Alpha v2), REMOVED (Beta), partial-profile GAP (profile 10 failed)
    val delta = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 20_000L,
            effectiveElapsedRealtimeMs = 2_000L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.alpha", "com.example.alpha.Main", 0L, "Alpha v2"),
                        RawCatalogueEntry("com.example.gamma", "com.example.gamma.Main", 0L, "Γαμμα — कैलेंडर"),
                        RawCatalogueEntry("com.example.special", "com.example.special.Main", 0L, "Notes, \"Pro\"\nLite"),
                        RawCatalogueEntry("com.example.formula", "com.example.formula.Main", 0L, "=SUM(1,2)"),
                    ),
                ),
                ProfileScanOutcome(userSerial = 10L, readSucceeded = false),
            ),
        ),
    )
    requireCheck(delta.catalogueSeq == 2L && delta.hasGap && delta.changed) { "Expected seq=2 diff with partial gap" }
    requireCheck(delta.rows.none { it.userSerial == 10L && it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "Failed profile 10 must NEVER emit REMOVED rows"
    }
    requireCheck(delta.rows.any { it.changeType == CatalogueLogic.CHANGE_GAP && it.isLaunchable == null && it.gapNote == "profileReadFailed:10" }) {
        "Expected profileReadFailed:10 GAP row"
    }
    requireCheck(delta.rows.any { it.changeType == CatalogueLogic.CHANGE_ADDED && it.packageName == "com.example.gamma" }) {
        "Expected ADDED gamma"
    }
    requireCheck(delta.rows.any { it.changeType == CatalogueLogic.CHANGE_UPDATED && it.historicalLabel == "Alpha v2" }) {
        "Expected UPDATED Alpha v2"
    }
    requireCheck(delta.rows.any { it.changeType == CatalogueLogic.CHANGE_REMOVED && it.packageName == "com.example.beta" && it.isLaunchable == 0 }) {
        "Expected REMOVED beta"
    }
    history.addAll(delta.rows)

    // Zero future leakage checks
    val beforeInit = CatalogueLogic.reconstructAtWallMsWithStatus(history, 9_999L)
    requireCheck(beforeInit.candidates.isEmpty() && beforeInit.status == CatalogueLogic.STATUS_NO_CATALOGUE_AT_TIME) {
        "No catalogue must leak backward before INITIAL"
    }
    val atSeq1 = CatalogueLogic.reconstructAtSeq(history, 1L)
    val atSession1Wall = CatalogueLogic.reconstructAtWallMs(history, 12_000L)
    requireCheck(atSeq1 == atSession1Wall) { "wallMs=12_000 must match seq=1" }
    requireCheck(atSeq1.any { it.packageName == "com.example.alpha" && it.historicalLabel == "Alpha" }) {
        "seq=1 must preserve historical label Alpha"
    }
    requireCheck(atSeq1.any { it.packageName == "com.example.beta" }) { "seq=1 must still contain removed Beta" }
    requireCheck(atSeq1.none { it.packageName == "com.example.gamma" }) { "seq=1 must not leak future Gamma" }
    requireCheck(atSeq1.any { it.packageName == "com.example.work" }) { "seq=1 must contain WorkApp" }

    val atSeq2 = CatalogueLogic.reconstructAtSeqWithStatus(history, 2L)
    requireCheck(atSeq2.status == CatalogueLogic.STATUS_OK_WITH_GAPS) { "seq=2 must report okWithGaps" }
    requireCheck(atSeq2.candidates.any { it.packageName == "com.example.work" }) { "Failed profile WorkApp must persist at seq=2" }
    requireCheck(atSeq2.candidates.any { it.packageName == "com.example.alpha" && it.historicalLabel == "Alpha v2" }) {
        "seq=2 must show Alpha v2"
    }
    requireCheck(atSeq2.candidates.none { it.packageName == "com.example.beta" }) { "seq=2 must exclude Beta" }

    return history.mapIndexed { idx, rec -> toCatalogueHistoryRow(idx + 1L, rec) }
}

private data class UsageFixture(
    val eventRows: List<UsageEventRow>,
    val importLogs: List<ImportLogRow>,
)

private fun checkUsageImportSingleBatchDedupExclusionsLockPersistenceAndClockJump(): UsageFixture {
    // Single primary batch covering real app, same-ms identical pair, excluded REFLECT & stock Home, and lock/unlock events.
    val rawBatch1 = listOf(
        UsageImportLogic.RawUsageEvent(10_500L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.reader", ".ReaderActivity"),
        UsageImportLogic.RawUsageEvent(10_700L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.calc", ".Calc"),
        UsageImportLogic.RawUsageEvent(10_700L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.calc", ".Calc"),
        UsageImportLogic.RawUsageEvent(11_000L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.reflect.launcher", ".HomeActivity"),
        UsageImportLogic.RawUsageEvent(11_100L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.oppo.launcher", ".Launcher"),
        UsageImportLogic.RawUsageEvent(11_200L, UsageImportLogic.EVENT_KEYGUARD_SHOWN, "android", null),
        UsageImportLogic.RawUsageEvent(11_210L, UsageImportLogic.EVENT_SCREEN_NON_INTERACTIVE, "android", null),
        UsageImportLogic.RawUsageEvent(11_800L, UsageImportLogic.EVENT_SCREEN_INTERACTIVE, "android", null),
        UsageImportLogic.RawUsageEvent(11_850L, UsageImportLogic.EVENT_KEYGUARD_HIDDEN, "android", null),
    )
    val b1 = UsageImportLogic.buildImportBatch(
        processRunId = "run-A",
        batchSeq = 1L,
        queryStartWallMs = 10_000L,
        queryEndWallMs = 12_000L,
        attemptWallMs = 12_100L,
        attemptElapsedRealtimeMs = 1_210L,
        timezoneId = "Asia/Kolkata",
        utcOffsetMs = 19_800_000,
        bootCount = 4L,
        rawEvents = rawBatch1,
    )
    requireCheck(b1.events.all { it.eventElapsedRealtimeMs == null }) {
        "Historical UsageEvents must keep eventElapsedRealtimeMs strictly null"
    }
    requireCheck(b1.events[1].dedupKey != b1.events[2].dedupKey) {
        "Distinct same-ms identical events must receive distinct sameTupleOrdinal dedupKeys"
    }
    val log1Persisted = b1.importLog.withPersistenceCounts(insertedCount = b1.events.size, deduplicatedCount = 0)

    // Overlapping re-import batch over first 3 events: dedupKeys must match identically.
    val b2 = UsageImportLogic.buildImportBatch(
        processRunId = "run-A",
        batchSeq = 2L,
        queryStartWallMs = 10_000L,
        queryEndWallMs = 10_800L,
        attemptWallMs = 12_200L,
        attemptElapsedRealtimeMs = 1_220L,
        timezoneId = "Asia/Kolkata",
        utcOffsetMs = 19_800_000,
        bootCount = 4L,
        rawEvents = rawBatch1.take(3),
    )
    requireCheck(b2.events.map { it.dedupKey } == b1.events.take(3).map { it.dedupKey }) {
        "Overlapping re-import must produce identical dedupKeys regardless of batchId/index"
    }
    val log2Persisted = b2.importLog.withPersistenceCounts(insertedCount = 0, deduplicatedCount = 3)

    // Context resolution at Home entry t=12_000: skips REFLECT & stock Home, persists across lock/unlock!
    val ctx = UsageImportLogic.resolvePreviousAppContext(
        events = b1.events,
        homeEntryWallMs = 12_000L,
        usageAccessGranted = true,
    )
    requireCheck(ctx.contextStatus == UsageImportLogic.CTX_RESOLVED) { "Expected resolved context, got $ctx" }
    requireCheck(ctx.prevAppPackage == "com.example.calc" && ctx.prevAppClass == ".Calc") {
        "Expected com.example.calc/.Calc (persisting past excluded apps & lock/unlock), got $ctx"
    }
    requireCheck(ctx.prevAppAgeMs == 1_300L && ctx.userSerial == null && ctx.hasUnverifiedExclusions && ctx.exclusionPolicyVersion == "1") {
        "Unexpected context metadata: $ctx"
    }

    // Denied usage access yields missingUsageAccess without fabricating an app.
    val deniedCtx = UsageImportLogic.resolvePreviousAppContext(
        events = b1.events,
        homeEntryWallMs = 12_000L,
        usageAccessGranted = false,
    )
    requireCheck(deniedCtx.contextStatus == UsageImportLogic.CTX_MISSING_USAGE_ACCESS && deniedCtx.prevAppId == null && deniedCtx.prevAppAgeMs == null) {
        "Denied usage access must return missingUsageAccess and null prevApp"
    }

    // Single-batch clock jump: event at t=15_000 precedes t=11_500 relative to homeEntryWallMs=12_000.
    // (Deliberately single-batch only — cross-batch inStreamClockJump is owned by Wave 2 Agent 1.)
    val clockJumpBatch = UsageImportLogic.buildImportBatch(
        processRunId = "run-A",
        batchSeq = 3L,
        queryStartWallMs = 11_000L,
        queryEndWallMs = 16_000L,
        attemptWallMs = 16_100L,
        attemptElapsedRealtimeMs = 1_610L,
        timezoneId = "Asia/Kolkata",
        utcOffsetMs = 19_800_000,
        bootCount = 4L,
        rawEvents = listOf(
            UsageImportLogic.RawUsageEvent(15_000L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.future", ".Main"),
            UsageImportLogic.RawUsageEvent(11_500L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.reader", ".ReaderActivity"),
        ),
    )
    requireCheck(clockJumpBatch.importLog.gapNotes?.contains("clockJump:nonMonotonicEventOrder") == true) {
        "Expected nonMonotonicEventOrder gapNote: ${clockJumpBatch.importLog.gapNotes}"
    }
    val jumpCtx = UsageImportLogic.resolvePreviousAppContext(
        events = clockJumpBatch.events,
        homeEntryWallMs = 12_000L,
        usageAccessGranted = true,
    )
    requireCheck(jumpCtx.contextStatus == UsageImportLogic.CTX_CLOCK_JUMP && jumpCtx.prevAppAgeMs == null) {
        "Single-batch backward clock jump must yield clockJump and null prevAppAgeMs, got $jumpCtx"
    }
    // Include actual clockJumpBatch.events in the exported usage_events fixture so
    // import_log inserted counts always match exported usage_events.csv rows.
    requireCheck(clockJumpBatch.events.size == 2) {
        "Expected 2 clockJumpBatch events, got ${clockJumpBatch.events.size}"
    }
    val log3Persisted = clockJumpBatch.importLog.withPersistenceCounts(
        insertedCount = clockJumpBatch.events.size,
        deduplicatedCount = 0,
    )

    val allInsertedEvents = b1.events + clockJumpBatch.events
    val eventRows = allInsertedEvents.mapIndexed { idx, ev ->
        CollectorCoordinatorLogic.toUsageEventRow(ev).copy(localEventId = idx + 1L)
    }
    val importLogs = listOf(log1Persisted, log2Persisted, log3Persisted)
        .map(CollectorCoordinatorLogic::toImportLogRow)
    requireCheck(importLogs.sumOf { it.insertedCount } == eventRows.size) {
        "import_log insertedCount sum (${importLogs.sumOf { it.insertedCount }}) must equal exported usage_events rows (${eventRows.size})"
    }

    return UsageFixture(
        eventRows = eventRows,
        importLogs = importLogs,
    )
}

private fun checkUnfilteredV05ClockJumpAroundHomeEntry() {
    // V05 regression check: pass the UNFILTERED batch [300, 150] around homeEntry=200
    // directly into resolvePreviousAppContext (never pre-filtering event_wall_ms <= homeEntry).
    val v05Batch = UsageImportLogic.buildImportBatch(
        processRunId = "run-v05",
        batchSeq = 1L,
        queryStartWallMs = 100L,
        queryEndWallMs = 400L,
        attemptWallMs = 410L,
        attemptElapsedRealtimeMs = 41L,
        timezoneId = "Asia/Kolkata",
        utcOffsetMs = 19_800_000,
        bootCount = 4L,
        rawEvents = listOf(
            UsageImportLogic.RawUsageEvent(300L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.after", ".After"),
            UsageImportLogic.RawUsageEvent(150L, UsageImportLogic.EVENT_ACTIVITY_RESUMED, "com.example.before", ".Before"),
        ),
    )
    requireCheck(v05Batch.events.map { it.eventWallMs } == listOf(300L, 150L)) {
        "V05 fixture must pass unfiltered [300, 150] events in stream order, got ${v05Batch.events.map { it.eventWallMs }}"
    }
    val v05Ctx = UsageImportLogic.resolvePreviousAppContext(
        events = v05Batch.events,
        homeEntryWallMs = 200L,
        usageAccessGranted = true,
    )
    requireCheck(
        v05Ctx.contextStatus == UsageImportLogic.CTX_CLOCK_JUMP &&
            v05Ctx.prevAppAgeMs == null &&
            v05Ctx.prevAppPackage == "com.example.before"
    ) {
        "V05: unfiltered [300, 150] around homeEntry=200 must yield clockJump and null prevAppAgeMs, got $v05Ctx"
    }
}

private fun checkFullFiveFileCsvExportParityAndTamperDetection(fixture: PipelineFixture) {
    val usageW = StringWriter()
    val sessionsW = StringWriter()
    val launchesW = StringWriter()
    val catalogueW = StringWriter()
    val importLogW = StringWriter()

    val files = listOf(
        CsvExporter.exportUsageEvents(usageW, fixture.usageEvents.asSequence(), fixture.usageEvents.size.toLong()),
        CsvExporter.exportHomeSessions(sessionsW, fixture.homeSessions.asSequence(), fixture.homeSessions.size.toLong()),
        CsvExporter.exportLaunchEvents(launchesW, fixture.launchEvents.asSequence(), fixture.launchEvents.size.toLong()),
        CsvExporter.exportCatalogueHistory(catalogueW, fixture.catalogueHistory.asSequence(), fixture.catalogueHistory.size.toLong()),
        CsvExporter.exportImportLog(importLogW, fixture.importLogs.asSequence(), fixture.importLogs.size.toLong()),
    )

    val texts = mapOf(
        CollectorSchema.CSV_USAGE_EVENTS to usageW.toString(),
        CollectorSchema.CSV_HOME_SESSIONS to sessionsW.toString(),
        CollectorSchema.CSV_LAUNCH_EVENTS to launchesW.toString(),
        CollectorSchema.CSV_CATALOGUE_HISTORY to catalogueW.toString(),
        CollectorSchema.CSV_IMPORT_LOG to importLogW.toString(),
    )

    checkRecomputedExport(texts)

    val expectedHeaders = mapOf(
        CollectorSchema.CSV_USAGE_EVENTS to CollectorSchema.USAGE_EVENTS_HEADER,
        CollectorSchema.CSV_HOME_SESSIONS to CollectorSchema.HOME_SESSIONS_HEADER,
        CollectorSchema.CSV_LAUNCH_EVENTS to CollectorSchema.LAUNCH_EVENTS_HEADER,
        CollectorSchema.CSV_CATALOGUE_HISTORY to CollectorSchema.CATALOGUE_HISTORY_HEADER,
        CollectorSchema.CSV_IMPORT_LOG to CollectorSchema.IMPORT_LOG_HEADER,
    )

    for (file in files) {
        val body = texts.getValue(file.fileName)
        requireCheck(body.startsWith(expectedHeaders.getValue(file.fileName) + CsvExporter.CRLF)) {
            "Header or CRLF mismatch for ${file.fileName}"
        }
        requireCheck(file.sha256Hex == CsvExporter.sha256Hex(body)) {
            "SHA-256 mismatch for ${file.fileName}"
        }
        requireCheck(file.schemaVersion == CollectorSchema.SCHEMA_VERSION && file.exportFormatVersion == CollectorSchema.EXPORT_FORMAT_VERSION) {
            "Version stamp mismatch for ${file.fileName}"
        }
    }

    // Special chars, embedded newline, quotes, Unicode, verbatim formula, and NULL discipline
    val catCsv = texts.getValue(CollectorSchema.CSV_CATALOGUE_HISTORY)
    requireCheck(catCsv.contains("\"Notes, \"\"Pro\"\"\nLite\"")) {
        "RFC-4180 escaping failed for comma/quote/newline label"
    }
    requireCheck(catCsv.contains("Γαμμα — कैलेंडर")) { "Unicode label must export verbatim" }
    requireCheck(catCsv.contains("\"=SUM(1,2)\"")) { "Formula-like label must export verbatim without mutation" }
    requireCheck(catCsv.contains(",\"\",\"\",") && catCsv.contains(",__gap__,")) {
        "GAP row empty strings and __gap__ sentinel must serialize cleanly"
    }
    requireCheck(!catCsv.contains(",null,")) { "NULL values must never serialize as literal 'null'" }

    val usageCsv = texts.getValue(CollectorSchema.CSV_USAGE_EVENTS)
    requireCheck(!usageCsv.contains(",null,")) { "event_elapsed_realtime_ms NULL must serialize empty" }
    requireCheck(usageCsv.contains(",10500,,1,")) {
        "Expected empty unquoted field for event_elapsed_realtime_ms between event_wall_ms and event_type"
    }

    val launchCsv = texts.getValue(CollectorSchema.CSV_LAUNCH_EVENTS)
    requireCheck(launchCsv.contains("run-A:3,run-A,3,,")) { "Orphan tap session_id=null must serialize as empty unquoted field" }
    requireCheck(launchCsv.contains(",targetNotFound,")) { "Failed launch category must export verbatim" }

    val sessionCsv = texts.getValue(CollectorSchema.CSV_HOME_SESSIONS)
    requireCheck(sessionCsv.contains("run-B:1,run-B,1,31000,3100,,,,\"unverifiedExclusions,catalogueTimeUncertain\",Asia/Kolkata")) {
        "Open session row must serialize nullable exit fields as empty unquoted fields"
    }

    val expectedCounts = mapOf(
        CollectorSchema.CSV_USAGE_EVENTS to fixture.usageEvents.size.toLong(),
        CollectorSchema.CSV_HOME_SESSIONS to fixture.homeSessions.size.toLong(),
        CollectorSchema.CSV_LAUNCH_EVENTS to fixture.launchEvents.size.toLong(),
        CollectorSchema.CSV_CATALOGUE_HISTORY to fixture.catalogueHistory.size.toLong(),
        CollectorSchema.CSV_IMPORT_LOG to fixture.importLogs.size.toLong(),
    )

    // Assert import_log insertedCount matches exported usage_events.csv rows (total + per batch).
    requireCheck(fixture.importLogs.sumOf { it.insertedCount } == fixture.usageEvents.size) {
        "import_log insertedCount sum must match exported usage_events row count"
    }
    for (log in fixture.importLogs) {
        val batchRowCount = fixture.usageEvents.count { it.importBatchId == log.importBatchId }
        requireCheck(batchRowCount == log.insertedCount) {
            "Per-batch parity failed for ${log.importBatchId}: exported=$batchRowCount insertedCount=${log.insertedCount}"
        }
    }

    // V08: verify ALL 5 exported CSV buffers through real UTF-8 ByteArrayInputStream read-back
    // before passing them to verifyExportParity.
    val verifiedFiles = files.map { file ->
        val bytes = texts.getValue(file.fileName).toByteArray(Charsets.UTF_8)
        CsvExporter.verifyWrittenStream(
            expected = file,
            readStream = { ByteArrayInputStream(bytes) }
        )
    }
    requireCheck(verifiedFiles.all { it.readBackVerified && it.actualSha256Hex == it.sha256Hex && it.actualRowCount == it.rowCount }) {
        "All 5 files must pass real UTF-8 read-back verification"
    }

    val summary = CsvExporter.verifyExportParity(verifiedFiles, expectedCounts)
    requireCheck(summary.parityVerified && summary.schemaVersion == 1 && summary.exportFormatVersion == "1") {
        "Expected verified ExportSummary v1"
    }
    requireCheck(summary.totalRowsWritten == expectedCounts.values.sum()) {
        "totalRowsWritten mismatch: ${summary.totalRowsWritten}"
    }

    // V08: unverified ExportFileResult (without readBackVerified) must fail verifyExportParity.
    var unverifiedRejected = false
    try {
        CsvExporter.verifyExportParity(files, expectedCounts)
    } catch (_: ExportParityException) {
        unverifiedRejected = true
    }
    requireCheck(unverifiedRejected) {
        "V08: verifyExportParity must reject files that were not read-back verified"
    }

    // V08: discarded (empty) read-back stream must fail with ExportParityException.
    var discardedRejected = false
    try {
        CsvExporter.verifyWrittenStream(
            expected = files.first(),
            readStream = { ByteArrayInputStream(ByteArray(0)) }
        )
    } catch (_: ExportParityException) {
        discardedRejected = true
    }
    requireCheck(discardedRejected) {
        "V08: discarded empty read-back stream must throw ExportParityException"
    }

    // V08: fabricated all-zero SHA-256 digest must fail with ExportParityException.
    val zeroDigest = "0".repeat(64)
    val fabricatedFile = files.first().copy(sha256Hex = zeroDigest)
    val firstBytes = texts.getValue(files.first().fileName).toByteArray(Charsets.UTF_8)
    var zeroDigestRejected = false
    try {
        CsvExporter.verifyWrittenStream(
            expected = fabricatedFile,
            readStream = { ByteArrayInputStream(firstBytes) }
        )
    } catch (_: ExportParityException) {
        zeroDigestRejected = true
    }
    requireCheck(zeroDigestRejected) {
        "V08: fabricated all-zero SHA-256 digest must throw ExportParityException"
    }

    // Tamper detection on verifyExportParity
    val tampered = expectedCounts.toMutableMap().apply {
        put(CollectorSchema.CSV_LAUNCH_EVENTS, getValue(CollectorSchema.CSV_LAUNCH_EVENTS) + 1L)
    }
    var parityFailed = false
    try {
        CsvExporter.verifyExportParity(verifiedFiles, tampered)
    } catch (_: ExportParityException) {
        parityFailed = true
    }
    requireCheck(parityFailed) { "verifyExportParity must throw ExportParityException on tampered count" }

    // Stream-vs-expected mismatch during writeTable
    var streamMismatchFailed = false
    try {
        CsvExporter.exportUsageEvents(StringWriter(), fixture.usageEvents.asSequence(), fixture.usageEvents.size.toLong() + 1L)
    } catch (_: ExportParityException) {
        streamMismatchFailed = true
    }
    requireCheck(streamMismatchFailed) { "exportUsageEvents must throw ExportParityException on row count mismatch" }
}

private fun checkV02OutOfOrderFutureBatchExcluded() {
    val history = ArrayList<CatalogueEntryRecord>()
    val b1 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 100L,
            effectiveElapsedRealtimeMs = 10L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(RawCatalogueEntry("com.example.a", ".Main", 0L, "A")),
                ),
            ),
        ),
    )
    history.addAll(b1.rows)

    val b2 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 300L,
            effectiveElapsedRealtimeMs = 30L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.a", ".Main", 0L, "A"),
                        RawCatalogueEntry("com.example.b", ".Main", 0L, "B"),
                    ),
                ),
            ),
        ),
    )
    history.addAll(b2.rows)

    // Out-of-order earlier wall clock batch (seq=3 at wallMs=150) arrives after seq=2 (wallMs=300).
    val b3 = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 150L,
            effectiveElapsedRealtimeMs = 40L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.a", ".Main", 0L, "A"),
                        RawCatalogueEntry("com.example.b", ".Main", 0L, "B"),
                        RawCatalogueEntry("com.example.c", ".Main", 0L, "C"),
                    ),
                ),
            ),
        ),
    )
    history.addAll(b3.rows)

    // The new clean scan independently observed B at 150. The future-only
    // label at 300 must not affect that snapshot or any preceding entry.
    check(b3.rows.size == 3 && b3.rows.all { it.gapNote == "completeSnapshot:3" })
    check(CatalogueLogic.reconstructForEntry(history, 200, 35, 4) == null)
    check(CatalogueLogic.reconstructForEntry(history, 200, 50, 4)!!.candidates
        .map { it.historicalLabel } == listOf("A", "B", "C"))
    // Preserve V02 against the legacy exported delta sequence, where B
    // appears ONLY in the wall-future batch.
    val legacy = b1.rows + b2.rows + b3.rows.single { it.historicalLabel == "C" }
        .copy(changeType = "ADDED", gapNote = null)
    val at200 = CatalogueLogic.reconstructAtWallMsWithStatus(legacy, 200L)
    requireCheck(
        at200.targetSeq == 3L &&
            at200.candidates.none { it.packageName == "com.example.b" } &&
            at200.candidates.map { it.packageName }.toSet() == setOf("com.example.a", "com.example.c") &&
            at200.status == CatalogueLogic.STATUS_OK_WITH_GAPS &&
            CatalogueLogic.GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED in at200.gapNotes
    ) { "V02: out-of-order future batch B must be excluded at wallMs=200, got $at200" }
}

private fun checkV03SkippedEntryEmitsGapAndNoFalseRemoved() {
    val history = ArrayList<CatalogueEntryRecord>()
    val initial = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 1_000L,
            effectiveElapsedRealtimeMs = 100L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.alpha", ".Main", 0L, "Alpha"),
                        RawCatalogueEntry("com.example.beta", ".Main", 0L, "Beta"),
                    ),
                ),
            ),
        ),
    )
    history.addAll(initial.rows)

    // Unreadable skipped entry in profile 0 (even with forceSnapshot=true) must emit GAP and ZERO REMOVED.
    val skippedScan = CatalogueLogic.diffCatalogue(
        previousHistory = history,
        scan = CatalogueScanInput(
            effectiveWallMs = 2_000L,
            effectiveElapsedRealtimeMs = 200L,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            forceSnapshot = true,
            profiles = listOf(
                ProfileScanOutcome(
                    userSerial = 0L,
                    entries = listOf(
                        RawCatalogueEntry("com.example.alpha", ".Main", 0L, "Alpha"),
                    ),
                    readSucceeded = true,
                    skippedEntryCount = 1,
                ),
            ),
        ),
    )
    requireCheck(skippedScan.hasGap) { "V03: skippedEntryCount > 0 must mark hasGap=true" }
    requireCheck(skippedScan.rows.none { it.changeType == CatalogueLogic.CHANGE_REMOVED }) {
        "V03: skippedEntryCount > 0 must NEVER emit REMOVED rows, got ${skippedScan.rows}"
    }
    requireCheck(
        skippedScan.rows.any {
            it.changeType == CatalogueLogic.CHANGE_GAP &&
                it.isLaunchable == null &&
                it.gapNote == "entriesUnreadable:1:0"
        }
    ) { "V03: expected entriesUnreadable:1:0 GAP row, got ${skippedScan.rows}" }
    history.addAll(skippedScan.rows)

    val recon = CatalogueLogic.reconstructAtSeqWithStatus(history, skippedScan.catalogueSeq!!)
    requireCheck(
        recon.status == CatalogueLogic.STATUS_OK_WITH_GAPS &&
            recon.candidates.map { it.packageName }.toSet() == setOf("com.example.alpha", "com.example.beta")
    ) { "V03: previously active Beta must persist after skipped-entry GAP, got $recon" }
}

fun runCollectorIntegrationChecks(): Int {
    val (baseSessions, gaps) = checkMultiSessionLifecycleAndRestartUniqueness()
    val launches = checkFailedLaunchAndOrphanTapPreserved()
    val catalogue = checkCatalogueLifecyclePartialGapAndZeroFutureLeakage()
    val usage = checkUsageImportSingleBatchDedupExclusionsLockPersistenceAndClockJump()
    checkUnfilteredV05ClockJumpAroundHomeEntry()
    checkV02OutOfOrderFutureBatchExcluded()
    checkV03SkippedEntryEmitsGapAndNoFalseRemoved()

    val events = usage.eventRows.map(CollectorCoordinatorLogic::toUsageEventRecord)
    val windows = usage.importLogs.flatMap { UsageImportLogic.clockJumpWindows(it.gapNotes) }
    val history = catalogue.map(CollectorCoordinatorLogic::toCatalogueEntryRecord)
    val enrichedSessions = baseSessions.map { session ->
        val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
            session.entryWallMs, session.entryElapsedRealtimeMs, session.bootCount, windows,
            events, usageAccessGranted = true, coverage = CollectorCoordinatorLogic.mergeCoverage(
                usage.importLogs.filter { it.status == "success" }.map { it.queryStartWallMs until it.queryEndWallMs }
            ), catalogueHistory = history
        )
        checkNotNull(CollectorCoordinatorLogic.computeSessionContextUpdate(session, resolved))
    }
    val first = enrichedSessions.single { it.sessionId == "run-A:1" }
    check(first.contextStatus == "clockJump" && first.prevAppAgeMs == null)
    check(first.prevAppEventWallMs == 11_500L && first.prevAppPackage == "com.example.reader")
    check(first.catalogueSeq == 1L && first.gapFlag == "unverifiedExclusions")

    val fixture = PipelineFixture(
        usageEvents = usage.eventRows,
        homeSessions = enrichedSessions,
        launchEvents = launches,
        catalogueHistory = catalogue,
        importLogs = usage.importLogs,
        sessionGaps = gaps,
    )
    requireCheck(fixture.sessionGaps.any { it.reason == SessionGapCodes.STALE_INSTANCE && it.sessionId == null }) {
        "Orphan staleInstance gap must remain recorded in session_gaps"
    }

    checkFullFiveFileCsvExportParityAndTamperDetection(fixture)
    return 9
}

fun main() {
    val count = runCollectorIntegrationChecks()
    println("CollectorIntegrationChecks: PASS ($count checks)")
}

/** Rebuild decisions from the five written CSVs under the fixture's known access state. */
internal fun checkRecomputedExport(texts: Map<String, String>, usageAccessGranted: Boolean = true) {
    fun rows(name: String) = parseRfc4180Rows(texts.getValue(name)).drop(1)
    val logs = rows(CollectorSchema.CSV_IMPORT_LOG).filter { it[8] == "success" || it[8] == "partial" }
    val windows = logs.flatMap { UsageImportLogic.clockJumpWindows(it[13]) }
    val events = rows(CollectorSchema.CSV_USAGE_EVENTS).map { r ->
        check(r[4].isEmpty())
        UsageImportLogic.UsageEventRecord(
            r[1], r[2].toInt(), r[3].toLong(), null, r[5].toInt(), r[6], r[7].ifEmpty { null },
            r[8], r[9].toInt(), r[10]
        )
    }
    val history = rows(CollectorSchema.CSV_CATALOGUE_HISTORY).map { r ->
        CatalogueEntryRecord(
            r[1].toLong(), r[2].toLong(), r[3].toLong(), r[4], r[5], r[6], r[7], r[8].toLongOrNull(),
            r[9], r[10].toIntOrNull(), r[11], r[12].toInt(), r[13].toIntOrNull(), r[14].ifEmpty { null }
        )
    }
    val sessions = rows(CollectorSchema.CSV_HOME_SESSIONS)
    check(sessions.isNotEmpty())
    for (r in sessions) {
        val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
            r[3].toLong(), r[4].toLong(), r[11].toIntOrNull(), windows, events,
            usageAccessGranted = usageAccessGranted, coverage = CollectorCoordinatorLogic.mergeCoverage(
                logs.filter { it[8] == "success" }.map { it[1].toLong() until it[2].toLong() },
                rows(CollectorSchema.CSV_IMPORT_LOG).filter { it[2].toLong() < it[1].toLong() }
                    .map { it[2].toLong() until it[1].toLong() } +
                    logs.flatMap { UsageImportLogic.rollbackBackfills(it[13]) }
            ), catalogueHistory = history
        )
        val ctx = resolved.context
        val expected = listOf(
            ctx.prevAppId, ctx.prevAppPackage, ctx.prevAppClass, ctx.prevAppEventWallMs,
            ctx.prevAppAgeMs, ctx.contextStatus, ctx.exclusionPolicyVersion, resolved.catalogueSeq
        ).map { it?.toString().orEmpty() }
        check(r.subList(12, 20) == expected) { "Exported context or catalogue disagrees with evidence for ${r[0]}" }
        check(resolved.gapFlagToMerge.orEmpty().split(',').all { it in r[8].split(',') })
    }
}
