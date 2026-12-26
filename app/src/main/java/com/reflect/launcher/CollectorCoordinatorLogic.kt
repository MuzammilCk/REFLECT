package com.reflect.launcher

/**
 * Pure Kotlin (zero Android imports) import windowing, session reconciliation,
 * entry-bounded catalogue linking, and context-update planning for Build 003.
 */
internal object CollectorCoordinatorLogic {
    const val DEFAULT_MAX_WINDOW_MS: Long = 24L * 60L * 60L * 1000L
    const val DEFAULT_OVERLAP_MS: Long = 60L * 60L * 1000L
    const val GAP_UNVERIFIED_EXCLUSIONS: String = UsageImportLogic.CTX_UNVERIFIED_EXCLUSIONS

    const val GAP_CATALOGUE_TIME = "catalogueTimeUncertain"

    private val RECONCILABLE_STATUSES: Set<String> = setOf(
        UsageImportLogic.CTX_PENDING_IMPORT,
        UsageImportLogic.CTX_MISSING_USAGE_ACCESS,
        UsageImportLogic.CTX_NO_PRIOR_REAL_APP
    )

    enum class ImportMode {
        INCREMENTAL,
        OVERLAP_1H
    }

    data class ImportWindow(
        val startWallMs: Long,
        val endWallMs: Long,
        val previousQueryEndWallMs: Long?
    )

    data class ResolvedSessionContext(
        val context: UsageImportLogic.PreviousAppContext,
        val catalogueSeq: Long?,
        val gapFlagToMerge: String?
    )

    /**
     * Computes the next usage-event query window.
     *
     * - [ImportMode.INCREMENTAL]: starts at `max(lastCompletedEndWallMs, nowWallMs - maxWindowMs)`
     *   (or `nowWallMs - maxWindowMs` on first import). Only `status = 'success'` imports feed
     *   [lastCompletedEndWallMs] (V04); gaps > `maxWindowMs` stay honest as `unqueriedGap` (V10).
     *   If `lastCompletedEndWallMs > nowWallMs` (backward wall-clock jump), `startWallMs` stays
     *   above `endWallMs` so `UsageImporter` fails loudly as `invalidRange` instead of clamping.
     * - [ImportMode.OVERLAP_1H]: starts at `nowWallMs - overlapMs` while preserving
     *   `previousQueryEndWallMs = lastCompletedEndWallMs` for explicit deduplication checks (V10).
     */
    fun computeNextImportWindow(
        lastCompletedEndWallMs: Long?,
        nowWallMs: Long,
        mode: ImportMode,
        maxWindowMs: Long = DEFAULT_MAX_WINDOW_MS,
        overlapMs: Long = DEFAULT_OVERLAP_MS
    ): ImportWindow {
        require(maxWindowMs > 0L) { "maxWindowMs must be positive: $maxWindowMs" }
        require(overlapMs > 0L) { "overlapMs must be positive: $overlapMs" }
        val startWallMs = when (mode) {
            ImportMode.INCREMENTAL -> {
                val cappedStart = nowWallMs - maxWindowMs
                if (lastCompletedEndWallMs != null) {
                    maxOf(lastCompletedEndWallMs, cappedStart)
                } else {
                    cappedStart
                }
            }
            ImportMode.OVERLAP_1H -> nowWallMs - overlapMs
        }
        return ImportWindow(
            startWallMs = startWallMs,
            endWallMs = nowWallMs,
            previousQueryEndWallMs = lastCompletedEndWallMs
        )
    }

    /**
     * Returns `true` when [session] should be re-evaluated after an import covering
     * `[minEntryWallMs, ...]`. Includes stale `'resolved'` rows at or after [minEntryWallMs]
     * so `Import A -> open B -> return Home -> Import B` reconciles to `B` (V01).
     */
    fun shouldReconcileSession(session: HomeSessionRow, minEntryWallMs: Long?): Boolean {
        val status = session.contextStatus
        if (status == null || status in RECONCILABLE_STATUSES) return true
        return minEntryWallMs != null && session.entryWallMs >= minEntryWallMs
    }

    /**
     * Resolves previous-app context from unfiltered [allEvents] (preserving backward clock-jump
     * evidence — V05) and entry-bounded `catalogue_seq` from [catalogueHistory] (excluding
     * future and out-of-order future batches — V02/V07).
     */
    fun resolveSessionContextAndCatalogue(
        entryWallMs: Long,
        entryElapsedRealtimeMs: Long,
        entryBootCount: Int?,
        clockJumpWindows: List<LongRange>,
        allEvents: List<UsageImportLogic.UsageEventRecord>,
        usageAccessGranted: Boolean,
        importAvailable: Boolean,
        policy: UsageImportLogic.ExclusionPolicy = UsageImportLogic.ExclusionPolicy(),
        catalogueHistory: List<CatalogueEntryRecord>
    ): ResolvedSessionContext {
        val context = UsageImportLogic.resolvePreviousAppContext(
            events = allEvents,
            homeEntryWallMs = entryWallMs,
            usageAccessGranted = usageAccessGranted,
            exclusionPolicy = policy,
            importAvailable = importAvailable,
            clockJumpDetected = clockJumpWindows.any { entryWallMs in it }
        )
        val catalogue = CatalogueLogic.reconstructForEntry(
            catalogueHistory, entryWallMs, entryElapsedRealtimeMs, entryBootCount
        )
        val flags = buildList {
            if (context.hasUnverifiedExclusions) add(GAP_UNVERIFIED_EXCLUSIONS)
            if (context.contextStatus == UsageImportLogic.CTX_AMBIGUOUS_USAGE_ORDER) {
                add(UsageImportLogic.CTX_AMBIGUOUS_USAGE_ORDER)
                if (clockJumpWindows.any { entryWallMs in it }) add(UsageImportLogic.CTX_CLOCK_JUMP)
            }
            if (catalogue == null) add(GAP_CATALOGUE_TIME)
            if (catalogue?.gapNotes?.contains(CatalogueLogic.GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED) == true) {
                add(CatalogueLogic.GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED)
            }
        }
        return ResolvedSessionContext(context, catalogue?.targetSeq, flags.joinToString(",").ifEmpty { null })
    }

    /** Compute the complete persisted row, including explicit removal of an unsafe link. */
    fun computeSessionContextUpdate(
        existing: HomeSessionRow,
        resolved: ResolvedSessionContext
    ): HomeSessionRow? {
        val ctx = resolved.context
        val updated = existing.copy(
            prevAppId = ctx.prevAppId,
            prevAppPackage = ctx.prevAppPackage,
            prevAppClass = ctx.prevAppClass,
            prevAppEventWallMs = ctx.prevAppEventWallMs,
            prevAppAgeMs = ctx.prevAppAgeMs,
            contextStatus = ctx.contextStatus,
            exclusionPolicyVersion = ctx.exclusionPolicyVersion,
            gapFlag = mergeGapFlags(existing.gapFlag, resolved.gapFlagToMerge),
            catalogueSeq = resolved.catalogueSeq
        )
        return updated.takeUnless { it == existing }
    }

    fun mergeGapFlags(existing: String?, incoming: String?): String? =
        listOfNotNull(existing, incoming).flatMap { it.split(',') }
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(",").ifEmpty { null }

    private fun longToIntOrNull(value: Long?): Int? {
        if (value == null) return null
        if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) return null
        return value.toInt()
    }

    fun toImportLogRow(log: UsageImportLogic.ImportLogRecord) =
        ImportLogRow(
            importBatchId = log.importBatchId,
            queryStartWallMs = log.queryStartWallMs,
            queryEndWallMs = log.queryEndWallMs,
            attemptWallMs = log.attemptWallMs,
            attemptElapsedRealtimeMs = log.attemptElapsedRealtimeMs,
            timezoneId = log.timezoneId,
            utcOffsetMs = log.utcOffsetMs,
            bootCount = longToIntOrNull(log.bootCount),
            status = log.status,
            failureCategory = log.failureCategory,
            rawCount = log.rawCount,
            insertedCount = log.insertedCount,
            deduplicatedCount = log.deduplicatedCount,
            gapNotes = log.gapNotes
        )

    fun toUsageEventRow(ev: UsageImportLogic.UsageEventRecord) =
        UsageEventRow(
            importBatchId = ev.importBatchId,
            originalOrderIndex = ev.originalOrderIndex,
            eventWallMs = ev.eventWallMs,
            eventElapsedRealtimeMs = null,
            eventType = ev.eventType,
            packageName = ev.packageName,
            className = ev.className,
            timezoneId = ev.timezoneId,
            utcOffsetMs = ev.utcOffsetMs,
            dedupKey = ev.dedupKey
        )

    fun toUsageEventRecord(row: UsageEventRow): UsageImportLogic.UsageEventRecord =
        UsageImportLogic.UsageEventRecord(
            importBatchId = row.importBatchId,
            originalOrderIndex = row.originalOrderIndex,
            eventWallMs = row.eventWallMs,
            eventElapsedRealtimeMs = row.eventElapsedRealtimeMs,
            eventType = row.eventType,
            packageName = row.packageName,
            className = row.className,
            timezoneId = row.timezoneId,
            utcOffsetMs = row.utcOffsetMs,
            dedupKey = row.dedupKey,
            batchOrder = null
        )

    fun toCatalogueEntryRecord(row: CatalogueHistoryRow): CatalogueEntryRecord =
        CatalogueEntryRecord(
            catalogueSeq = row.catalogueSeq,
            effectiveWallMs = row.effectiveWallMs,
            effectiveElapsedRealtimeMs = row.effectiveElapsedRealtimeMs,
            changeType = row.changeType,
            appId = row.appId,
            packageName = row.packageName,
            className = row.className,
            userSerial = row.userSerial,
            historicalLabel = row.historicalLabel,
            isLaunchable = row.isLaunchable,
            timezoneId = row.timezoneId,
            utcOffsetMs = row.utcOffsetMs,
            bootCount = row.bootCount,
            gapNote = row.gapNote
        )
}
