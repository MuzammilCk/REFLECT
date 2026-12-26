package com.reflect.launcher

/**
 * Pure Kotlin (zero Android imports) usage-import normalization, deduplication,
 * gap detection, and previous-app context resolution for Build 003.
 *
 * Provisional limitations carried into Build 003/004 C12 validation:
 * - Android UsageEvents stores UTC epoch wall-clock milliseconds only; no monotonic
 *   elapsedRealtime timestamp is recorded, so [UsageEventRecord.eventElapsedRealtimeMs]
 *   must always remain null.
 * - timezoneId and utcOffsetMs reflect import-time observation, not historical event timezone.
 * - UsageEvents does not carry UserHandle/profile serial, so [PreviousAppContext.userSerial]
 *   is always null (package/component context only).
 * - Default verified exclusions cover only Build 001/002 evidence-backed IDs
 *   (`com.reflect.launcher`, `com.oppo.launcher/.Launcher`); unverified Recents,
 *   SystemUI, and permission-dialog IDs are never guessed.
 */
internal object UsageImportLogic {
    const val EXCLUSION_POLICY_VERSION = "1"

    // UsageEvents.Event integer constants (mirrored here to stay free of Android imports).
    const val EVENT_ACTIVITY_RESUMED = 1 // Legacy MOVE_TO_FOREGROUND
    const val EVENT_SCREEN_INTERACTIVE = 15
    const val EVENT_SCREEN_NON_INTERACTIVE = 16
    const val EVENT_KEYGUARD_SHOWN = 17
    const val EVENT_KEYGUARD_HIDDEN = 18
    const val EVENT_DEVICE_SHUTDOWN = 26
    const val EVENT_DEVICE_STARTUP = 27

    const val STATUS_SUCCESS = "success"
    const val STATUS_PARTIAL = "partial"
    const val STATUS_FAILED = "failed"
    const val STATUS_PERMISSION_DENIED = "permissionDenied"

    const val FAILURE_PERMISSION_DENIED = "permissionDenied"
    const val FAILURE_SECURITY_EXCEPTION = "securityException"
    const val FAILURE_SERVICE_UNAVAILABLE = "serviceUnavailable"
    const val FAILURE_INVALID_RANGE = "invalidRange"
    const val FAILURE_QUERY_FAILED = "queryFailed"

    const val CTX_RESOLVED = "resolved"
    const val CTX_MISSING_USAGE_ACCESS = "missingUsageAccess"
    const val CTX_NO_PRIOR_REAL_APP = "noPriorRealApp"
    const val CTX_CLOCK_JUMP = "clockJump"
    const val CTX_AMBIGUOUS_USAGE_ORDER = "ambiguousUsageOrder"
    const val CTX_PENDING_IMPORT = "pendingImport"
    const val CTX_UNVERIFIED_EXCLUSIONS = "unverifiedExclusions"

    val DEFAULT_VERIFIED_EXCLUDED_PACKAGES: Set<String> = setOf(
        "com.reflect.launcher"
    )

    val DEFAULT_VERIFIED_EXCLUDED_COMPONENTS: Set<String> = setOf(
        "com.oppo.launcher/.Launcher"
    )

    val DEFAULT_UNVERIFIED_EXCLUSION_TARGETS: List<String> = listOf(
        "stockRecents",
        "systemUI",
        "permissionDialogs"
    )

    private const val GAP_TIMEZONE_BASIS = "timezoneBasis:importTimeObservationOnly"
    private const val GAP_USAGE_ACCESS_DENIED = "usageAccessDenied"
    private const val GAP_BOUNDARY_SPLIT_CAVEAT =
        "boundaryOverlap:sameMsOrdinalSplitCaveat"

    data class RawUsageEvent(
        val eventWallMs: Long,
        val eventType: Int,
        val packageName: String,
        val className: String?
    )

    data class UsageEventRecord(
        val importBatchId: String,
        val originalOrderIndex: Int,
        val eventWallMs: Long,
        val eventElapsedRealtimeMs: Long? = null,
        val eventType: Int,
        val packageName: String,
        val className: String?,
        val timezoneId: String,
        val utcOffsetMs: Int,
        val dedupKey: String,
        val batchOrder: Long? = null
    ) {
        init {
            require(eventElapsedRealtimeMs == null) {
                "Historical UsageEvents must keep eventElapsedRealtimeMs strictly null"
            }
        }
    }

    data class ImportLogRecord(
        val importBatchId: String,
        val queryStartWallMs: Long,
        val queryEndWallMs: Long,
        val attemptWallMs: Long,
        val attemptElapsedRealtimeMs: Long,
        val timezoneId: String,
        val utcOffsetMs: Int,
        val bootCount: Long?,
        val status: String,
        val failureCategory: String?,
        val rawCount: Int,
        val insertedCount: Int,
        val deduplicatedCount: Int,
        val gapNotes: String?
    ) {
        /**
         * Returns a copy populated with actual persistence counts after SQLite INSERT OR IGNORE.
         * Enforces `rawCount == insertedCount + deduplicatedCount`.
         */
        fun withPersistenceCounts(insertedCount: Int, deduplicatedCount: Int): ImportLogRecord {
            require(insertedCount >= 0 && deduplicatedCount >= 0) {
                "Persistence counts must be non-negative"
            }
            require(insertedCount + deduplicatedCount == rawCount) {
                "Persistence counts must sum to rawCount ($rawCount != $insertedCount + $deduplicatedCount)"
            }
            return copy(
                insertedCount = insertedCount,
                deduplicatedCount = deduplicatedCount
            )
        }
    }

    data class UsageImportResult(
        val importLog: ImportLogRecord,
        val events: List<UsageEventRecord>
    )

    data class ExclusionPolicy(
        val version: String = EXCLUSION_POLICY_VERSION,
        val excludedPackages: Set<String> = DEFAULT_VERIFIED_EXCLUDED_PACKAGES,
        val excludedComponents: Set<String> = DEFAULT_VERIFIED_EXCLUDED_COMPONENTS,
        val unverifiedExclusionTargets: List<String> = DEFAULT_UNVERIFIED_EXCLUSION_TARGETS
    ) {
        val hasUnverifiedExclusions: Boolean
            get() = unverifiedExclusionTargets.isNotEmpty()

        fun isExcluded(packageName: String, className: String?): Boolean {
            if (packageName in excludedPackages) return true
            return matchesComponentExclusion(packageName, className, excludedComponents)
        }
    }

    data class PreviousAppContext(
        val prevAppId: String?,
        val prevAppPackage: String?,
        val prevAppClass: String?,
        val prevAppEventWallMs: Long?,
        val prevAppAgeMs: Long?,
        val contextStatus: String,
        val exclusionPolicyVersion: String,
        val hasUnverifiedExclusions: Boolean,
        val userSerial: Long? = null
    )

    fun formatImportBatchId(processRunId: String, batchSeq: Long): String {
        require(processRunId.isNotBlank()) { "processRunId must not be blank" }
        require(batchSeq >= 0L) { "batchSeq must be non-negative" }
        return "imp:$processRunId:$batchSeq"
    }

    /**
     * Exact overlapping-window-safe deduplication key.
     * Deliberately excludes importBatchId and originalOrderIndex because re-querying
     * an overlapping interval resets the batch order index to 0.
     *
     * Caveat: if a partial overlap splits two identical same-ms events across the
     * window edge, sameTupleOrdinal can shift; callers disclose this in gapNotes.
     */
    fun computeDedupKey(
        eventWallMs: Long,
        eventType: Int,
        packageName: String,
        className: String?,
        sameTupleOrdinal: Int
    ): String {
        require(sameTupleOrdinal >= 0) { "sameTupleOrdinal must be non-negative" }
        return "$eventWallMs|$eventType|$packageName|${className.orEmpty()}|$sameTupleOrdinal"
    }

    fun formatAppId(packageName: String, className: String?): String =
        "$packageName/${className.orEmpty()}"

    /**
     * Matches exact component IDs while normalizing Android's short (`.Launcher`)
     * and full (`com.oppo.launcher.Launcher`) class-name forms for the same package.
     */
    internal fun matchesComponentExclusion(
        packageName: String,
        className: String?,
        excludedComponents: Set<String>
    ): Boolean {
        if (excludedComponents.isEmpty()) return false
        val rawClass = className.orEmpty()
        val exact = "$packageName/$rawClass"
        if (exact in excludedComponents) return true
        if (rawClass.isEmpty()) return false

        val pkgPrefix = "$packageName."
        val alternate = when {
            rawClass.startsWith(".") -> "$packageName/$packageName$rawClass"
            rawClass.startsWith(pkgPrefix) -> "$packageName/${rawClass.removePrefix(packageName)}"
            else -> null
        }
        return alternate != null && alternate in excludedComponents
    }

    /**
     * Converts raw ordered UsageEvents into normalized [UsageEventRecord]s and an
     * unpersisted [ImportLogRecord] with explicit gap, clock-jump, reboot, and
     * boundary-overlap notes. Wave 2 populates actual SQLite persistence counts
     * via [ImportLogRecord.withPersistenceCounts] after insertion.
     */
    fun buildImportBatch(
        processRunId: String,
        batchSeq: Long,
        queryStartWallMs: Long,
        queryEndWallMs: Long,
        attemptWallMs: Long,
        attemptElapsedRealtimeMs: Long,
        timezoneId: String,
        utcOffsetMs: Int,
        bootCount: Long?,
        rawEvents: List<RawUsageEvent>,
        previousQueryEndWallMs: Long? = null,
        batchOrder: Long? = null,
        statusOverride: String? = null,
        failureCategory: String? = null,
        extraGapNotes: List<String> = emptyList()
    ): UsageImportResult {
        val batchId = formatImportBatchId(processRunId, batchSeq)
        val ordinalByTuple = mutableMapOf<String, Int>()
        val records = ArrayList<UsageEventRecord>(rawEvents.size)

        var previousEventWallMs: Long? = null
        val backwardSteps = mutableListOf<String>()
        var shutdownCount = 0
        var startupCount = 0
        var hasBoundaryEdgeEvent = false

        for (index in rawEvents.indices) {
            val raw = rawEvents[index]
            val tupleKey = "${raw.eventWallMs}|${raw.eventType}|${raw.packageName}|${raw.className.orEmpty()}"
            val ordinal = ordinalByTuple[tupleKey] ?: 0
            ordinalByTuple[tupleKey] = ordinal + 1

            val dedupKey = computeDedupKey(
                eventWallMs = raw.eventWallMs,
                eventType = raw.eventType,
                packageName = raw.packageName,
                className = raw.className,
                sameTupleOrdinal = ordinal
            )

            records.add(
                UsageEventRecord(
                    importBatchId = batchId,
                    originalOrderIndex = index,
                    eventWallMs = raw.eventWallMs,
                    eventElapsedRealtimeMs = null,
                    eventType = raw.eventType,
                    packageName = raw.packageName,
                    className = raw.className,
                    timezoneId = timezoneId,
                    utcOffsetMs = utcOffsetMs,
                    dedupKey = dedupKey,
                    batchOrder = batchOrder
                )
            )

            val prevWall = previousEventWallMs
            if (prevWall != null && raw.eventWallMs < prevWall) {
                // Record each crossing before SQLite deduplicates either endpoint on retry.
                backwardSteps.add("clockJump:backwardMs=$prevWall>${raw.eventWallMs}")
            }
            previousEventWallMs = raw.eventWallMs

            when (raw.eventType) {
                EVENT_DEVICE_SHUTDOWN -> shutdownCount++
                EVENT_DEVICE_STARTUP -> startupCount++
            }

            if (previousQueryEndWallMs != null &&
                queryStartWallMs == previousQueryEndWallMs &&
                raw.eventWallMs == queryStartWallMs
            ) {
                hasBoundaryEdgeEvent = true
            }
        }

        val notes = mutableListOf<String>()
        val queryRangeBackward = queryEndWallMs < queryStartWallMs
        if (queryRangeBackward) {
            notes.add("clockJump:queryRangeBackward(startMs=$queryStartWallMs,endMs=$queryEndWallMs)")
        }
        appendUnqueriedGapNote(notes, previousQueryEndWallMs, queryStartWallMs)
        if (backwardSteps.isNotEmpty()) {
            notes.add("clockJump:nonMonotonicEventOrder(count=${backwardSteps.size})")
            notes.addAll(backwardSteps)
        }
        if (shutdownCount > 0) {
            notes.add("rebootBoundary:deviceShutdown(count=$shutdownCount)")
        }
        if (startupCount > 0) {
            notes.add("rebootBoundary:deviceStartup(count=$startupCount)")
        }
        if (hasBoundaryEdgeEvent) {
            notes.add(GAP_BOUNDARY_SPLIT_CAVEAT)
        }
        notes.addAll(extraGapNotes)
        notes.add(GAP_TIMEZONE_BASIS)

        val resolvedStatus = statusOverride ?: when {
            queryRangeBackward && records.isNotEmpty() -> STATUS_PARTIAL
            queryRangeBackward -> STATUS_FAILED
            else -> STATUS_SUCCESS
        }
        val resolvedFailure = failureCategory ?: if (queryRangeBackward) FAILURE_INVALID_RANGE else null

        val importLog = ImportLogRecord(
            importBatchId = batchId,
            queryStartWallMs = queryStartWallMs,
            queryEndWallMs = queryEndWallMs,
            attemptWallMs = attemptWallMs,
            attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
            timezoneId = timezoneId,
            utcOffsetMs = utcOffsetMs,
            bootCount = bootCount,
            status = resolvedStatus,
            failureCategory = resolvedFailure,
            rawCount = records.size,
            insertedCount = 0,
            deduplicatedCount = 0,
            gapNotes = notes.joinToString("; ")
        )
        return UsageImportResult(importLog = importLog, events = records)
    }

    // A descent high -> low crosses precisely those Home entries in [low, high).
    // The union of adjacent descents covers every earlier-high / later-low pair.
    fun clockJumpWindows(gapNotes: String?): List<LongRange> =
        recordedWindows(gapNotes, "clockJump:backwardMs=")

    fun rollbackBackfills(gapNotes: String?): List<LongRange> =
        recordedWindows(gapNotes, "clockJump:backfillMs=")

    private fun recordedWindows(gapNotes: String?, prefix: String): List<LongRange> =
        gapNotes.orEmpty().split(';').mapNotNull { note ->
            val step = note.trim()
            if (!step.startsWith(prefix)) return@mapNotNull null
            val endpoints = step.substringAfter('=').split('>')
            if (endpoints.size != 2) return@mapNotNull null
            val high = endpoints[0].toLongOrNull() ?: return@mapNotNull null
            val low = endpoints[1].toLongOrNull() ?: return@mapNotNull null
            if (low < high) low until high else null
        }

    fun permissionDeniedResult(
        processRunId: String,
        batchSeq: Long,
        queryStartWallMs: Long,
        queryEndWallMs: Long,
        attemptWallMs: Long,
        attemptElapsedRealtimeMs: Long,
        timezoneId: String,
        utcOffsetMs: Int,
        bootCount: Long?,
        previousQueryEndWallMs: Long? = null
    ): UsageImportResult {
        val batchId = formatImportBatchId(processRunId, batchSeq)
        val notes = mutableListOf(GAP_USAGE_ACCESS_DENIED)
        if (queryEndWallMs < queryStartWallMs) {
            notes.add("clockJump:queryRangeBackward(startMs=$queryStartWallMs,endMs=$queryEndWallMs)")
        }
        appendUnqueriedGapNote(notes, previousQueryEndWallMs, queryStartWallMs)
        notes.add(GAP_TIMEZONE_BASIS)

        val importLog = ImportLogRecord(
            importBatchId = batchId,
            queryStartWallMs = queryStartWallMs,
            queryEndWallMs = queryEndWallMs,
            attemptWallMs = attemptWallMs,
            attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
            timezoneId = timezoneId,
            utcOffsetMs = utcOffsetMs,
            bootCount = bootCount,
            status = STATUS_PERMISSION_DENIED,
            failureCategory = FAILURE_PERMISSION_DENIED,
            rawCount = 0,
            insertedCount = 0,
            deduplicatedCount = 0,
            gapNotes = notes.joinToString("; ")
        )
        return UsageImportResult(importLog = importLog, events = emptyList())
    }

    fun failedResult(
        processRunId: String,
        batchSeq: Long,
        queryStartWallMs: Long,
        queryEndWallMs: Long,
        attemptWallMs: Long,
        attemptElapsedRealtimeMs: Long,
        timezoneId: String,
        utcOffsetMs: Int,
        bootCount: Long?,
        failureCategory: String,
        previousQueryEndWallMs: Long? = null,
        extraGapNotes: List<String> = emptyList()
    ): UsageImportResult {
        val batchId = formatImportBatchId(processRunId, batchSeq)
        val notes = mutableListOf<String>()
        if (queryEndWallMs < queryStartWallMs) {
            notes.add("clockJump:queryRangeBackward(startMs=$queryStartWallMs,endMs=$queryEndWallMs)")
        }
        appendUnqueriedGapNote(notes, previousQueryEndWallMs, queryStartWallMs)
        notes.addAll(extraGapNotes)
        notes.add(GAP_TIMEZONE_BASIS)

        val importLog = ImportLogRecord(
            importBatchId = batchId,
            queryStartWallMs = queryStartWallMs,
            queryEndWallMs = queryEndWallMs,
            attemptWallMs = attemptWallMs,
            attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
            timezoneId = timezoneId,
            utcOffsetMs = utcOffsetMs,
            bootCount = bootCount,
            status = STATUS_FAILED,
            failureCategory = failureCategory,
            rawCount = 0,
            insertedCount = 0,
            deduplicatedCount = 0,
            gapNotes = notes.joinToString("; ")
        )
        return UsageImportResult(importLog = importLog, events = emptyList())
    }

    /**
     * Overflow-safe non-negative context age computation.
     * Returns null (never clamps to 0) when [prevAppEventWallMs] is after [homeEntryWallMs]
     * or subtraction would overflow negatively.
     */
    fun computePrevAppAgeMs(homeEntryWallMs: Long, prevAppEventWallMs: Long): Long? {
        if (homeEntryWallMs < prevAppEventWallMs) return null
        val diff = homeEntryWallMs - prevAppEventWallMs
        return if (diff < 0L) null else diff
    }

    /**
     * Resolves the last genuine real app preceding [homeEntryWallMs].
     *
     * Rules (spec.md §4):
     * - Considers [EVENT_ACTIVITY_RESUMED] (1) only; ignores pause/stop/service/shortcut
     *   and lock/unlock/screen events (so the last real app persists across lock/unlock).
     * - Strictly excludes events with `eventWallMs > homeEntryWallMs` to prevent future
     *   leakage. An event with `eventWallMs > homeEntryWallMs` that precedes an event
     *   with `eventWallMs <= homeEntryWallMs` in stream order flags a backward clock jump
     *   (`clockJump`) with `prevAppAgeMs = null` (never clamped to 0).
     * - Never guesses unverified OEM Recents, SystemUI, or permission-dialog IDs; when
     *   [ExclusionPolicy.unverifiedExclusionTargets] is non-empty, preserves the selected
     *   candidate fields and sets [PreviousAppContext.hasUnverifiedExclusions] = true.
     * - Never substitutes Home or invents a blank app when no eligible real app exists.
     */
    fun resolvePreviousAppContext(
        events: List<UsageEventRecord>,
        homeEntryWallMs: Long,
        usageAccessGranted: Boolean,
        exclusionPolicy: ExclusionPolicy = ExclusionPolicy(),
        importAvailable: Boolean = true,
        clockJumpDetected: Boolean = false
    ): PreviousAppContext {
        val unverifiedFlag = exclusionPolicy.hasUnverifiedExclusions
        if (!usageAccessGranted) {
            return emptyContext(CTX_MISSING_USAGE_ACCESS, exclusionPolicy.version, unverifiedFlag)
        }
        if (!importAvailable) {
            return emptyContext(CTX_PENDING_IMPORT, exclusionPolicy.version, unverifiedFlag)
        }

        // Detect an in-stream backward wall-clock jump: an earlier-ordered event has a
        // timestamp strictly greater than homeEntryWallMs while a later-ordered event
        // falls at or before homeEntryWallMs. Genuine future events ordered after
        // homeEntryWallMs do NOT trigger this and are strictly ignored.
        var inStreamClockJump = clockJumpDetected
        if (!inStreamClockJump && events.size > 1) {
            // Scope the in-stream backward-jump check to each importBatchId. Overlapping
            // batches (or rows read back from SQLite with batchOrder == null) must never be
            // merged into one stream, or an event after homeEntry in one batch followed by
            // an earlier event in another batch would flag a false clockJump.
            for (batchEvents in events.groupBy { it.importBatchId }.values) {
                if (batchEvents.size <= 1) continue
                val orderedByStream = batchEvents.sortedBy { it.originalOrderIndex }
                var sawAfterHome = false
                for (event in orderedByStream) {
                    if (event.eventWallMs > homeEntryWallMs) {
                        sawAfterHome = true
                    } else if (sawAfterHome) {
                        inStreamClockJump = true
                        break
                    }
                }
                if (inStreamClockJump) break
            }
        }

        // An index orders one original stream only. Imports can overlap, restart or
        // deduplicate part of a retry. Neither their IDs nor SQLite insertion order
        // establish which event happened last at the same wall millisecond.
        var latestMs = Long.MIN_VALUE
        val latest = mutableListOf<UsageEventRecord>()
        for (event in events) {
            if (event.eventType != EVENT_ACTIVITY_RESUMED || event.packageName.isBlank()) continue
            if (event.eventWallMs > homeEntryWallMs || event.eventWallMs < latestMs) continue
            if (exclusionPolicy.isExcluded(event.packageName, event.className)) continue
            if (event.eventWallMs > latestMs) {
                latest.clear()
                latestMs = event.eventWallMs
            }
            latest.add(event)
        }
        if (latest.isEmpty()) {
            val status = if (inStreamClockJump) CTX_CLOCK_JUMP else CTX_NO_PRIOR_REAL_APP
            return emptyContext(status, exclusionPolicy.version, unverifiedFlag)
        }

        // Only callers supplying explicit order have comparable batches. In the
        // persisted/exported path batchOrder is always null. Keep all possible
        // winners, including conflicting equal indices, until identity agrees.
        val best = if (latest.size == 1) latest.first() else {
            val maxOrder = latest.mapNotNull { it.batchOrder }.maxOrNull()
            val winners = latest.filter { it.batchOrder == null || it.batchOrder == maxOrder }
                .groupBy { it.importBatchId }.values.flatMap { stream ->
                    val last = stream.maxOf { it.originalOrderIndex }
                    stream.filter { it.originalOrderIndex == last }
                }
            val first = winners.first()
            if (winners.any { it.packageName != first.packageName || it.className != first.className }) {
                return emptyContext(CTX_AMBIGUOUS_USAGE_ORDER, exclusionPolicy.version, unverifiedFlag)
            }
            first
        }

        val ageMs = if (inStreamClockJump) {
            null
        } else {
            computePrevAppAgeMs(homeEntryWallMs, best.eventWallMs)
        }
        val status = if (inStreamClockJump || ageMs == null) CTX_CLOCK_JUMP else CTX_RESOLVED

        return PreviousAppContext(
            prevAppId = formatAppId(best.packageName, best.className),
            prevAppPackage = best.packageName,
            prevAppClass = best.className,
            prevAppEventWallMs = best.eventWallMs,
            prevAppAgeMs = ageMs,
            contextStatus = status,
            exclusionPolicyVersion = exclusionPolicy.version,
            hasUnverifiedExclusions = unverifiedFlag,
            userSerial = null
        )
    }

    private fun appendUnqueriedGapNote(
        notes: MutableList<String>,
        previousQueryEndWallMs: Long?,
        queryStartWallMs: Long
    ) {
        if (previousQueryEndWallMs != null && queryStartWallMs > previousQueryEndWallMs) {
            val gapMs = queryStartWallMs - previousQueryEndWallMs
            notes.add(
                "unqueriedGap:missingInterval(prevEndMs=$previousQueryEndWallMs,startMs=$queryStartWallMs,gapMs=$gapMs)"
            )
        }
    }

    private fun emptyContext(
        status: String,
        exclusionPolicyVersion: String,
        hasUnverifiedExclusions: Boolean
    ): PreviousAppContext = PreviousAppContext(
        prevAppId = null,
        prevAppPackage = null,
        prevAppClass = null,
        prevAppEventWallMs = null,
        prevAppAgeMs = null,
        contextStatus = status,
        exclusionPolicyVersion = exclusionPolicyVersion,
        hasUnverifiedExclusions = hasUnverifiedExclusions,
        userSerial = null
    )
}
