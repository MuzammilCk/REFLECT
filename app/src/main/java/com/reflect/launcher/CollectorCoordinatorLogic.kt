package com.reflect.launcher

/**
 * Pure Kotlin (zero Android imports) import windowing, session reconciliation,
 * entry-bounded catalogue linking, and context-update planning for Build 003.
 */
internal object CollectorCoordinatorLogic {
    const val DEFAULT_MAX_WINDOW_MS: Long = 24L * 60L * 60L * 1000L
    const val DEFAULT_OVERLAP_MS: Long = 60L * 60L * 1000L
    const val GAP_UNVERIFIED_EXCLUSIONS: String = UsageImportLogic.CTX_UNVERIFIED_EXCLUSIONS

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

    data class SessionContextUpdate(
        val sessionId: String,
        val prevAppId: String?,
        val prevAppPackage: String?,
        val prevAppClass: String?,
        val prevAppEventWallMs: Long?,
        val prevAppAgeMs: Long?,
        val contextStatus: String?,
        val exclusionPolicyVersion: String?,
        val gapFlagToMerge: String?,
        val catalogueSeq: Long?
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
            importAvailable = importAvailable
        )
        val catalogueSeq = CatalogueLogic.reconstructAtWallMsWithStatus(
            history = catalogueHistory,
            atWallMs = entryWallMs
        ).targetSeq
        val gapFlagToMerge = if (context.hasUnverifiedExclusions) GAP_UNVERIFIED_EXCLUSIONS else null
        return ResolvedSessionContext(
            context = context,
            catalogueSeq = catalogueSeq,
            gapFlagToMerge = gapFlagToMerge
        )
    }

    /**
     * Returns the exact transactional context update needed for [existing], or `null` when
     * context fields, entry-bounded `catalogue_seq`, and gap flags already match.
     */
    fun computeSessionContextUpdate(
        existing: HomeSessionRow,
        resolved: ResolvedSessionContext
    ): SessionContextUpdate? {
        val ctx = resolved.context
        val existingGapTokens = existing.gapFlag
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()
        val missingGap = resolved.gapFlagToMerge?.takeIf { it.isNotBlank() && it !in existingGapTokens }
        val nextCatalogueSeq = resolved.catalogueSeq
        val catalogueChanged = nextCatalogueSeq != null && nextCatalogueSeq != existing.catalogueSeq
        val contextChanged = existing.prevAppId != ctx.prevAppId ||
            existing.prevAppPackage != ctx.prevAppPackage ||
            existing.prevAppClass != ctx.prevAppClass ||
            existing.prevAppEventWallMs != ctx.prevAppEventWallMs ||
            existing.prevAppAgeMs != ctx.prevAppAgeMs ||
            existing.contextStatus != ctx.contextStatus ||
            existing.exclusionPolicyVersion != ctx.exclusionPolicyVersion

        if (!contextChanged && missingGap == null && !catalogueChanged) {
            return null
        }

        return SessionContextUpdate(
            sessionId = existing.sessionId,
            prevAppId = ctx.prevAppId,
            prevAppPackage = ctx.prevAppPackage,
            prevAppClass = ctx.prevAppClass,
            prevAppEventWallMs = ctx.prevAppEventWallMs,
            prevAppAgeMs = ctx.prevAppAgeMs,
            contextStatus = ctx.contextStatus,
            exclusionPolicyVersion = ctx.exclusionPolicyVersion,
            gapFlagToMerge = missingGap,
            catalogueSeq = if (catalogueChanged) nextCatalogueSeq else null
        )
    }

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
