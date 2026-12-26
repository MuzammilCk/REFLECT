package com.reflect.launcher

import java.util.Locale

internal data class RawCatalogueEntry(
    val packageName: String,
    val className: String,
    val userSerial: Long?,
    val rawLabel: String?,
)

internal data class ProfileScanOutcome(
    val userSerial: Long?,
    val entries: List<RawCatalogueEntry> = emptyList(),
    val readSucceeded: Boolean = true,
    val gapNote: String? = null,
    val skippedEntryCount: Int = 0,
)

internal data class CatalogueScanInput(
    val effectiveWallMs: Long,
    val effectiveElapsedRealtimeMs: Long,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int?,
    val profilesAvailable: Boolean = true,
    val profiles: List<ProfileScanOutcome>,
    val forceSnapshot: Boolean = false,
)

internal data class CatalogueEntryRecord(
    val catalogueSeq: Long,
    val effectiveWallMs: Long,
    val effectiveElapsedRealtimeMs: Long,
    val changeType: String,
    val appId: String,
    val packageName: String,
    val className: String,
    val userSerial: Long?,
    val historicalLabel: String,
    val isLaunchable: Int?,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int?,
    val gapNote: String?,
)

internal data class CandidateApp(
    val appId: String,
    val packageName: String,
    val className: String,
    val userSerial: Long?,
    val historicalLabel: String,
)

internal data class CatalogueDiffResult(
    val catalogueSeq: Long?,
    val rows: List<CatalogueEntryRecord>,
    val hasGap: Boolean,
    val changed: Boolean,
)

internal data class ReconstructionResult(
    val targetSeq: Long?,
    val candidates: List<CandidateApp>,
    val status: String,
    val gapNotes: List<String>,
)

internal object CatalogueLogic {
    const val CHANGE_INITIAL = "INITIAL"
    const val CHANGE_SNAPSHOT = "SNAPSHOT"
    const val CHANGE_ADDED = "ADDED"
    const val CHANGE_UPDATED = "UPDATED"
    const val CHANGE_REMOVED = "REMOVED"
    const val CHANGE_GAP = "GAP"

    const val GAP_APP_ID = "__gap__"
    const val GAP_PROFILES_UNAVAILABLE = "profilesUnavailable"
    const val GAP_PROFILE_READ_FAILED_PREFIX = "profileReadFailed:"
    const val GAP_ENTRIES_UNREADABLE_PREFIX = "entriesUnreadable:"
    const val GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED = "outOfOrderFutureBatchExcluded"
    const val GAP_PROFILE_SERIAL_UNKNOWN = "profileSerialUnknown"
    const val GAP_MISSING_LABEL = "missingLabel"
    private const val COMPLETE_SNAPSHOT_PREFIX = "completeSnapshot:"

    const val STATUS_OK = "ok"
    const val STATUS_OK_WITH_GAPS = "okWithGaps"
    const val STATUS_NO_CATALOGUE_AT_TIME = "noCatalogueAtTime"

    private const val SERIAL_UNKNOWN_TOKEN = "unknown"

    val candidateAppComparator: Comparator<CandidateApp> = compareBy(
        { it.historicalLabel.lowercase(Locale.ROOT) },
        { it.packageName },
        { it.className },
        { it.userSerial == null },
        { it.userSerial ?: Long.MAX_VALUE },
        { it.appId },
    )

    private val recordOrderComparator: Comparator<CatalogueEntryRecord> = compareBy(
        { it.changeType == CHANGE_GAP },
        { it.historicalLabel.lowercase(Locale.ROOT) },
        { it.packageName },
        { it.className },
        { it.userSerial == null },
        { it.userSerial ?: Long.MAX_VALUE },
        { changeTypeSortRank(it.changeType) },
        { it.gapNote.orEmpty() },
        { it.appId },
    )

    private data class NormalizedEntry(
        val appId: String,
        val packageName: String,
        val className: String,
        val userSerial: Long?,
        val historicalLabel: String,
        val gapNote: String?,
    )

    fun normalizeUserSerial(rawSerial: Long?): Long? =
        if (rawSerial != null && rawSerial >= 0L) rawSerial else null

    fun buildAppId(packageName: String, className: String, userSerial: Long?): String {
        val normalized = normalizeUserSerial(userSerial)
        val suffix = normalized?.toString() ?: "_unknown"
        return "$packageName/$className@u$suffix"
    }

    fun profileReadFailedGapNote(userSerial: Long?): String {
        val normalized = normalizeUserSerial(userSerial)
        val token = normalized?.toString() ?: SERIAL_UNKNOWN_TOKEN
        return "$GAP_PROFILE_READ_FAILED_PREFIX$token"
    }

    fun entriesUnreadableGapNote(skippedCount: Int, userSerial: Long?): String {
        val normalized = normalizeUserSerial(userSerial)
        val token = normalized?.toString() ?: SERIAL_UNKNOWN_TOKEN
        return "$GAP_ENTRIES_UNREADABLE_PREFIX$skippedCount:$token"
    }

    fun diffCatalogue(
        previousHistory: List<CatalogueEntryRecord>,
        scan: CatalogueScanInput,
        nextSeqIfEmitted: Long? = null,
    ): CatalogueDiffResult {
        val prevMaxSeq = previousHistory.maxOfOrNull { it.catalogueSeq }
        val nextSeq = nextSeqIfEmitted ?: ((prevMaxSeq ?: 0L) + 1L)
        require(nextSeq > 0L) { "catalogueSeq must be positive: $nextSeq" }
        require(prevMaxSeq == null || nextSeq > prevMaxSeq) {
            "catalogueSeq ($nextSeq) must exceed previous max ($prevMaxSeq)"
        }

        if (!scan.profilesAvailable || scan.profiles.isEmpty()) {
            val gapRow = gapRecord(seq = nextSeq, scan = scan, userSerial = null, gapNote = GAP_PROFILES_UNAVAILABLE)
            return CatalogueDiffResult(
                catalogueSeq = nextSeq,
                rows = listOf(gapRow),
                hasGap = true,
                changed = false,
            )
        }

        val hasPriorNonGap = previousHistory.any { it.changeType != CHANGE_GAP }
        val previousActive = if (prevMaxSeq != null && hasPriorNonGap) {
            reconstructAtSeq(previousHistory, prevMaxSeq).associateBy { it.appId }
        } else {
            emptyMap()
        }

        val gapRows = ArrayList<CatalogueEntryRecord>()
        val failedSerials = HashSet<Long?>()
        val succeededSerials = HashSet<Long?>()
        val rawNormalized = ArrayList<NormalizedEntry>()

        // Normalize profiles in deterministic order so duplicate/conflicting inputs stay repeatable.
        val orderedProfiles = scan.profiles.sortedWith(
            compareBy<ProfileScanOutcome>(
                { normalizeUserSerial(it.userSerial) == null },
                { normalizeUserSerial(it.userSerial) ?: Long.MAX_VALUE },
                { it.readSucceeded },
                { it.skippedEntryCount },
                { it.gapNote.orEmpty() },
            ),
        )

        for (profile in orderedProfiles) {
            require(profile.skippedEntryCount >= 0) {
                "skippedEntryCount must be non-negative: ${profile.skippedEntryCount}"
            }
            val normalizedProfileSerial = normalizeUserSerial(profile.userSerial)
            val malformed = profile.entries.any {
                normalizeUserSerial(it.userSerial) != normalizedProfileSerial ||
                    it.packageName.isBlank() || it.className.isBlank()
            }
            if (!profile.readSucceeded || malformed || normalizedProfileSerial in succeededSerials) {
                failedSerials.add(normalizedProfileSerial)
                val note = profile.gapNote?.takeIf { it.isNotBlank() }
                    ?: profileReadFailedGapNote(normalizedProfileSerial)
                gapRows.add(
                    gapRecord(
                        seq = nextSeq,
                        scan = scan,
                        userSerial = normalizedProfileSerial,
                        gapNote = note,
                    ),
                )
            } else if (profile.skippedEntryCount > 0) {
                // Treat any profile with unreadable skipped entries as incomplete: never emit
                // REMOVED for that profile (including when forceSnapshot=true).
                failedSerials.add(normalizedProfileSerial)
                gapRows.add(
                    gapRecord(
                        seq = nextSeq,
                        scan = scan,
                        userSerial = normalizedProfileSerial,
                        gapNote = entriesUnreadableGapNote(profile.skippedEntryCount, normalizedProfileSerial),
                    ),
                )
            } else {
                succeededSerials.add(normalizedProfileSerial)
                if (normalizedProfileSerial == null && profile.entries.isEmpty()) {
                    gapRows.add(gapRecord(nextSeq, scan, null, GAP_PROFILE_SERIAL_UNKNOWN))
                }
                for (raw in profile.entries) {
                    rawNormalized.add(normalizeEntry(raw))
                }
            }
        }

        // If a serial both failed and succeeded in malformed input, fail safe and treat it as unreadable.
        succeededSerials.removeAll(failedSerials)

        val currentByAppId = LinkedHashMap<String, NormalizedEntry>()
        val sortedEntries = rawNormalized.sortedWith(
            compareBy<NormalizedEntry>(
                { it.appId },
                { it.historicalLabel.lowercase(Locale.ROOT) },
                { it.historicalLabel },
                { it.gapNote.orEmpty() },
            ),
        )
        for (entry in sortedEntries) {
            if (entry.userSerial in failedSerials) continue
            currentByAppId.putIfAbsent(entry.appId, entry)
        }

        val emitted = ArrayList<CatalogueEntryRecord>()
        var hasNonGapChange = false
        val knownTime = scan.bootCount != null && scan.bootCount >= 0 &&
            scan.effectiveWallMs >= 0 && scan.effectiveElapsedRealtimeMs >= 0
        val complete = knownTime && gapRows.isEmpty() && null !in succeededSerials &&
            currentByAppId.isNotEmpty()
        val prior = previousHistory.maxByOrNull { it.catalogueSeq }
        // A no-op with lost identity must still break the chain, so the next clean
        // observation re-establishes membership even when the list never changed.
        if (!knownTime && prior != null && prior.bootCount != scan.bootCount && gapRows.isEmpty()) {
            gapRows.add(gapRecord(nextSeq, scan, null, "catalogueTimeUncertain"))
        }

        when {
            !hasPriorNonGap -> {
                for (entry in currentByAppId.values) {
                    emitted.add(entryRecord(nextSeq, scan, CHANGE_INITIAL, entry, isLaunchable = 1))
                    hasNonGapChange = true
                }
            }

            complete && (scan.forceSnapshot || previousActive.isEmpty() ||
                previousActive.values.any { it.userSerial !in succeededSerials } ||
                needsBaseline(previousHistory, scan)) -> {
                // Export an explicit replacement, never infer REMOVED for absent profiles.
                // A legacy/partial SNAPSHOT only covers its readable profiles. Every row
                // of a complete one carries the same expected batch size in gap_note.
                val marker = COMPLETE_SNAPSHOT_PREFIX + currentByAppId.size
                for (entry in currentByAppId.values) {
                    val note = listOfNotNull(entry.gapNote, marker).joinToString(",")
                    emitted.add(entryRecord(nextSeq, scan, CHANGE_SNAPSHOT, entry.copy(gapNote = note), 1))
                }
                hasNonGapChange = true
            }

            scan.forceSnapshot -> {
                for (entry in currentByAppId.values) {
                    // An unknown serial cannot authorize replacement of another unknown profile.
                    val type = if (entry.userSerial == null) CHANGE_UPDATED else CHANGE_SNAPSHOT
                    emitted.add(entryRecord(nextSeq, scan, type, entry, isLaunchable = 1))
                    hasNonGapChange = true
                }
                // Explicitly remove prior entries only for cleanly read profiles that no longer contain them.
                for (prev in previousActive.values) {
                    if (prev.userSerial != null && prev.userSerial in succeededSerials && prev.appId !in currentByAppId) {
                        emitted.add(removedRecord(nextSeq, scan, prev))
                        hasNonGapChange = true
                    }
                }
            }

            else -> {
                for (entry in currentByAppId.values) {
                    val prev = previousActive[entry.appId]
                    when {
                        prev == null -> {
                            emitted.add(entryRecord(nextSeq, scan, CHANGE_ADDED, entry, isLaunchable = 1))
                            hasNonGapChange = true
                        }
                        prev.historicalLabel != entry.historicalLabel -> {
                            emitted.add(entryRecord(nextSeq, scan, CHANGE_UPDATED, entry, isLaunchable = 1))
                            hasNonGapChange = true
                        }
                    }
                }
                // CRITICAL: never mark entries REMOVED unless their profile was cleanly read in this scan.
                for (prev in previousActive.values) {
                    if (prev.userSerial != null && prev.userSerial in succeededSerials && prev.appId !in currentByAppId) {
                        emitted.add(removedRecord(nextSeq, scan, prev))
                        hasNonGapChange = true
                    }
                }
            }
        }

        emitted.addAll(gapRows)
        if (emitted.isEmpty() && currentByAppId.isEmpty()) {
            emitted.add(gapRecord(nextSeq, scan, null, "emptyCatalogue"))
        }
        if (emitted.isEmpty()) {
            return CatalogueDiffResult(
                catalogueSeq = null,
                rows = emptyList(),
                hasGap = false,
                changed = false,
            )
        }

        return CatalogueDiffResult(
            catalogueSeq = nextSeq,
            rows = emitted.sortedWith(recordOrderComparator),
            hasGap = emitted.any { it.changeType == CHANGE_GAP },
            changed = hasNonGapChange,
        )
    }

    fun reconstructAtSeq(
        history: List<CatalogueEntryRecord>,
        targetSeq: Long,
    ): List<CandidateApp> = reconstructAtSeqWithStatus(history, targetSeq).candidates

    fun reconstructAtSeqWithStatus(
        history: List<CatalogueEntryRecord>,
        targetSeq: Long,
    ): ReconstructionResult {
        val eligible = history.filter { it.catalogueSeq <= targetSeq }
        return reconstructFromEligible(eligible)
    }

    private fun reconstructFromEligible(
        eligible: List<CatalogueEntryRecord>,
        extraGapNotes: List<String> = emptyList(),
    ): ReconstructionResult {
        if (eligible.isEmpty()) {
            return ReconstructionResult(
                targetSeq = null,
                candidates = emptyList(),
                status = STATUS_NO_CATALOGUE_AT_TIME,
                gapNotes = extraGapNotes.distinct(),
            )
        }

        val bySeq = eligible.groupBy { it.catalogueSeq }
        val sortedSeqs = bySeq.keys.sorted()
        val active = LinkedHashMap<String, CandidateApp>()
        val gapNotes = ArrayList<String>()
        var sawNonGap = false

        for (seq in sortedSeqs) {
            val batch = bySeq.getValue(seq).sortedWith(recordOrderComparator)
            if (isCompleteSnapshot(batch)) active.clear()
            var wholeBatchGap = false
            val batchGapSerials = HashSet<Long?>()
            for (row in batch) {
                if (row.changeType == CHANGE_GAP) {
                    val note = row.gapNote?.takeIf { it.isNotBlank() }
                    if (note != null) gapNotes.add(note)
                    if (note == GAP_PROFILES_UNAVAILABLE) {
                        wholeBatchGap = true
                    } else {
                        val parsedSerial = parseGapSerial(note) ?: normalizeUserSerial(row.userSerial)
                        batchGapSerials.add(parsedSerial)
                    }
                }
            }

            if (!wholeBatchGap) {
                val snapshotCoveredSerials = batch
                    .asSequence()
                    .filter { it.changeType == CHANGE_SNAPSHOT }
                    .map { normalizeUserSerial(it.userSerial) }
                    .filter { it !in batchGapSerials }
                    .toSet()

                if (snapshotCoveredSerials.isNotEmpty()) {
                    val iter = active.entries.iterator()
                    while (iter.hasNext()) {
                        if (iter.next().value.userSerial in snapshotCoveredSerials) {
                            iter.remove()
                        }
                    }
                }
            }

            for (row in batch) {
                when (row.changeType) {
                    CHANGE_GAP -> Unit
                    CHANGE_INITIAL, CHANGE_SNAPSHOT, CHANGE_ADDED, CHANGE_UPDATED -> {
                        if (row.isLaunchable != 0) {
                            active[row.appId] = CandidateApp(
                                appId = row.appId,
                                packageName = row.packageName,
                                className = row.className,
                                userSerial = normalizeUserSerial(row.userSerial),
                                historicalLabel = row.historicalLabel,
                            )
                            sawNonGap = true
                        }
                    }
                    CHANGE_REMOVED -> {
                        active.remove(row.appId)
                        sawNonGap = true
                    }
                }
            }
        }

        val distinctGaps = (gapNotes + extraGapNotes).distinct()
        if (!sawNonGap) {
            return ReconstructionResult(
                targetSeq = sortedSeqs.last(),
                candidates = emptyList(),
                status = STATUS_NO_CATALOGUE_AT_TIME,
                gapNotes = distinctGaps,
            )
        }

        val sortedCandidates = active.values.sortedWith(candidateAppComparator)
        val status = if (distinctGaps.isNotEmpty()) STATUS_OK_WITH_GAPS else STATUS_OK
        return ReconstructionResult(
            targetSeq = sortedSeqs.last(),
            candidates = sortedCandidates,
            status = status,
            gapNotes = distinctGaps,
        )
    }

    fun reconstructAtWallMs(
        history: List<CatalogueEntryRecord>,
        atWallMs: Long,
    ): List<CandidateApp> = reconstructAtWallMsWithStatus(history, atWallMs).candidates

    // A batch is a single observation. A profile-scoped or partially exported
    // SNAPSHOT cannot stand in for all launchable apps.
    private fun validBatch(batch: List<CatalogueEntryRecord>): Boolean {
        val first = batch.first()
        val ids = HashSet<String>()
        return first.catalogueSeq > 0 && first.bootCount != null && first.bootCount >= 0 &&
            first.effectiveWallMs >= 0 && first.effectiveElapsedRealtimeMs >= 0 &&
            batch.all {
                it.bootCount == first.bootCount && it.effectiveWallMs == first.effectiveWallMs &&
                    it.effectiveElapsedRealtimeMs == first.effectiveElapsedRealtimeMs &&
                    normalizeUserSerial(it.userSerial) != null && it.packageName.isNotBlank() &&
                    it.className.isNotBlank() && it.historicalLabel.isNotBlank() &&
                    it.appId == buildAppId(it.packageName, it.className, it.userSerial) &&
                    ids.add(it.appId) && it.isLaunchable == (if (it.changeType == CHANGE_REMOVED) 0 else 1)
            }
    }

    private fun isCompleteSnapshot(batch: List<CatalogueEntryRecord>): Boolean {
        val marker = COMPLETE_SNAPSHOT_PREFIX + batch.size
        return batch.all {
            it.changeType == CHANGE_SNAPSHOT &&
                (it.gapNote == marker || it.gapNote == "$GAP_MISSING_LABEL,$marker")
        } && validBatch(batch)
    }

    private fun isBaseline(batch: List<CatalogueEntryRecord>): Boolean =
        if (batch.first().changeType == CHANGE_INITIAL) {
            batch.all {
                it.changeType == CHANGE_INITIAL && (it.gapNote == null || it.gapNote == GAP_MISSING_LABEL)
            } && validBatch(batch)
        } else isCompleteSnapshot(batch)

    private fun isDelta(batch: List<CatalogueEntryRecord>): Boolean =
        batch.all {
            (it.changeType == CHANGE_ADDED || it.changeType == CHANGE_UPDATED || it.changeType == CHANGE_REMOVED) &&
                (it.gapNote == null || it.gapNote == GAP_MISSING_LABEL)
        } && validBatch(batch)

    private fun needsBaseline(history: List<CatalogueEntryRecord>, scan: CatalogueScanInput): Boolean {
        for (batch in history.groupBy { it.catalogueSeq }.toSortedMap(reverseOrder()).values) {
            val row = batch.first()
            if (row.bootCount != scan.bootCount || row.effectiveWallMs > scan.effectiveWallMs) return true
            if (isBaseline(batch)) return false
            if (!isDelta(batch)) return true
        }
        return true
    }

    /**
     * Resolve a session from complete observations on its boot. Wall time may roll
     * back, so a later boot cannot veto an older session via its wall timestamp.
     * The elapsed clock must establish precedence: an equal millisecond cannot
     * distinguish a later scan from an earlier one during reconciliation.
     */
    fun reconstructForEntry(
        history: List<CatalogueEntryRecord>,
        entryWallMs: Long,
        entryElapsedRealtimeMs: Long,
        entryBootCount: Int?
    ): ReconstructionResult? {
        if (entryBootCount == null || entryBootCount < 0 || entryElapsedRealtimeMs < 0 || entryWallMs < 0) return null
        val bounded = ArrayList<CatalogueEntryRecord>()
        var omitted = false
        var omittedBaseline = false
        var outOfOrder = false
        for (batch in history.groupBy { it.catalogueSeq }.toSortedMap().values) {
            if (batch.all { it.bootCount != null && it.bootCount > entryBootCount }) continue
            if (batch.any { it.effectiveWallMs > entryWallMs } ||
                batch.all { it.bootCount == entryBootCount } &&
                batch.any { it.effectiveElapsedRealtimeMs >= entryElapsedRealtimeMs }
            ) {
                // An already observed change now lies in the wall-clock future.
                // Older membership cannot be trusted until a fresh complete scan.
                if (batch.any { it.bootCount == entryBootCount &&
                        it.effectiveElapsedRealtimeMs < entryElapsedRealtimeMs && it.effectiveWallMs > entryWallMs }
                ) bounded.clear()
                omitted = true
                if (isBaseline(batch)) omittedBaseline = true
                continue
            }
            if (batch.all { it.bootCount == entryBootCount } && isBaseline(batch)) {
                bounded.clear()
                bounded.addAll(batch)
                omitted = false
                omittedBaseline = false
                outOfOrder = false
            } else if (bounded.isNotEmpty() && !omittedBaseline &&
                batch.all { it.bootCount == entryBootCount } && isDelta(batch)
            ) {
                if (omitted) outOfOrder = true
                bounded.addAll(batch)
            } else {
                // Unknown timing, unreadable membership or a delta without a baseline.
                // A later, entry-eligible full observation can recover independently.
                bounded.clear()
            }
        }
        if (bounded.isEmpty()) return null
        val notes = if (outOfOrder) listOf(GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED) else emptyList()
        return reconstructFromEligible(bounded, notes).takeIf { it.candidates.isNotEmpty() }
    }

    fun reconstructAtWallMsWithStatus(
        history: List<CatalogueEntryRecord>,
        atWallMs: Long,
    ): ReconstructionResult {
        val bySeq = history.groupBy { it.catalogueSeq }
        val eligibleBySeq = bySeq.filterValues { batch -> batch.maxOf { it.effectiveWallMs } <= atWallMs }

        if (eligibleBySeq.isEmpty()) {
            return ReconstructionResult(
                targetSeq = null,
                candidates = emptyList(),
                status = STATUS_NO_CATALOGUE_AT_TIME,
                gapNotes = emptyList(),
            )
        }

        val targetSeq = eligibleBySeq.keys.max()
        val hasExcludedOutOfOrderFuture = bySeq.keys.any { seq -> seq < targetSeq && seq !in eligibleBySeq }
        val extraGapNotes = if (hasExcludedOutOfOrderFuture) {
            listOf(GAP_OUT_OF_ORDER_FUTURE_BATCH_EXCLUDED)
        } else {
            emptyList()
        }

        return reconstructFromEligible(
            eligible = eligibleBySeq.values.flatten(),
            extraGapNotes = extraGapNotes,
        )
    }

    private fun normalizeEntry(raw: RawCatalogueEntry): NormalizedEntry {
        val normalizedSerial = normalizeUserSerial(raw.userSerial)
        val labelMissing = raw.rawLabel.isNullOrBlank()
        val historicalLabel = if (labelMissing) raw.packageName else raw.rawLabel!!
        val notes = ArrayList<String>(2)
        if (labelMissing) notes.add(GAP_MISSING_LABEL)
        if (normalizedSerial == null) notes.add(GAP_PROFILE_SERIAL_UNKNOWN)
        val gapNote = if (notes.isEmpty()) null else notes.joinToString(",")
        return NormalizedEntry(
            appId = buildAppId(raw.packageName, raw.className, normalizedSerial),
            packageName = raw.packageName,
            className = raw.className,
            userSerial = normalizedSerial,
            historicalLabel = historicalLabel,
            gapNote = gapNote,
        )
    }

    private fun entryRecord(
        seq: Long,
        scan: CatalogueScanInput,
        changeType: String,
        entry: NormalizedEntry,
        isLaunchable: Int,
    ): CatalogueEntryRecord = CatalogueEntryRecord(
        catalogueSeq = seq,
        effectiveWallMs = scan.effectiveWallMs,
        effectiveElapsedRealtimeMs = scan.effectiveElapsedRealtimeMs,
        changeType = changeType,
        appId = entry.appId,
        packageName = entry.packageName,
        className = entry.className,
        userSerial = entry.userSerial,
        historicalLabel = entry.historicalLabel,
        isLaunchable = isLaunchable,
        timezoneId = scan.timezoneId,
        utcOffsetMs = scan.utcOffsetMs,
        bootCount = scan.bootCount,
        gapNote = entry.gapNote,
    )

    private fun removedRecord(
        seq: Long,
        scan: CatalogueScanInput,
        prev: CandidateApp,
    ): CatalogueEntryRecord = CatalogueEntryRecord(
        catalogueSeq = seq,
        effectiveWallMs = scan.effectiveWallMs,
        effectiveElapsedRealtimeMs = scan.effectiveElapsedRealtimeMs,
        changeType = CHANGE_REMOVED,
        appId = prev.appId,
        packageName = prev.packageName,
        className = prev.className,
        userSerial = prev.userSerial,
        historicalLabel = prev.historicalLabel,
        isLaunchable = 0,
        timezoneId = scan.timezoneId,
        utcOffsetMs = scan.utcOffsetMs,
        bootCount = scan.bootCount,
        gapNote = null,
    )

    private fun gapRecord(
        seq: Long,
        scan: CatalogueScanInput,
        userSerial: Long?,
        gapNote: String,
    ): CatalogueEntryRecord = CatalogueEntryRecord(
        catalogueSeq = seq,
        effectiveWallMs = scan.effectiveWallMs,
        effectiveElapsedRealtimeMs = scan.effectiveElapsedRealtimeMs,
        changeType = CHANGE_GAP,
        appId = GAP_APP_ID,
        packageName = "",
        className = "",
        userSerial = userSerial,
        historicalLabel = "",
        isLaunchable = null,
        timezoneId = scan.timezoneId,
        utcOffsetMs = scan.utcOffsetMs,
        bootCount = scan.bootCount,
        gapNote = gapNote,
    )

    private fun parseGapSerial(note: String?): Long? {
        if (note == null) return null
        if (note.startsWith(GAP_PROFILE_READ_FAILED_PREFIX)) {
            val token = note.removePrefix(GAP_PROFILE_READ_FAILED_PREFIX)
            return if (token == SERIAL_UNKNOWN_TOKEN) null else normalizeUserSerial(token.toLongOrNull())
        }
        if (note.startsWith(GAP_ENTRIES_UNREADABLE_PREFIX)) {
            val token = note.removePrefix(GAP_ENTRIES_UNREADABLE_PREFIX).split(':', limit = 2).getOrNull(1)
                ?: return null
            return if (token == SERIAL_UNKNOWN_TOKEN) null else normalizeUserSerial(token.toLongOrNull())
        }
        return null
    }

    private fun changeTypeSortRank(changeType: String): Int = when (changeType) {
        CHANGE_INITIAL -> 0
        CHANGE_SNAPSHOT -> 1
        CHANGE_ADDED -> 2
        CHANGE_UPDATED -> 3
        CHANGE_REMOVED -> 4
        CHANGE_GAP -> 5
        else -> 6
    }
}
