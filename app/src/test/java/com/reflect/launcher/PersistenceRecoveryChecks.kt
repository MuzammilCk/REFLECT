package com.reflect.launcher

import java.io.StringWriter

private fun session(run: String, seq: Long, at: Long) = HomeSessionRow(
    "$run:$seq", run, seq, at, at, timezoneId = "UTC", utcOffsetMs = 0,
    bootCount = 1, entryInstanceId = 1
)

private fun gap(run: String, id: String? = null, reason: String = SessionGapCodes.PROCESS_START) =
    SessionGapRow(processRunId = run, sessionId = id, wallMs = 310, elapsedRealtimeMs = 310,
        instanceId = 1, reason = reason, timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1)

private fun event(at: Long, pkg: String) = UsageImportLogic.RawUsageEvent(at, 1, pkg, null)

private fun batch(run: String, seq: Long, start: Long, end: Long, vararg events: UsageImportLogic.RawUsageEvent,
                  status: String? = null) = UsageImportLogic.buildImportBatch(
    run, seq, start, end, end, end, "UTC", 0, 1, events.toList(), previousQueryEndWallMs = start,
    statusOverride = status, failureCategory = if (status == "partial") "queryFailed" else null
)

private val UsageImportLogic.UsageImportResult.log get() = CollectorCoordinatorLogic.toImportLogRow(importLog)
private fun CollectorStore.commit(result: UsageImportLogic.UsageImportResult) =
    insertUsageImportBatch(result.log, result.events.map(CollectorCoordinatorLogic::toUsageEventRow))

// Same SQLite sources and resolver used by CollectorCoordinator.persistEntry.
private fun CollectorStore.entry(row: HomeSessionRow): HomeSessionRow {
    val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        row.entryWallMs, row.entryElapsedRealtimeMs, row.bootCount, queryClockJumpWindows(),
        queryAllUsageEventsForContext().map(CollectorCoordinatorLogic::toUsageEventRecord),
        usageAccessGranted = true, coverage = completedCoverage(),
        catalogueHistory = queryCatalogueHistoryAll().map(CollectorCoordinatorLogic::toCatalogueEntryRecord)
    )
    return checkNotNull(CollectorCoordinatorLogic.computeSessionContextUpdate(row, resolved))
}

private fun CollectorStore.export(damage: (String, String) -> String = { _, body -> body }): Map<String, String> {
    val files = mutableMapOf<String, String>()
    val summary = exportAllCsvVerified({ name -> object : StringWriter() {
        override fun close() { files[name] = toString() }
    } }, { name -> damage(name, files.getValue(name)).byteInputStream() })
    check(summary.parityVerified && files.size == 5)
    return files
}

private val baseline = CatalogueHistoryRow(
    catalogueSeq = 1, effectiveWallMs = 50, effectiveElapsedRealtimeMs = 50,
    changeType = "INITIAL", appId = "A/M@u0", packageName = "A", className = "M",
    userSerial = 0, historicalLabel = "A", isLaunchable = 1, timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1
)

internal fun checkInterruptedReconciliation(store: CollectorStore) {
    check(store.enqueueSessionGap(gap("a")))
    check(store.enqueueCatalogueBatch(listOf(baseline)))
    val first = batch("a", 1, 50, 120, event(100, "A"))
    check(store.commit(first) == UsageImportCounts(1, 1, 0))
    for ((i, time) in listOf(110L, 200L, 210L).withIndex()) {
        val row = store.entry(session("a", i + 1L, time))
        if (time < 120) check(row.contextStatus == "resolved" && row.prevAppPackage == "A")
        else check(row.contextStatus == "pendingImport" && row.prevAppPackage == null)
        check(store.enqueueSessionEntry(row))
    }
    check(store.enqueueSessionExit("a:1", 115, 115, "stopped", 1))
    check(store.enqueueSessionGap(gap("a", "a:2", "receiverDetached")))
    check(store.enqueueLaunchEvent(LaunchEventRow(
        "a:1", "a", 1, "a:1", 111, 111, 112, 112, "A/M@u0", "A", "M", 0,
        "requested", timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1
    )))
    val second = batch("a", 2, 120, 300, event(150, "B"))
    check(store.commit(second) == UsageImportCounts(1, 1, 0))
    check(store.queryLastCompletedImportEnd() == 300L)
    // Stop here, before any reconciliation. The next incremental query starts AFTER these entries.
}

internal fun checkRecoveredReconciliation(store: CollectorStore) {
    check(store.enqueueSessionGap(gap("b")))
    check(store.flush())
    val before = parseRfc4180Rows(store.export().getValue("home_sessions.csv")).drop(1)
    check(before.first()[17] == "resolved" && before.first()[13] == "A")
    val next = batch("b", 1, 300, 400, event(350, "future"))
    check(store.commit(next) == UsageImportCounts(1, 1, 0))
    store.reconcileSessionsAfterImport(next.log, true)
    val rows = store.querySessionsForContextReconciliation(0)
    check(rows.drop(1).all { it.prevAppPackage == "B" }) { "Stale after next import: ${rows.map { it.prevAppPackage }}" }
    check(before.drop(1).all { row -> row[17] == "pendingImport" && row.subList(12, 17).all { it.isEmpty() } })
    check(rows.first().terminationReason == "stopped" && rows.first().exitWallMs == 115L)
    check(rows.drop(1).all { it.exitWallMs == null && it.terminationReason == null && "openAcrossProcessStart" in it.gapFlag.orEmpty() })
    check("receiverDetached" in rows[1].gapFlag.orEmpty())
    check(store.reconcileSessionsAfterImport(next.log, true) == 0)
    check(store.enqueueSessionEntry(store.entry(session("b", 1, 410))))
    check(store.enqueueLaunchEvent(LaunchEventRow(
        "b:1", "b", 1, "b:1", 420, 420, 421, 421, "A/M@u0", "A", "M", 0,
        "requested", timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1
    )))
    val files = store.export()
    checkRecomputedExport(files)
    for (name in listOf("home_sessions.csv", "launch_events.csv", "import_log.csv", "usage_events.csv")) {
        val ids = parseRfc4180Rows(files.getValue(name)).drop(1).map { it.first() }
        check(ids.size == ids.distinct().size)
    }
    val counts = store.querySummaryCounts()
    check(counts.homeSessionsCount == 4L && counts.launchEventsCount == 2L && counts.sessionGapCount == 3L)
    check(counts.usageEventsCount == 3L && counts.importLogCount == 3L && counts.writeErrorCount == 0L)
    check(counts.catalogueHistoryCount == 1L && counts.lastCatalogueSeq == 1L)
    check(counts.schemaVersion == 1 && counts.exportFormatVersion == CollectorSchema.EXPORT_FORMAT_VERSION)
}

internal fun checkPersistedOrdering(store: CollectorStore) {
    check(store.enqueueSessionGap(gap("x")))
    val partial = batch("x", 2, 50, 220, event(100, "A"), event(150, "B"), status = "partial")
    check(store.commit(partial) == UsageImportCounts(2, 2, 0))
    val row = store.entry(session("x", 1, 200))
    check(row.contextStatus == "pendingImport" && row.prevAppPackage == null)
    check(store.enqueueSessionEntry(row))
    val retry = batch("x", 10, 50, 250, event(150, "C"), event(150, "B"), event(230, "future"))
    check(store.commit(retry) == UsageImportCounts(3, 2, 1))
    store.reconcileSessionsAfterImport(retry.log, true)
    val next = store.entry(session("y", 1, 201))
    check(next.contextStatus == "ambiguousUsageOrder") { "Lost tie: ${next.contextStatus} ${next.prevAppPackage}" }
    check(store.enqueueSessionEntry(next))
    val duplicate = batch("y", 1, 50, 260, event(150, "C"), event(150, "B"))
    check(store.commit(duplicate) == UsageImportCounts(2, 0, 2))
    check(store.reconcileSessionsAfterImport(duplicate.log, true) == 0)
    val files = store.export()
    val sessions = parseRfc4180Rows(files.getValue("home_sessions.csv")).drop(1)
    check(sessions.size == 2 && sessions.all { it[17] == "ambiguousUsageOrder" &&
        "ambiguousUsageOrder" in it[8] && it.subList(12, 17).all(String::isEmpty) })
    check(parseRfc4180Rows(files.getValue("usage_events.csv")).drop(1).all { it[4].isEmpty() })
    checkRecomputedExport(files)
}

internal fun checkCoverageAndRollback(store: CollectorStore) {
    val a = batch("t", 1, 0, 120, event(100, "A"))
    store.commit(a)
    val old = store.entry(session("t", 1, 110))
    check(old.contextStatus == "resolved")
    store.insertSessionEntry(old)
    // A late resume is written before the duplicate import ID fails. Roll both data
    // and the in-transaction invalidation back, leaving the previous context intact.
    val bad = batch("t", 1, 0, 120, event(105, "phantom"))
    check(runCatching { store.commit(bad) }.isFailure)
    check(store.queryAllUsageEventsForContext().single().packageName == "A")
    check(store.querySessionsForContextReconciliation(0).single().contextStatus == "resolved")
    val pending = store.entry(session("t", 2, 250))
    check(pending.contextStatus == "pendingImport" && pending.prevAppId == null)
    // Simulate the legacy stale state on upgrade. A new process must clear it
    // before a successful query can mask why the old row was untrustworthy.
    store.insertSessionEntry(pending.copy(contextStatus = "resolved", prevAppPackage = "A",
        prevAppId = "A/", prevAppEventWallMs = 100, prevAppAgeMs = 150))
    store.insertSessionGap(gap("next"))
    check(store.querySessionsForContextReconciliation().single().prevAppPackage == null)
    val overlap = batch("t", 2, 200, 300)
    store.commit(overlap)
    store.reconcileSessionsAfterImport(overlap.log, true)
    check(store.queryLastCompletedImportEnd() == 120L)
    check(store.querySessionsForContextReconciliation().single().contextStatus == "pendingImport")
    val partial = batch("t", 3, 120, 310, event(130, "B"), status = "partial")
    store.commit(partial)
    store.reconcileSessionsAfterImport(partial.log, true)
    check(store.querySessionsForContextReconciliation().single().prevAppId == null)
    val full = batch("t", 4, 120, 320, event(130, "B"))
    store.commit(full)
    store.reconcileSessionsAfterImport(full.log, true)
    check(store.queryLastCompletedImportEnd() == 320L)
    check(store.querySessionsForContextReconciliation(0).last().prevAppPackage == "B")
    checkRecomputedExport(store.export())
    check(runCatching { store.export { _, body -> body.dropLast(4) } }.exceptionOrNull() is ExportParityException)
}

internal fun checkBackwardsQuery(store: CollectorStore) {
    store.commit(batch("r", 1, 0, 300, event(240, "A")))
    val old = store.entry(session("r", 1, 250))
    check(old.prevAppPackage == "A")
    store.insertSessionEntry(old)
    store.insertSessionEntry(store.entry(session("r", 5, 247)))
    val invalid = batch("r", 2, 300, 250)
    check(invalid.log.status == "failed")
    store.commit(invalid)
    check(store.querySessionsForContextReconciliation().single().contextStatus == "pendingImport")
    store.insertSessionEntry(session("r", 2, 250).copy(contextStatus = "pendingImport"))
    store.insertSessionEntry(session("r", 3, 310).copy(contextStatus = "pendingImport"))
    for (retry in listOf(batch("r", 3, 300, 320), batch("r", 4, 200, 330, event(240, "A"), event(245, "B")))) {
        store.commit(retry)
        store.reconcileSessionsAfterImport(retry.log, true)
        val rows = store.querySessionsForContextReconciliation(0)
        check(rows.size == 4 && rows.drop(1).all { it.contextStatus == "pendingImport" && it.prevAppId == null })
        val exported = store.export()
        if (retry.log.queryEndWallMs == 320L) check(rows.first().prevAppPackage == "A")
        else {
            check(rows.first().contextStatus == "pendingImport" && rows.first().prevAppId == null)
            check("clockJump:backfillMs=300>245" in exported.getValue("import_log.csv"))
        }
        checkRecomputedExport(exported)
    }
    val clean = batch("r", 5, 330, 400, event(335, "C"))
    store.commit(clean)
    check(store.entry(session("r", 4, 350)).prevAppPackage == "C")
}
