package com.reflect.launcher

import java.io.StringWriter

/** Run only against an isolated, empty synthetic store. Exercises the actual SQLite adapter. */
internal fun checkCollectorPersistence(store: CollectorStore) {
    // Mirror HomeActivity.onCreate. The processStart gap opens the DB on its writer.
    check(store.enqueueSessionGap(SessionGapRow(
        processRunId = "synthetic", wallMs = 90, elapsedRealtimeMs = 90, instanceId = 1,
        reason = SessionGapCodes.PROCESS_START, timezoneId = "UTC", utcOffsetMs = 0
    )))
    check(store.flush() && store.querySummaryCounts().homeSessionsCount == 0L)
    fun batch(seq: Long, partial: Boolean): UsageImportLogic.UsageImportResult {
        val events = listOf(
            UsageImportLogic.RawUsageEvent(300, 1, "future", "M"),
            UsageImportLogic.RawUsageEvent(150, 1, "before", "M")
        )
        return UsageImportLogic.buildImportBatch(
            "synthetic", seq, 100, if (partial) 350 else 400, 401, 401, "UTC", 0, 1,
            if (partial) events.take(1) else events,
            statusOverride = if (partial) "partial" else "success",
            failureCategory = if (partial) "queryFailed" else null
        )
    }

    fun persist(result: UsageImportLogic.UsageImportResult, granted: Boolean = true): UsageImportCounts {
        val log = CollectorCoordinatorLogic.toImportLogRow(result.importLog)
        val counts = store.insertUsageImportBatch(log, result.events.map(CollectorCoordinatorLogic::toUsageEventRow))
        store.reconcileSessionsAfterImport(log, usageAccessGranted = granted)
        return counts
    }

    fun export(): Map<String, String> {
        val texts = mutableMapOf<String, String>()
        val summary = store.exportAllCsvVerified(
            writerProvider = { name -> object : StringWriter() {
                override fun close() { texts[name] = toString() }
            } },
            readBackProvider = { name -> texts.getValue(name).byteInputStream() }
        )
        check(summary.parityVerified && texts.size == 5)
        return texts
    }

    val first = CatalogueHistoryRow(
        catalogueSeq = 1, effectiveWallMs = 100, effectiveElapsedRealtimeMs = 100,
        changeType = "INITIAL", appId = "A/M@u0", packageName = "A", className = "M",
        userSerial = 0, historicalLabel = "A", isLaunchable = 1, timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1
    )
    check(store.enqueueCatalogueBatch(listOf(first)))
    check(store.flush())
    val base = HomeSessionRow(
        "synthetic:1", "synthetic", 1, 200, 200, gapFlag = "receiverDetached",
        timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1, entryInstanceId = 1
    )
    val denied = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        base.entryWallMs, base.entryElapsedRealtimeMs, base.bootCount, store.queryClockJumpWindows(),
        emptyList(), usageAccessGranted = false, importAvailable = store.hasSuccessfulOrPartialImport(),
        catalogueHistory = store.queryCatalogueHistoryAll().map(CollectorCoordinatorLogic::toCatalogueEntryRecord)
    )
    val home = checkNotNull(CollectorCoordinatorLogic.computeSessionContextUpdate(base, denied))
    check(store.enqueueSessionEntry(home))
    val attempt = UsageImportLogic.permissionDeniedResult("synthetic", 1, 100, 210, 211, 211, "UTC", 0, 1)
    check(persist(attempt, granted = false) == UsageImportCounts(0, 0, 0))
    check(!store.hasSuccessfulOrPartialImport() && store.queryLastCompletedImportEnd() == null)
    val early = export()
    val deniedRow = parseRfc4180Rows(early.getValue(CollectorSchema.CSV_HOME_SESSIONS)).drop(1).single()
    check(deniedRow[17] == "missingUsageAccess" && deniedRow.subList(12, 17).all { it.isEmpty() })
    val deniedLog = parseRfc4180Rows(early.getValue(CollectorSchema.CSV_IMPORT_LOG)).drop(1).single()
    check(deniedLog[8] == "permissionDenied" && deniedLog[10] == "0" && "usageAccessDenied" in deniedLog[13])
    checkRecomputedExport(early, usageAccessGranted = false)

    check(persist(batch(2, true)) == UsageImportCounts(1, 1, 0))
    check(store.queryLastCompletedImportEnd() == null && store.hasSuccessfulOrPartialImport())
    check(store.querySessionsForContextReconciliation(100).single().contextStatus == "noPriorRealApp")

    // Deliberately stale links must be cleared when entry clocks cannot be compared.
    check(store.enqueueSessionEntry(home.copy(sessionId = "synthetic:2", sessionSeq = 2, bootCount = null)))
    check(store.enqueueSessionEntry(home.copy(sessionId = "synthetic:3", sessionSeq = 3, bootCount = 2)))
    check(store.enqueueSessionEntry(home.copy(sessionId = "synthetic:4", sessionSeq = 4,
        entryWallMs = 310, entryElapsedRealtimeMs = 310)))
    check(store.enqueueCatalogueBatch(listOf(first.copy(
        catalogueSeq = 2, effectiveWallMs = 150, effectiveElapsedRealtimeMs = 300,
        changeType = "ADDED", appId = "B/M@u0", packageName = "B", historicalLabel = "B"
    ))))

    check(persist(batch(3, false)) == UsageImportCounts(2, 1, 1))
    check(store.queryLastCompletedImportEnd() == 400L)
    check(store.queryAllUsageEventsForContext().map { it.originalOrderIndex } == listOf(0, 1))
    check(store.queryClockJumpWindows() == listOf(150L until 300L))
    val sessions = store.querySessionsForContextReconciliation(100).associateBy { it.sessionSeq }
    val entry = sessions.getValue(1)
    check(entry.contextStatus == "clockJump" && entry.prevAppAgeMs == null && entry.prevAppPackage == "before")
    check(entry.catalogueSeq == 1L && entry.gapFlag == "receiverDetached,unverifiedExclusions")
    for (seq in listOf(2L, 3L)) {
        val unknown = sessions.getValue(seq)
        check(unknown.catalogueSeq == null && "catalogueTimeUncertain" in unknown.gapFlag.orEmpty())
    }
    val after = sessions.getValue(4)
    check(after.contextStatus == "resolved" && after.prevAppAgeMs == 10L && after.catalogueSeq == 2L)
    check(store.querySummaryCounts().writeErrorCount == 0L)

    val texts = export()
    val imports = parseRfc4180Rows(texts.getValue(CollectorSchema.CSV_IMPORT_LOG)).drop(1)
    check(imports.single { it[8] == "success" }.subList(10, 13) == listOf("2", "1", "1"))
    checkRecomputedExport(texts)
}
