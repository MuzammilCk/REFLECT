package com.reflect.launcher

/**
 * Pure-Kotlin (zero Android imports) regression checks for [CollectorCoordinatorLogic]
 * covering V01 (including stale-'resolved' A -> B), V04, V05, V07+V02, V10, and
 * `hasUnverifiedExclusions` -> `gapFlagToMerge`.
 */
private fun requireCheck(condition: Boolean, message: () -> String) {
    if (!condition) {
        throw AssertionError(message())
    }
}

private fun sessionRow(
    sessionId: String,
    entryWallMs: Long,
    contextStatus: String? = null,
    prevAppPackage: String? = null,
    prevAppClass: String? = null,
    prevAppEventWallMs: Long? = null,
    prevAppAgeMs: Long? = null,
    gapFlag: String? = null,
    exclusionPolicyVersion: String? = UsageImportLogic.EXCLUSION_POLICY_VERSION,
    catalogueSeq: Long? = null,
): HomeSessionRow {
    val prevAppId = if (prevAppPackage != null) {
        UsageImportLogic.formatAppId(prevAppPackage, prevAppClass)
    } else {
        null
    }
    return HomeSessionRow(
        sessionId = sessionId,
        processRunId = "run-1",
        sessionSeq = 1L,
        entryWallMs = entryWallMs,
        entryElapsedRealtimeMs = entryWallMs,
        timezoneId = "Asia/Kolkata",
        utcOffsetMs = 19_800_000,
        bootCount = 7,
        gapFlag = gapFlag,
        prevAppId = prevAppId,
        prevAppPackage = prevAppPackage,
        prevAppClass = prevAppClass,
        prevAppEventWallMs = prevAppEventWallMs,
        prevAppAgeMs = prevAppAgeMs,
        contextStatus = contextStatus,
        exclusionPolicyVersion = exclusionPolicyVersion,
        catalogueSeq = catalogueSeq,
        entryInstanceId = 1,
    )
}

private fun usageRow(
    importBatchId: String,
    orderIndex: Int,
    eventWallMs: Long,
    packageName: String,
    className: String,
): UsageEventRow = UsageEventRow(
    localEventId = orderIndex + 1L,
    importBatchId = importBatchId,
    originalOrderIndex = orderIndex,
    eventWallMs = eventWallMs,
    eventElapsedRealtimeMs = null,
    eventType = UsageImportLogic.EVENT_ACTIVITY_RESUMED,
    packageName = packageName,
    className = className,
    timezoneId = "Asia/Kolkata",
    utcOffsetMs = 19_800_000,
    dedupKey = UsageImportLogic.computeDedupKey(
        eventWallMs = eventWallMs,
        eventType = UsageImportLogic.EVENT_ACTIVITY_RESUMED,
        packageName = packageName,
        className = className,
        sameTupleOrdinal = 0,
    ),
)

private fun catalogueRow(
    seq: Long,
    effectiveWallMs: Long,
    pkg: String,
    label: String,
): CatalogueEntryRecord = CatalogueEntryRecord(
    catalogueSeq = seq,
    effectiveWallMs = effectiveWallMs,
    effectiveElapsedRealtimeMs = effectiveWallMs,
    changeType = if (seq == 1L) CatalogueLogic.CHANGE_INITIAL else CatalogueLogic.CHANGE_ADDED,
    appId = CatalogueLogic.buildAppId(pkg, ".Main", 0L),
    packageName = pkg,
    className = ".Main",
    userSerial = 0L,
    historicalLabel = label,
    isLaunchable = 1,
    timezoneId = "Asia/Kolkata",
    utcOffsetMs = 19_800_000,
    bootCount = 7,
    gapNote = null,
)

private fun checkV01StaleResolvedAndPendingReconciliation() {
    val importA = listOf(
        CollectorCoordinatorLogic.toUsageEventRecord(
            usageRow("imp:run-1:1", 0, 100L, "com.example.a", ".A")
        )
    )
    // Historical A alone is insufficient. Require a continuous successful
    // interval starting no later than A, covering the entry millisecond too.
    fun context(vararg coverage: LongRange) = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        200, 200, 7, emptyList(), importA, true,
        CollectorCoordinatorLogic.mergeCoverage(coverage.toList()), catalogueHistory = emptyList()
    ).context
    for (candidate in listOf(context(), context(0L until 200), context(0L until 140, 141L until 300))) {
        check(candidate.contextStatus == "pendingImport" && candidate.prevAppPackage == null)
    }
    check(context(140L until 201, 100L until 140).contextStatus == "resolved")
    // A previously covered estimate must still reconcile when a retry adds B.
    val initialResolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        entryElapsedRealtimeMs = 200L,
        entryBootCount = 7,
        clockJumpWindows = emptyList(),
        entryWallMs = 200L,
        allEvents = importA,
        usageAccessGranted = true,
        coverage = listOf(0L until 300L),
        catalogueHistory = emptyList(),
    )
    requireCheck(
        initialResolved.context.contextStatus == UsageImportLogic.CTX_RESOLVED &&
            initialResolved.context.prevAppPackage == "com.example.a"
    ) { "Expected initial stale resolution to A, got $initialResolved" }

    val staleSession = sessionRow(
        sessionId = "run-1:2",
        entryWallMs = 200L,
        contextStatus = initialResolved.context.contextStatus,
        prevAppPackage = initialResolved.context.prevAppPackage,
        prevAppClass = initialResolved.context.prevAppClass,
        prevAppEventWallMs = initialResolved.context.prevAppEventWallMs,
        prevAppAgeMs = initialResolved.context.prevAppAgeMs,
        gapFlag = initialResolved.gapFlagToMerge,
        exclusionPolicyVersion = initialResolved.context.exclusionPolicyVersion,
    )
    val olderResolved = sessionRow(
        sessionId = "run-1:1",
        entryWallMs = 50L,
        contextStatus = UsageImportLogic.CTX_RESOLVED,
        prevAppPackage = "com.example.old",
        prevAppClass = ".Old",
        prevAppEventWallMs = 20L,
        prevAppAgeMs = 30L,
    )

    // Import B covers [100, 300] and contains B at 180.
    val importStartWallMs = 100L
    requireCheck(CollectorCoordinatorLogic.shouldReconcileSession(staleSession, importStartWallMs)) {
        "V01: stale 'resolved' session at entry=200 >= importStart=100 must be reconciled"
    }
    requireCheck(!CollectorCoordinatorLogic.shouldReconcileSession(olderResolved, importStartWallMs)) {
        "Older 'resolved' session at entry=50 < importStart=100 should not be force-reconciled"
    }

    val allEventsAfterB = importA + CollectorCoordinatorLogic.toUsageEventRecord(
        usageRow("imp:run-1:2", 0, 180L, "com.example.b", ".B")
    )
    val reconciledB = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        entryElapsedRealtimeMs = 200L,
        entryBootCount = 7,
        clockJumpWindows = emptyList(),
        entryWallMs = staleSession.entryWallMs,
        allEvents = allEventsAfterB,
        usageAccessGranted = true,
        coverage = listOf(0L until 300L),
        catalogueHistory = emptyList(),
    )
    val update = CollectorCoordinatorLogic.computeSessionContextUpdate(staleSession, reconciledB)
    requireCheck(
        update != null &&
            update.sessionId == "run-1:2" &&
            update.contextStatus == UsageImportLogic.CTX_RESOLVED &&
            update.prevAppPackage == "com.example.b" &&
            update.prevAppClass == ".B" &&
            update.prevAppEventWallMs == 180L &&
            update.prevAppAgeMs == 20L
    ) { "V01: expected stale 'resolved' A -> B reconciliation update, got $update" }

    // Idempotency: once updated to B with unverifiedExclusions merged, no redundant write occurs.
    val updatedRow = checkNotNull(update)
    requireCheck(CollectorCoordinatorLogic.computeSessionContextUpdate(updatedRow, reconciledB) == null) {
        "Expected null update when session already matches resolved context and gap flags"
    }

    // Gap-only merge when context matches but unverifiedExclusions is not yet in gap_flag.
    val missingGapRow = updatedRow.copy(gapFlag = "screenOffWithoutLockEvidence")
    val gapOnlyUpdate = CollectorCoordinatorLogic.computeSessionContextUpdate(missingGapRow, reconciledB)
    requireCheck(
        gapOnlyUpdate?.gapFlag == "screenOffWithoutLockEvidence,unverifiedExclusions,catalogueTimeUncertain"
    ) { "Expected unverifiedExclusions gap-only merge, got $gapOnlyUpdate" }

    // pendingImport, missingUsageAccess, noPriorRealApp, and null all reconcile to resolved.
    for (status in listOf(
        null,
        UsageImportLogic.CTX_PENDING_IMPORT,
        UsageImportLogic.CTX_MISSING_USAGE_ACCESS,
        UsageImportLogic.CTX_NO_PRIOR_REAL_APP,
    )) {
        val candidate = sessionRow(sessionId = "run-1:s-$status", entryWallMs = 200L, contextStatus = status)
        requireCheck(CollectorCoordinatorLogic.shouldReconcileSession(candidate, minEntryWallMs = 5_000L)) {
            "V01: status=$status must always reconcile even before minEntryWallMs"
        }
        val statusUpdate = CollectorCoordinatorLogic.computeSessionContextUpdate(candidate, reconciledB)
        requireCheck(
            statusUpdate != null &&
                statusUpdate.contextStatus == UsageImportLogic.CTX_RESOLVED &&
                statusUpdate.prevAppPackage == "com.example.b"
        ) { "V01: status=$status must reconcile to B, got $statusUpdate" }
    }
}

private fun checkSuccessCursor() {
    val importLogs = listOf(
        ImportLogRow("imp:1", 0L, 100L, 101L, 1L, "UTC", 0, 1, UsageImportLogic.STATUS_SUCCESS, null, 2, 2, 0, null),
        ImportLogRow("imp:2", 100L, 200L, 201L, 2L, "UTC", 0, 1, UsageImportLogic.STATUS_PARTIAL, "partialRead", 1, 1, 0, "partial"),
        ImportLogRow("imp:3", 100L, 300L, 301L, 3L, "UTC", 0, 1, UsageImportLogic.STATUS_FAILED, "queryFailed", 0, 0, 0, null),
        ImportLogRow("imp:4", 100L, 400L, 401L, 4L, "UTC", 0, 1, UsageImportLogic.STATUS_PERMISSION_DENIED, "permissionDenied", 0, 0, 0, null),
    )
    // Strictly 'success'-only watermark (mirrors CollectorStore.queryLastCompletedImportEnd).
    val lastCompletedEnd = importLogs
        .filter { it.status == UsageImportLogic.STATUS_SUCCESS && it.queryEndWallMs > 0L }
        .maxOfOrNull { it.queryEndWallMs }
    requireCheck(lastCompletedEnd == 100L) {
        "V04: partial/failed/denied must never advance watermark; got $lastCompletedEnd"
    }

    val incremental = CollectorCoordinatorLogic.computeNextImportWindow(
        lastCompletedEndWallMs = lastCompletedEnd,
        nowWallMs = 1_000L,
        mode = CollectorCoordinatorLogic.ImportMode.INCREMENTAL,
    )
    requireCheck(
        incremental.startWallMs == 100L &&
            incremental.endWallMs == 1_000L &&
            incremental.previousQueryEndWallMs == 100L
    ) { "V04: next INCREMENTAL must retry from 100 (not partial 200), got $incremental" }

    // First import requests all retained history with null previousQueryEndWallMs.
    val firstNow = 500_000_000L
    val firstWindow = CollectorCoordinatorLogic.computeNextImportWindow(
        lastCompletedEndWallMs = null,
        nowWallMs = firstNow,
        mode = CollectorCoordinatorLogic.ImportMode.INCREMENTAL,
    )
    requireCheck(
        firstWindow.startWallMs == 0L &&
            firstWindow.endWallMs == firstNow &&
            firstWindow.previousQueryEndWallMs == null
    ) { "First import window mismatch: $firstWindow" }

    // Backward wall-clock jump preserves start > end so UsageImporter fails loudly as invalidRange.
    val backwardJump = CollectorCoordinatorLogic.computeNextImportWindow(
        lastCompletedEndWallMs = 5_000L,
        nowWallMs = 1_000L,
        mode = CollectorCoordinatorLogic.ImportMode.INCREMENTAL,
    )
    requireCheck(backwardJump.startWallMs == 5_000L && backwardJump.endWallMs == 1_000L) {
        "Backward wall-clock jump must pass invalid range through without clamping, got $backwardJump"
    }
}

private fun checkV05UnfilteredClockJumpAroundHomeEntry() {
    val unfilteredEvents = listOf(
        usageRow("imp:jump:1", 0, 300L, "com.example.after", ".After"),
        usageRow("imp:jump:1", 1, 150L, "com.example.before", ".Before"),
    ).map(CollectorCoordinatorLogic::toUsageEventRecord)

    val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        entryElapsedRealtimeMs = 200L,
        entryBootCount = 7,
        clockJumpWindows = emptyList(),
        entryWallMs = 200L,
        allEvents = unfilteredEvents,
        usageAccessGranted = true,
        coverage = listOf(0L until 300L),
        catalogueHistory = emptyList(),
    )
    requireCheck(
        resolved.context.contextStatus == UsageImportLogic.CTX_CLOCK_JUMP &&
            resolved.context.prevAppAgeMs == null &&
            resolved.context.prevAppPackage == "com.example.before"
    ) { "V05: unfiltered [300, 150] around 200 must yield clockJump with null prevAppAgeMs, got $resolved" }

    // Reconciling a previously 'resolved' session with clockJump clears prevAppAgeMs honestly.
    val stale = sessionRow(
        sessionId = "run-1:jump",
        entryWallMs = 200L,
        contextStatus = UsageImportLogic.CTX_RESOLVED,
        prevAppPackage = "com.example.before",
        prevAppClass = ".Before",
        prevAppEventWallMs = 150L,
        prevAppAgeMs = 50L,
    )
    val update = CollectorCoordinatorLogic.computeSessionContextUpdate(stale, resolved)
    requireCheck(
        update != null &&
            update.contextStatus == UsageImportLogic.CTX_CLOCK_JUMP &&
            update.prevAppAgeMs == null
    ) { "V05: reconciliation must update stale resolved session to clockJump with null age, got $update" }
}

private fun checkV07AndV02EntryBoundedCatalogueSeq() {
    val history = listOf(
        catalogueRow(seq = 1L, effectiveWallMs = 100L, pkg = "com.example.a", label = "A"),
        catalogueRow(seq = 2L, effectiveWallMs = 300L, pkg = "com.example.b", label = "B"),
        catalogueRow(seq = 3L, effectiveWallMs = 150L, pkg = "com.example.c", label = "C"),
        catalogueRow(seq = 4L, effectiveWallMs = 500L, pkg = "com.example.d", label = "D"),
    )
    val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        entryElapsedRealtimeMs = 200L,
        entryBootCount = 7,
        clockJumpWindows = emptyList(),
        entryWallMs = 200L,
        allEvents = emptyList(),
        usageAccessGranted = true,
        coverage = listOf(0L until 300L),
        catalogueHistory = history,
    )
    requireCheck(resolved.catalogueSeq == 3L) {
        "V07+V02: entry at 200 must link to targetSeq=3 (not latest async seq=4), got ${resolved.catalogueSeq}"
    }
    val recon = CatalogueLogic.reconstructAtWallMsWithStatus(history, 200L)
    requireCheck(
        recon.targetSeq == 3L &&
            recon.candidates.map { it.packageName }.toSet() == setOf("com.example.a", "com.example.c") &&
            recon.candidates.none { it.packageName == "com.example.b" || it.packageName == "com.example.d" } &&
            CatalogueLogic.GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED in recon.gapNotes
    ) { "V02: reconstruction at 200 leaked future batch B/D or missed gap note: $recon" }

    val staleAsyncSession = sessionRow(
        sessionId = "run-1:cat",
        entryWallMs = 200L,
        contextStatus = resolved.context.contextStatus,
        exclusionPolicyVersion = resolved.context.exclusionPolicyVersion,
        gapFlag = resolved.gapFlagToMerge,
        catalogueSeq = 4L,
    )
    val catUpdate = CollectorCoordinatorLogic.computeSessionContextUpdate(staleAsyncSession, resolved)
    requireCheck(catUpdate != null && catUpdate.catalogueSeq == 3L) {
        "V07: stale async catalogueSeq=4 must update to entry-bounded catalogueSeq=3, got $catUpdate"
    }
}

private fun checkOverlapAndLongAbsence() {
    val nowWallMs = 200_000_000L
    val lastSuccessEnd = 10_000_000L

    // Explicit OVERLAP_1H window always starts at now - 1h and retains previousQueryEndWallMs.
    val overlap = CollectorCoordinatorLogic.computeNextImportWindow(
        lastCompletedEndWallMs = lastSuccessEnd,
        nowWallMs = nowWallMs,
        mode = CollectorCoordinatorLogic.ImportMode.OVERLAP_1H,
    )
    requireCheck(
        overlap.startWallMs == nowWallMs - CollectorCoordinatorLogic.DEFAULT_OVERLAP_MS &&
            overlap.endWallMs == nowWallMs &&
            overlap.previousQueryEndWallMs == lastSuccessEnd
    ) { "V10: OVERLAP_1H window mismatch: $overlap" }

    val resumed = CollectorCoordinatorLogic.computeNextImportWindow(
        lastSuccessEnd, nowWallMs, CollectorCoordinatorLogic.ImportMode.INCREMENTAL
    )
    check(resumed.startWallMs == lastSuccessEnd && resumed.endWallMs == nowWallMs)
    check(resumed.endWallMs - resumed.startWallMs > 86_400_000L)
    // A manual overlap alone would miss part of this interval.
    val batch = UsageImportLogic.buildImportBatch(
        processRunId = "run-1",
        batchSeq = 1L,
        queryStartWallMs = overlap.startWallMs,
        queryEndWallMs = overlap.endWallMs,
        attemptWallMs = nowWallMs + 10L,
        attemptElapsedRealtimeMs = 1_000L,
        timezoneId = "UTC",
        utcOffsetMs = 0,
        bootCount = 1L,
        rawEvents = emptyList(),
        previousQueryEndWallMs = overlap.previousQueryEndWallMs,
    )
    requireCheck(batch.importLog.gapNotes?.contains("unqueriedGap:missingInterval") == true) {
        "V10: disconnected overlap must record unqueriedGap, got ${batch.importLog.gapNotes}"
    }
}

private fun checkUnverifiedExclusionsGapFlag() {
    val withUnverified = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        entryElapsedRealtimeMs = 200L,
        entryBootCount = 7,
        clockJumpWindows = emptyList(),
        entryWallMs = 200L,
        allEvents = emptyList(),
        usageAccessGranted = true,
        coverage = listOf(0L until 300L),
        policy = UsageImportLogic.ExclusionPolicy(),
        catalogueHistory = listOf(catalogueRow(1, 100, "A", "A")),
    )
    requireCheck(withUnverified.gapFlagToMerge == CollectorCoordinatorLogic.GAP_UNVERIFIED_EXCLUSIONS) {
        "Expected gapFlagToMerge=unverifiedExclusions when policy has unverified targets, got ${withUnverified.gapFlagToMerge}"
    }

    val verifiedOnly = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
        entryElapsedRealtimeMs = 200L,
        entryBootCount = 7,
        clockJumpWindows = emptyList(),
        entryWallMs = 200L,
        allEvents = emptyList(),
        usageAccessGranted = true,
        coverage = listOf(0L until 300L),
        policy = UsageImportLogic.ExclusionPolicy(unverifiedExclusionTargets = emptyList()),
        catalogueHistory = listOf(catalogueRow(1, 100, "A", "A")),
    )
    requireCheck(verifiedOnly.gapFlagToMerge == null) {
        "Expected null gapFlagToMerge when policy has no unverified targets, got ${verifiedOnly.gapFlagToMerge}"
    }
}

private fun checkRollbackAndUnknownCatalogueTime() {
    val first = catalogueRow(1, 100, "A", "A")
    val later = catalogueRow(2, 150, "B", "B").copy(effectiveElapsedRealtimeMs = 300)
    fun resolve(rows: List<CatalogueEntryRecord>, boot: Int? = 7) =
        CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
            entryWallMs = 200, entryElapsedRealtimeMs = 200, entryBootCount = boot,
            clockJumpWindows = emptyList(), allEvents = emptyList(),
            usageAccessGranted = true, coverage = listOf(0L until 300L), catalogueHistory = rows
        )

    val history = listOf(first, later)
    check(CatalogueLogic.reconstructAtWallMsWithStatus(history, 200).targetSeq == 2L)
    check(resolve(history).catalogueSeq == 1L)
    // A later known boot with a rolled-back wall clock cannot invalidate an old link.
    check(resolve(listOf(first, later.copy(bootCount = 8))).catalogueSeq == 1L)
    check(CatalogueLogic.reconstructForEntry(history, 200, 200, 7)!!.candidates.map { it.packageName } == listOf("A"))
    val stale = sessionRow("run:1", 200, catalogueSeq = 2, gapFlag = "receiverDetached")
    check(CollectorCoordinatorLogic.computeSessionContextUpdate(stale, resolve(history))!!.catalogueSeq == 1L)
    for (uncertain in listOf(
        resolve(history, null), resolve(history, 8), resolve(listOf(first.copy(bootCount = null))),
        resolve(listOf(first, later.copy(bootCount = null))), resolve(listOf(later)),
        resolve(listOf(first, later.copy(bootCount = 6))),
        resolve(listOf(first.copy(effectiveElapsedRealtimeMs = -1))), resolve(emptyList()),
        resolve(listOf(first.copy(effectiveWallMs = 300), later.copy(effectiveElapsedRealtimeMs = 190)))
    )) {
        val cleared = checkNotNull(CollectorCoordinatorLogic.computeSessionContextUpdate(stale, uncertain))
        check(cleared.catalogueSeq == null)
        check(cleared.gapFlag == "receiverDetached,unverifiedExclusions,catalogueTimeUncertain")
        check(CollectorCoordinatorLogic.computeSessionContextUpdate(cleared, uncertain) == null)
    }
}

fun runCollectorCoordinatorChecks(): Int {
    checkV01StaleResolvedAndPendingReconciliation()
    checkSuccessCursor()
    checkV05UnfilteredClockJumpAroundHomeEntry()
    checkV07AndV02EntryBoundedCatalogueSeq()
    checkOverlapAndLongAbsence()
    checkUnverifiedExclusionsGapFlag()
    checkRollbackAndUnknownCatalogueTime()
    return 7
}

fun main() {
    val count = runCollectorCoordinatorChecks()
    println("CollectorCoordinatorChecks: PASS ($count checks)")
}
