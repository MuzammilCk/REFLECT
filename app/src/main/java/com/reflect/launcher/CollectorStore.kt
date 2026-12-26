package com.reflect.launcher

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.InputStream
import java.io.Writer
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Durable local SQLite storage for Build 003 REFLECT Data Collector.
 *
 * - Holds `context.applicationContext` only (never retains an `Activity`).
 * - Executes all `enqueue*` writes and synchronous `submitSync` writes
 *   (`insertUsageImportBatch`, `updateSessionContext`) on a single daemon thread
 *   (`reflect-collector-db`) so zero slow disk I/O runs on the UI thread and all SQLite
 *   writes are strictly serialized.
 * - Executes `exportAllCsvVerified` as a single read-consistent snapshot task on the same
 *   executor after draining all prior queued writes, verifying actual written destination
 *   bytes via read-back streaming before reporting parity.
 * - Emits zero Logcat dumps of personal rows, package names, or app labels, and
 *   performs zero network calls or automatic uploads.
 *
 * Synchronous query/write methods must be called off the UI thread.
 */
internal class CollectorStore(
    context: Context,
    private val onWriteError: ((operation: String) -> Unit)? = null
) : SQLiteOpenHelper(
    context.applicationContext,
    CollectorSchema.DB_NAME,
    null,
    CollectorSchema.SCHEMA_VERSION
) {
    private val closed = AtomicBoolean(false)
    private val writeErrorCount = AtomicLong(0L)
    private val writerThreadId = AtomicLong(-1L)

    private val writerExecutor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, WRITER_THREAD_NAME).apply {
            isDaemon = true
            writerThreadId.set(id)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        for (sql in CollectorSchema.ALL_CREATE_STATEMENTS) {
            db.execSQL(sql)
        }
        val nowWallMs = System.currentTimeMillis()
        putMeta(db, CollectorSchema.META_SCHEMA_VERSION, CollectorSchema.SCHEMA_VERSION.toString())
        putMeta(db, CollectorSchema.META_EXPORT_FORMAT_VERSION, CollectorSchema.EXPORT_FORMAT_VERSION)
        putMeta(db, CollectorSchema.META_EXCLUSION_POLICY_VERSION, CollectorSchema.EXCLUSION_POLICY_VERSION)
        putMeta(db, CollectorSchema.META_CREATED_WALL_MS, nowWallMs.toString())
        putMeta(db, CollectorSchema.META_LAST_CATALOGUE_SEQ, "0")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException(
            "Unsupported schema upgrade from v$oldVersion to v$newVersion; refusing to drop existing data"
        )
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException(
            "Unsupported schema downgrade from v$oldVersion to v$newVersion; refusing to drop existing data"
        )
    }

    // -------------------------------------------------------------------------
    // Non-blocking UI-safe enqueue API (single background daemon writer)
    // -------------------------------------------------------------------------

    fun enqueueSessionEntry(row: HomeSessionRow): Boolean = submitWrite("sessionEntry") {
        insertSessionEntry(row)
    }

    fun enqueueSessionExit(
        sessionId: String,
        exitWallMs: Long,
        exitElapsedRealtimeMs: Long,
        terminationReason: String,
        exitInstanceId: Int?,
        gapFlag: String? = null
    ): Boolean = submitWrite("sessionExit") {
        check(updateSessionExit(
            sessionId = sessionId,
            exitWallMs = exitWallMs,
            exitElapsedRealtimeMs = exitElapsedRealtimeMs,
            terminationReason = terminationReason,
            exitInstanceId = exitInstanceId,
            gapFlag = gapFlag
        )) { "Session exit without a stored entry" }
    }

    fun enqueueSessionGap(row: SessionGapRow): Boolean = submitWrite("sessionGap") {
        insertSessionGap(row)
    }

    fun enqueueLaunchEvent(row: LaunchEventRow): Boolean = submitWrite("launchEvent") {
        insertLaunchEvent(row)
    }

    fun enqueueCatalogueBatch(rows: List<CatalogueHistoryRow>): Boolean = submitWrite("catalogueBatch") {
        appendCatalogueBatch(rows)
    }

    fun enqueueUsageImport(batch: ImportLogRow, events: List<UsageEventRow>): Boolean =
        submitWrite("usageImport") {
            insertUsageImportBatch(batch, events)
        }

    // -------------------------------------------------------------------------
    // Worker-thread synchronous write API
    // -------------------------------------------------------------------------

    fun insertSessionEntry(row: HomeSessionRow): Unit = submitSync {
        CollectorSchema.validateTerminationReason(row.terminationReason)
        val db = writableDatabase
        db.insertOrThrow(CollectorSchema.TABLE_HOME_SESSIONS, null, toHomeSessionValues(row))
    }

    fun updateSessionExit(
        sessionId: String,
        exitWallMs: Long,
        exitElapsedRealtimeMs: Long,
        terminationReason: String,
        exitInstanceId: Int?,
        gapFlag: String? = null
    ): Boolean = submitSync {
        CollectorSchema.validateTerminationReason(terminationReason)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val mergedGapFlag = if (gapFlag.isNullOrBlank()) {
                null
            } else {
                val existingGap = querySingleString(
                    db,
                    "SELECT gap_flag FROM ${CollectorSchema.TABLE_HOME_SESSIONS} WHERE session_id = ?",
                    arrayOf(sessionId)
                )
                CollectorCoordinatorLogic.mergeGapFlags(existingGap, gapFlag)
            }

            val values = ContentValues().apply {
                put("exit_wall_ms", exitWallMs)
                put("exit_elapsed_realtime_ms", exitElapsedRealtimeMs)
                put("termination_reason", terminationReason)
                putNullableInt("exit_instance_id", exitInstanceId)
                if (mergedGapFlag != null) {
                    put("gap_flag", mergedGapFlag)
                }
            }
            val updated = db.update(
                CollectorSchema.TABLE_HOME_SESSIONS,
                values,
                "session_id = ?",
                arrayOf(sessionId)
            )
            db.setTransactionSuccessful()
            updated == 1
        } finally {
            db.endTransaction()
        }
    }

    fun insertSessionGap(row: SessionGapRow): Long = submitSync {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val id = db.insertOrThrow(CollectorSchema.TABLE_SESSION_GAPS, null, toSessionGapValues(row))
            // Attached gaps must survive even if no exit ever arrives. A process
            // boundary is evidence of an open row, never of an exact exit or cause.
            if (row.sessionId != null) {
                mergeSessionGap(db, row.sessionId, row.reason)
            } else if (row.reason == SessionGapCodes.PROCESS_START) {
                // Build 003 could leave resolved rows beyond its most recent import.
                // Do this before a new query can bridge or obscure a historical gap.
                val covered = completedCoverage()
                val uncovered = mutableListOf<String>()
                db.rawQuery(
                    "SELECT session_id, entry_wall_ms, prev_app_event_wall_ms FROM ${CollectorSchema.TABLE_HOME_SESSIONS} " +
                        "WHERE context_status = 'resolved'", null
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        val entry = cursor.getLong(1)
                        if (cursor.isNull(2) || cursor.getLong(2) > entry ||
                            covered.none { entry in it && cursor.getLong(2) in it }
                        ) uncovered.add(cursor.getString(0))
                    }
                }
                for (sessionId in uncovered) {
                    db.update(CollectorSchema.TABLE_HOME_SESSIONS, pendingContext(), "session_id = ?", arrayOf(sessionId))
                }
                val open = mutableListOf<String>()
                db.rawQuery(
                    "SELECT session_id FROM ${CollectorSchema.TABLE_HOME_SESSIONS} " +
                        "WHERE process_run_id <> ? AND exit_wall_ms IS NULL",
                    arrayOf(row.processRunId)
                ).use { cursor -> while (cursor.moveToNext()) open.add(cursor.getString(0)) }
                for (sessionId in open) mergeSessionGap(db, sessionId, "openAcrossProcessStart")
            }
            db.setTransactionSuccessful()
            id
        } finally {
            db.endTransaction()
        }
    }

    private fun mergeSessionGap(db: SQLiteDatabase, sessionId: String, code: String) {
        val args = arrayOf(sessionId)
        val existing = querySingleString(
            db, "SELECT gap_flag FROM ${CollectorSchema.TABLE_HOME_SESSIONS} WHERE session_id = ?", args
        )
        val merged = CollectorCoordinatorLogic.mergeGapFlags(existing, code)
        if (merged != existing) {
            val values = ContentValues().apply { putNullableString("gap_flag", merged) }
            db.update(CollectorSchema.TABLE_HOME_SESSIONS, values, "session_id = ?", args)
        }
    }

    fun insertLaunchEvent(row: LaunchEventRow): Unit = submitSync {
        CollectorSchema.validateLaunchOutcome(row.launchResult, row.failureCategory)
        val db = writableDatabase
        db.insertOrThrow(CollectorSchema.TABLE_LAUNCH_EVENTS, null, toLaunchEventValues(row))
    }

    /**
     * Inserts a historical `UsageEvents` import batch transactionally using
     * `INSERT OR IGNORE` deduplication on `dedup_key`.
     *
     * Never fabricates `event_elapsed_realtime_ms` (requires `null` on all rows).
     * Persists actual SQLite-observed `raw_count`, `inserted_count`, and
     * `deduplicated_count` into `import_log` (`raw == inserted + deduplicated`).
     */
    fun insertUsageImportBatch(batch: ImportLogRow, events: List<UsageEventRow>): UsageImportCounts {
        CollectorSchema.validateImportStatus(batch.status)
        require(events.isEmpty() || batch.status == UsageImportLogic.STATUS_SUCCESS ||
            batch.status == UsageImportLogic.STATUS_PARTIAL) { "Events require a usable batch" }
        for (event in events) {
            require(event.importBatchId == batch.importBatchId) { "Usage event from another batch" }
            require(event.eventElapsedRealtimeMs == null) {
                "Historical UsageEvents must keep event_elapsed_realtime_ms = null"
            }
            require(event.dedupKey.isNotBlank()) { "dedup_key must not be blank" }
        }

        return submitSync {
            val db = writableDatabase
            db.beginTransaction()
            try {
                var inserted = 0
                var deduplicated = 0
                var firstResume = Long.MAX_VALUE
                var lastResume = Long.MIN_VALUE
                val policy = UsageImportLogic.ExclusionPolicy()
                for (event in events) {
                    val rowId = db.insertWithOnConflict(
                        CollectorSchema.TABLE_USAGE_EVENTS,
                        null,
                        toUsageEventValues(event),
                        SQLiteDatabase.CONFLICT_IGNORE
                    )
                    if (rowId == -1L) {
                        deduplicated++
                    } else {
                        inserted++
                        if (event.eventType == UsageImportLogic.EVENT_ACTIVITY_RESUMED &&
                            event.packageName.isNotBlank() && !policy.isExcluded(event.packageName, event.className)
                        ) {
                            firstResume = minOf(firstResume, event.eventWallMs)
                            lastResume = maxOf(lastResume, event.eventWallMs)
                        }
                    }
                }
                val counts = UsageImportCounts(
                    rawCount = events.size,
                    insertedCount = inserted,
                    deduplicatedCount = deduplicated
                )
                // The first observed time after a reversal is not its true floor.
                // A subsequent overlap can discover an earlier resume belonging
                // to the new epoch. Record the uncertainty for export-only replay.
                val priorHigh = if (firstResume == Long.MAX_VALUE) null else db.rawQuery(
                    "SELECT MAX(query_start_wall_ms) FROM ${CollectorSchema.TABLE_IMPORT_LOG} " +
                        "WHERE query_end_wall_ms < query_start_wall_ms", null
                ).use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }
                val backfill = priorHigh?.takeIf { firstResume < it }
                val resolvedBatch = batch.copy(
                    gapNotes = if (backfill == null) batch.gapNotes else
                        listOfNotNull(batch.gapNotes, "clockJump:backfillMs=$backfill>$firstResume").joinToString("; "),
                    rawCount = counts.rawCount,
                    insertedCount = counts.insertedCount,
                    deduplicatedCount = counts.deduplicatedCount
                )
                if (batch.status == UsageImportLogic.STATUS_SUCCESS || batch.status == UsageImportLogic.STATUS_PARTIAL) {
                    invalidateStaleContexts(db, firstResume, lastResume, batch.gapNotes)
                }
                if (backfill != null || batch.queryEndWallMs < batch.queryStartWallMs) {
                    val low = if (backfill != null) firstResume else batch.queryEndWallMs
                    val high = backfill ?: batch.queryStartWallMs
                    // Invalidate old estimates atomically, including a prior app
                    // carried through the rollback into a later Home entry.
                    db.update(CollectorSchema.TABLE_HOME_SESSIONS, pendingContext(),
                        "context_status = 'resolved' AND entry_wall_ms >= ? AND prev_app_event_wall_ms < ?",
                        arrayOf(low.toString(), high.toString()))
                }
                db.insertOrThrow(CollectorSchema.TABLE_IMPORT_LOG, null, toImportLogValues(resolvedBatch))
                db.setTransactionSuccessful()
                counts
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun pendingContext() = ContentValues().apply {
        put("context_status", UsageImportLogic.CTX_PENDING_IMPORT)
        putNull("prev_app_id")
        putNull("prev_app_package")
        putNull("prev_app_class")
        putNull("prev_app_event_wall_ms")
        putNull("prev_app_age_ms")
    }

    // The success cursor can advance past an entry before reconciliation runs.
    // Make potentially stale rows retriable in the SAME transaction as the new
    // evidence. Even an immediate export then shows pending, never a stale app.
    private fun invalidateStaleContexts(db: SQLiteDatabase, first: Long, last: Long, notes: String?) {
        val pending = pendingContext()
        val eligible = "context_status IN ('resolved','clockJump','ambiguousUsageOrder','noPriorRealApp')"
        if (first <= last) {
            db.update(CollectorSchema.TABLE_HOME_SESSIONS, pending,
                "$eligible AND entry_wall_ms >= ? AND (prev_app_event_wall_ms IS NULL OR prev_app_event_wall_ms <= ?)",
                arrayOf(first.toString(), last.toString()))
        }
        // Even a fully deduplicated retry can supply previously unseen rollback evidence.
        for (window in UsageImportLogic.clockJumpWindows(notes)) {
            db.update(CollectorSchema.TABLE_HOME_SESSIONS, pending,
                "$eligible AND entry_wall_ms BETWEEN ? AND ?",
                arrayOf(window.first.toString(), window.last.toString()))
        }
    }

    // Only the context columns are replaced. Re-read gap flags on the writer to
    // preserve an exit or another gap queued after the reconciliation snapshot.
    private fun updateSessionContext(row: HomeSessionRow): Boolean = submitSync {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val args = arrayOf(row.sessionId)
            val existingGap = querySingleString(
                db, "SELECT gap_flag FROM ${CollectorSchema.TABLE_HOME_SESSIONS} WHERE session_id = ?", args
            )
            val values = ContentValues().apply {
                putNullableString("prev_app_id", row.prevAppId)
                putNullableString("prev_app_package", row.prevAppPackage)
                putNullableString("prev_app_class", row.prevAppClass)
                putNullableLong("prev_app_event_wall_ms", row.prevAppEventWallMs)
                putNullableLong("prev_app_age_ms", row.prevAppAgeMs)
                putNullableString("context_status", row.contextStatus)
                putNullableString("exclusion_policy_version", row.exclusionPolicyVersion)
                putNullableString("gap_flag", CollectorCoordinatorLogic.mergeGapFlags(existingGap, row.gapFlag))
                putNullableLong("catalogue_seq", row.catalogueSeq)
            }
            val updated = db.update(CollectorSchema.TABLE_HOME_SESSIONS, values, "session_id = ?", args)
            db.setTransactionSuccessful()
            updated == 1
        } finally {
            db.endTransaction()
        }
    }

    /** Read the original stream crossings even when INSERT OR IGNORE removed an endpoint. */
    fun queryClockJumpWindows(): List<LongRange> {
        val windows = mutableListOf<LongRange>()
        dbForRead.rawQuery(
            "SELECT gap_notes FROM ${CollectorSchema.TABLE_IMPORT_LOG} " +
                "WHERE status IN ('success', 'partial') AND gap_notes LIKE '%clockJump:backwardMs=%'",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) windows.addAll(UsageImportLogic.clockJumpWindows(cursor.getString(0)))
        }
        return windows
    }

    // Only materialize the winning timestamp and ties for each entry. The original
    // stream's backwards steps are recorded before deduplication in import_log.
    private fun latestResumes(at: Long, policy: UsageImportLogic.ExclusionPolicy): List<UsageImportLogic.UsageEventRecord> {
        val rows = mutableListOf<UsageImportLogic.UsageEventRecord>()
        dbForRead.query(
            CollectorSchema.TABLE_USAGE_EVENTS, CollectorSchema.USAGE_EVENTS_COLUMNS.toTypedArray(),
            "event_wall_ms <= ? AND event_type = ?", arrayOf(at.toString(), UsageImportLogic.EVENT_ACTIVITY_RESUMED.toString()),
            null, null, "event_wall_ms DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val row = readUsageEventRow(cursor)
                if (rows.isNotEmpty() && row.eventWallMs != rows.first().eventWallMs) break
                if (row.packageName.isNotBlank() && !policy.isExcluded(row.packageName, row.className)) {
                    rows.add(CollectorCoordinatorLogic.toUsageEventRecord(row))
                }
            }
        }
        return rows
    }

    /** Called on the collector executor after committing an import. */
    fun reconcileSessionsAfterImport(batch: ImportLogRow, usageAccessGranted: Boolean): Int {
        if (batch.status != UsageImportLogic.STATUS_SUCCESS && batch.status != UsageImportLogic.STATUS_PARTIAL) {
            return 0
        }
        check(flush()) { "Pending collector writes" }
        val windows = queryClockJumpWindows()
        val catalogue = queryCatalogueHistoryAll().map(CollectorCoordinatorLogic::toCatalogueEntryRecord)
        val earliestCrossing = UsageImportLogic.clockJumpWindows(batch.gapNotes).minOfOrNull { it.first }
        val start = minOf(batch.queryStartWallMs, earliestCrossing ?: batch.queryStartWallMs)
        val coverage = completedCoverage()
        val policy = UsageImportLogic.ExclusionPolicy()
        var count = 0
        for (session in querySessionsForContextReconciliation(start)) {
            if (!CollectorCoordinatorLogic.shouldReconcileSession(session, start)) continue
            val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
                entryWallMs = session.entryWallMs,
                entryElapsedRealtimeMs = session.entryElapsedRealtimeMs,
                entryBootCount = session.bootCount,
                clockJumpWindows = windows,
                allEvents = latestResumes(session.entryWallMs, policy),
                usageAccessGranted = usageAccessGranted,
                coverage = coverage,
                policy = policy,
                catalogueHistory = catalogue
            )
            val update = CollectorCoordinatorLogic.computeSessionContextUpdate(session, resolved) ?: continue
            if (updateSessionContext(update)) count++
        }
        return count
    }

    /**
     * Appends one committed catalogue batch sharing a single monotonic `catalogue_seq`.
     * Empty batches are ignored without advancing `last_catalogue_seq`.
     */
    fun appendCatalogueBatch(rows: List<CatalogueHistoryRow>): Long? = submitSync {
        if (rows.isEmpty()) return@submitSync null
        val seq = rows.first().catalogueSeq
        require(seq >= 1L) { "catalogue_seq must be >= 1: $seq" }
        for (row in rows) {
            require(row.catalogueSeq == seq) {
                "All rows in a catalogue batch must share one catalogue_seq ($seq vs ${row.catalogueSeq})"
            }
            CollectorSchema.validateCatalogueRow(row.changeType, row.isLaunchable)
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val previousSeq = getMetaLong(db, CollectorSchema.META_LAST_CATALOGUE_SEQ) ?: 0L
            require(seq > previousSeq) { "Catalogue sequence must strictly increase" }
            for (row in rows) {
                db.insertOrThrow(
                    CollectorSchema.TABLE_CATALOGUE_HISTORY,
                    null,
                    toCatalogueHistoryValues(row)
                )
            }
            putMeta(db, CollectorSchema.META_LAST_CATALOGUE_SEQ, seq.toString())
            db.setTransactionSuccessful()
            seq
        } finally {
            db.endTransaction()
        }
    }

    // -------------------------------------------------------------------------
    // Worker-thread query & read-consistent snapshot export API
    // -------------------------------------------------------------------------

    // The first read can run onCreate, including DDL and metadata writes.
    private val dbForRead: SQLiteDatabase get() = submitSync { readableDatabase }

    fun querySummaryCounts(): CollectorSummaryCounts = submitSync {
        val db = dbForRead
        db.beginTransaction()
        try {
            val summary = readSummaryCountsInTransaction(db)
            db.setTransactionSuccessful()
            summary
        } finally {
            db.endTransaction()
        }
    }

    fun queryLatestHomeSessionAtOrBefore(wallMs: Long): HomeSessionRow? {
        val db = dbForRead
        val cols = CollectorSchema.HOME_SESSIONS_COLUMNS.toTypedArray()
        db.query(
            CollectorSchema.TABLE_HOME_SESSIONS,
            cols,
            "entry_wall_ms <= ?",
            arrayOf(wallMs.toString()),
            null,
            null,
            "entry_wall_ms DESC, entry_elapsed_realtime_ms DESC, session_seq DESC",
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) readHomeSessionRow(cursor) else null
        }
    }

    fun queryUsageEventsForContext(upToWallMs: Long): List<UsageEventRow> {
        val db = dbForRead
        val cols = CollectorSchema.USAGE_EVENTS_COLUMNS.toTypedArray()
        val result = ArrayList<UsageEventRow>()
        db.query(
            CollectorSchema.TABLE_USAGE_EVENTS,
            cols,
            "event_wall_ms <= ?",
            arrayOf(upToWallMs.toString()),
            null,
            null,
            "event_wall_ms ASC, import_batch_id ASC, original_order_index ASC, local_event_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readUsageEventRow(cursor))
            }
        }
        return result
    }

    /**
     * Returns all imported `usage_events` rows with NO `event_wall_ms <= ?` filter so
     * [UsageImportLogic.resolvePreviousAppContext] preserves backward clock-jump evidence
     * (e.g. `[300, 150]` around `homeEntry = 200`) while still ignoring future events when
     * choosing `prev_app_*`.
     */
    fun queryAllUsageEventsForContext(): List<UsageEventRow> {
        val db = dbForRead
        val cols = CollectorSchema.USAGE_EVENTS_COLUMNS.toTypedArray()
        val result = ArrayList<UsageEventRow>()
        db.query(
            CollectorSchema.TABLE_USAGE_EVENTS,
            cols,
            null,
            null,
            null,
            null,
            "import_batch_id ASC, original_order_index ASC, local_event_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readUsageEventRow(cursor))
            }
        }
        return result
    }

    fun completedCoverage(forCursor: Boolean = false): List<LongRange> {
        val ranges = mutableListOf<LongRange>()
        dbForRead.rawQuery(
            "SELECT query_start_wall_ms, query_end_wall_ms FROM ${CollectorSchema.TABLE_IMPORT_LOG} " +
                "WHERE status = 'success' AND query_start_wall_ms >= 0 AND query_end_wall_ms > query_start_wall_ms",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) ranges.add(cursor.getLong(0) until cursor.getLong(1))
        }
        val rollbacks = mutableListOf<LongRange>()
        if (!forCursor) {
            dbForRead.rawQuery(
                "SELECT query_end_wall_ms, query_start_wall_ms, gap_notes FROM ${CollectorSchema.TABLE_IMPORT_LOG} " +
                    "WHERE query_end_wall_ms < query_start_wall_ms OR gap_notes LIKE '%clockJump:backfillMs=%'", null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val end = cursor.getLong(0)
                    val start = cursor.getLong(1)
                    if (end < start) rollbacks.add(end until start)
                    rollbacks.addAll(UsageImportLogic.rollbackBackfills(cursor.getString(2)))
                }
            }
        }
        return CollectorCoordinatorLogic.mergeCoverage(ranges, rollbacks)
    }

    // Stop at the first hole. A later manual one-hour query cannot skip a pending retry.
    fun queryLastCompletedImportEnd(): Long? = completedCoverage(forCursor = true).firstOrNull()?.last?.plus(1)

    /**
     * Returns `true` if at least one `'success'` or `'partial'` import batch exists.
     * Strictly excludes `'failed'` and `'permissionDenied'` rows.
     */
    fun hasSuccessfulOrPartialImport(): Boolean {
        val db = dbForRead
        db.rawQuery(
            "SELECT 1 FROM ${CollectorSchema.TABLE_IMPORT_LOG} " +
                "WHERE status IN ('success', 'partial') LIMIT 1",
            null
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    /**
     * Returns sessions awaiting or eligible for previous-app context reconciliation,
     * ordered chronologically. When [fromEntryWallMs] is provided, also includes sessions
     * with `entry_wall_ms >= fromEntryWallMs` so stale `'resolved'` rows covered by a
     * newly imported window are reconciled (e.g. Import A → open B → return Home → Import B).
     */
    fun querySessionsForContextReconciliation(fromEntryWallMs: Long? = null): List<HomeSessionRow> {
        val db = dbForRead
        val cols = CollectorSchema.HOME_SESSIONS_COLUMNS.toTypedArray()
        val result = ArrayList<HomeSessionRow>()
        val baseSelection =
            "context_status IS NULL OR context_status IN ('pendingImport', 'missingUsageAccess', 'noPriorRealApp')"
        val selection = if (fromEntryWallMs != null) {
            "($baseSelection) OR entry_wall_ms >= ?"
        } else {
            baseSelection
        }
        val selectionArgs = if (fromEntryWallMs != null) {
            arrayOf(fromEntryWallMs.toString())
        } else {
            null
        }
        db.query(
            CollectorSchema.TABLE_HOME_SESSIONS,
            cols,
            selection,
            selectionArgs,
            null,
            null,
            "entry_wall_ms ASC, entry_elapsed_realtime_ms ASC, process_run_id ASC, session_seq ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readHomeSessionRow(cursor))
            }
        }
        return result
    }

    fun queryCatalogueHistoryAll(): List<CatalogueHistoryRow> {
        val db = dbForRead
        val cols = CollectorSchema.CATALOGUE_HISTORY_COLUMNS.toTypedArray()
        val result = ArrayList<CatalogueHistoryRow>()
        db.query(
            CollectorSchema.TABLE_CATALOGUE_HISTORY,
            cols,
            null,
            null,
            null,
            null,
            "catalogue_seq ASC, history_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readCatalogueHistoryRow(cursor))
            }
        }
        return result
    }

    fun queryCatalogueHistoryUpTo(catalogueSeq: Long): List<CatalogueHistoryRow> {
        val db = dbForRead
        val cols = CollectorSchema.CATALOGUE_HISTORY_COLUMNS.toTypedArray()
        val result = ArrayList<CatalogueHistoryRow>()
        db.query(
            CollectorSchema.TABLE_CATALOGUE_HISTORY,
            cols,
            "catalogue_seq <= ?",
            arrayOf(catalogueSeq.toString()),
            null,
            null,
            "catalogue_seq ASC, history_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(readCatalogueHistoryRow(cursor))
            }
        }
        return result
    }

    /**
     * Unverified legacy export entry point kept compiling for Wave 3A only; superseded by
     * [exportAllCsvVerified]. Fails loudly in [CsvExporter.verifyExportParity] because no
     * read-back stream is provided.
     *
     * Must be called off the UI thread.
     */
    fun exportAllCsv(writerProvider: (fileName: String) -> Writer): ExportSummary =
        submitSync {
            exportAllCsvInSnapshot(writerProvider = writerProvider, readBackProvider = null)
        }

    /**
     * Exports all five spec.md §7 CSV files from a single read-consistent snapshot executed on
     * the single-writer executor after all previously queued writes complete, then closes each
     * destination [Writer] and re-reads the actual written bytes via [readBackProvider] to verify
     * RFC-4180 record count, header match, column counts, and SHA-256 parity.
     *
     * Fails loudly with [ExportParityException] on any DB-vs-CSV, read-back, count, or hash
     * mismatch. Must be called off the UI thread.
     */
    fun exportAllCsvVerified(
        writerProvider: (fileName: String) -> Writer,
        readBackProvider: (fileName: String) -> InputStream
    ): ExportSummary = submitSync {
        exportAllCsvInSnapshot(writerProvider = writerProvider, readBackProvider = readBackProvider)
    }

    private fun exportAllCsvInSnapshot(
        writerProvider: (fileName: String) -> Writer,
        readBackProvider: ((fileName: String) -> InputStream)?
    ): ExportSummary {
        val db = dbForRead
        db.beginTransaction()
        try {
            val expectedCounts = mapOf(
                CollectorSchema.CSV_USAGE_EVENTS to countTable(db, CollectorSchema.TABLE_USAGE_EVENTS),
                CollectorSchema.CSV_HOME_SESSIONS to countTable(db, CollectorSchema.TABLE_HOME_SESSIONS),
                CollectorSchema.CSV_LAUNCH_EVENTS to countTable(db, CollectorSchema.TABLE_LAUNCH_EVENTS),
                CollectorSchema.CSV_CATALOGUE_HISTORY to countTable(db, CollectorSchema.TABLE_CATALOGUE_HISTORY),
                CollectorSchema.CSV_IMPORT_LOG to countTable(db, CollectorSchema.TABLE_IMPORT_LOG)
            )

            val results = ArrayList<ExportFileResult>(5)

            results.add(
                exportCursorTable(
                    db = db,
                    tableName = CollectorSchema.TABLE_USAGE_EVENTS,
                    fileName = CollectorSchema.CSV_USAGE_EVENTS,
                    columns = CollectorSchema.USAGE_EVENTS_COLUMNS,
                    orderBy = "local_event_id ASC",
                    expectedCount = expectedCounts.getValue(CollectorSchema.CSV_USAGE_EVENTS),
                    writerProvider = writerProvider,
                    readBackProvider = readBackProvider
                ) { cursor -> CsvExporter.toUsageEventFields(readUsageEventRow(cursor)) }
            )

            results.add(
                exportCursorTable(
                    db = db,
                    tableName = CollectorSchema.TABLE_HOME_SESSIONS,
                    fileName = CollectorSchema.CSV_HOME_SESSIONS,
                    columns = CollectorSchema.HOME_SESSIONS_COLUMNS,
                    orderBy = "entry_wall_ms ASC, process_run_id ASC, session_seq ASC",
                    expectedCount = expectedCounts.getValue(CollectorSchema.CSV_HOME_SESSIONS),
                    writerProvider = writerProvider,
                    readBackProvider = readBackProvider
                ) { cursor -> CsvExporter.toHomeSessionFields(readHomeSessionRow(cursor)) }
            )

            results.add(
                exportCursorTable(
                    db = db,
                    tableName = CollectorSchema.TABLE_LAUNCH_EVENTS,
                    fileName = CollectorSchema.CSV_LAUNCH_EVENTS,
                    columns = CollectorSchema.LAUNCH_EVENTS_COLUMNS,
                    orderBy = "tap_wall_ms ASC, process_run_id ASC, selection_seq ASC",
                    expectedCount = expectedCounts.getValue(CollectorSchema.CSV_LAUNCH_EVENTS),
                    writerProvider = writerProvider,
                    readBackProvider = readBackProvider
                ) { cursor -> CsvExporter.toLaunchEventFields(readLaunchEventRow(cursor)) }
            )

            results.add(
                exportCursorTable(
                    db = db,
                    tableName = CollectorSchema.TABLE_CATALOGUE_HISTORY,
                    fileName = CollectorSchema.CSV_CATALOGUE_HISTORY,
                    columns = CollectorSchema.CATALOGUE_HISTORY_COLUMNS,
                    orderBy = "catalogue_seq ASC, history_id ASC",
                    expectedCount = expectedCounts.getValue(CollectorSchema.CSV_CATALOGUE_HISTORY),
                    writerProvider = writerProvider,
                    readBackProvider = readBackProvider
                ) { cursor -> CsvExporter.toCatalogueHistoryFields(readCatalogueHistoryRow(cursor)) }
            )

            results.add(
                exportCursorTable(
                    db = db,
                    tableName = CollectorSchema.TABLE_IMPORT_LOG,
                    fileName = CollectorSchema.CSV_IMPORT_LOG,
                    columns = CollectorSchema.IMPORT_LOG_COLUMNS,
                    orderBy = "attempt_wall_ms ASC, import_batch_id ASC",
                    expectedCount = expectedCounts.getValue(CollectorSchema.CSV_IMPORT_LOG),
                    writerProvider = writerProvider,
                    readBackProvider = readBackProvider
                ) { cursor -> CsvExporter.toImportLogFields(readImportLogRow(cursor)) }
            )

            val summary = CsvExporter.verifyExportParity(results, expectedCounts)
            db.setTransactionSuccessful()
            return summary
        } finally {
            db.endTransaction()
        }
    }

    private fun exportCursorTable(
        db: SQLiteDatabase,
        tableName: String,
        fileName: String,
        columns: List<String>,
        orderBy: String,
        expectedCount: Long,
        writerProvider: (String) -> Writer,
        readBackProvider: ((String) -> InputStream)?,
        rowMapper: (Cursor) -> List<String?>
    ): ExportFileResult {
        val written = writerProvider(fileName).use { writer ->
            db.query(tableName, columns.toTypedArray(), null, null, null, null, orderBy).use { cursor ->
                CsvExporter.writeTable(
                    fileName = fileName,
                    columns = columns,
                    writer = writer,
                    expectedRowCount = expectedCount
                ) { emit ->
                    while (cursor.moveToNext()) {
                        emit(rowMapper(cursor))
                    }
                }
            }
        }
        return if (readBackProvider == null) {
            written
        } else {
            CsvExporter.verifyWrittenStream(
                expected = written,
                readStream = { readBackProvider(fileName) },
                expectedColumns = columns
            )
        }
    }

    /**
     * Drains all previously submitted writes on the background executor.
     * Returns `true` if drained before [timeoutMs], `false` on timeout/shutdown/interruption.
     */
    fun flush(timeoutMs: Long = DEFAULT_FLUSH_TIMEOUT_MS): Boolean {
        if (Thread.currentThread().id == writerThreadId.get()) return true
        return try {
            val future = writerExecutor.submit {}
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
            true
        } catch (_: Exception) {
            false
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        writerExecutor.shutdown()
        try {
            writerExecutor.awaitTermination(DEFAULT_CLOSE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
        super.close()
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private fun <T> submitSync(action: () -> T): T {
        // Already-accepted enqueue tasks may drain after close() starts.
        if (Thread.currentThread().id == writerThreadId.get()) return action()
        check(!closed.get()) { "CollectorStore is closed" }
        val future = try {
            writerExecutor.submit(Callable { action() })
        } catch (e: RejectedExecutionException) {
            throw IllegalStateException("CollectorStore is closed", e)
        }
        return try {
            future.get()
        } catch (e: ExecutionException) {
            throw e.cause ?: e
        }
    }

    private fun submitWrite(operation: String, action: () -> Unit): Boolean {
        if (closed.get()) return false
        return try {
            writerExecutor.execute {
                try {
                    action()
                } catch (_: RuntimeException) {
                    writeErrorCount.incrementAndGet()
                    onWriteError?.invoke(operation)
                }
            }
            true
        } catch (_: RejectedExecutionException) {
            false
        }
    }

    private fun readSummaryCountsInTransaction(db: SQLiteDatabase): CollectorSummaryCounts =
        CollectorSummaryCounts(
            usageEventsCount = countTable(db, CollectorSchema.TABLE_USAGE_EVENTS),
            homeSessionsCount = countTable(db, CollectorSchema.TABLE_HOME_SESSIONS),
            launchEventsCount = countTable(db, CollectorSchema.TABLE_LAUNCH_EVENTS),
            catalogueHistoryCount = countTable(db, CollectorSchema.TABLE_CATALOGUE_HISTORY),
            importLogCount = countTable(db, CollectorSchema.TABLE_IMPORT_LOG),
            sessionGapCount = countTable(db, CollectorSchema.TABLE_SESSION_GAPS),
            lastCatalogueSeq = getMetaLong(db, CollectorSchema.META_LAST_CATALOGUE_SEQ) ?: 0L,
            schemaVersion = getMetaLong(db, CollectorSchema.META_SCHEMA_VERSION)?.toInt()
                ?: CollectorSchema.SCHEMA_VERSION,
            exportFormatVersion = getMetaString(db, CollectorSchema.META_EXPORT_FORMAT_VERSION)
                ?: CollectorSchema.EXPORT_FORMAT_VERSION,
            exclusionPolicyVersion = getMetaString(db, CollectorSchema.META_EXCLUSION_POLICY_VERSION)
                ?: CollectorSchema.EXCLUSION_POLICY_VERSION,
            writeErrorCount = writeErrorCount.get()
        )

    private fun countTable(db: SQLiteDatabase, tableName: String): Long {
        db.rawQuery("SELECT COUNT(*) FROM $tableName", null).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    private fun putMeta(db: SQLiteDatabase, key: String, value: String) {
        val values = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        db.insertWithOnConflict(
            CollectorSchema.TABLE_COLLECTOR_META,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    private fun getMetaString(db: SQLiteDatabase, key: String): String? = querySingleString(
        db,
        "SELECT value FROM ${CollectorSchema.TABLE_COLLECTOR_META} WHERE key = ?",
        arrayOf(key)
    )

    private fun getMetaLong(db: SQLiteDatabase, key: String): Long? =
        getMetaString(db, key)?.toLongOrNull()

    private fun querySingleString(db: SQLiteDatabase, sql: String, args: Array<String>): String? {
        db.rawQuery(sql, args).use { cursor ->
            return if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
    }

    private fun toSessionGapValues(row: SessionGapRow): ContentValues = ContentValues().apply {
        put("process_run_id", row.processRunId)
        putNullableString("session_id", row.sessionId)
        put("wall_ms", row.wallMs)
        put("elapsed_realtime_ms", row.elapsedRealtimeMs)
        put("instance_id", row.instanceId)
        put("reason", row.reason)
        put("timezone_id", row.timezoneId)
        put("utc_offset_ms", row.utcOffsetMs)
        putNullableInt("boot_count", row.bootCount)
    }

    private fun toUsageEventValues(row: UsageEventRow): ContentValues = ContentValues().apply {
        put("import_batch_id", row.importBatchId)
        put("original_order_index", row.originalOrderIndex)
        put("event_wall_ms", row.eventWallMs)
        putNullableLong("event_elapsed_realtime_ms", row.eventElapsedRealtimeMs)
        put("event_type", row.eventType)
        put("package_name", row.packageName)
        putNullableString("class_name", row.className)
        put("timezone_id", row.timezoneId)
        put("utc_offset_ms", row.utcOffsetMs)
        put("dedup_key", row.dedupKey)
    }

    private fun toHomeSessionValues(row: HomeSessionRow): ContentValues = ContentValues().apply {
        put("session_id", row.sessionId)
        put("process_run_id", row.processRunId)
        put("session_seq", row.sessionSeq)
        put("entry_wall_ms", row.entryWallMs)
        put("entry_elapsed_realtime_ms", row.entryElapsedRealtimeMs)
        putNullableLong("exit_wall_ms", row.exitWallMs)
        putNullableLong("exit_elapsed_realtime_ms", row.exitElapsedRealtimeMs)
        putNullableString("termination_reason", row.terminationReason)
        putNullableString("gap_flag", row.gapFlag)
        put("timezone_id", row.timezoneId)
        put("utc_offset_ms", row.utcOffsetMs)
        putNullableInt("boot_count", row.bootCount)
        putNullableString("prev_app_id", row.prevAppId)
        putNullableString("prev_app_package", row.prevAppPackage)
        putNullableString("prev_app_class", row.prevAppClass)
        putNullableLong("prev_app_event_wall_ms", row.prevAppEventWallMs)
        putNullableLong("prev_app_age_ms", row.prevAppAgeMs)
        putNullableString("context_status", row.contextStatus)
        putNullableString("exclusion_policy_version", row.exclusionPolicyVersion)
        putNullableLong("catalogue_seq", row.catalogueSeq)
        put("entry_instance_id", row.entryInstanceId)
        putNullableInt("exit_instance_id", row.exitInstanceId)
    }

    private fun toLaunchEventValues(row: LaunchEventRow): ContentValues = ContentValues().apply {
        put("selection_id", row.selectionId)
        put("process_run_id", row.processRunId)
        put("selection_seq", row.selectionSeq)
        putNullableString("session_id", row.sessionId)
        put("tap_wall_ms", row.tapWallMs)
        put("tap_elapsed_realtime_ms", row.tapElapsedRealtimeMs)
        put("result_wall_ms", row.resultWallMs)
        put("result_elapsed_realtime_ms", row.resultElapsedRealtimeMs)
        put("app_id", row.appId)
        put("package_name", row.packageName)
        putNullableString("class_name", row.className)
        putNullableLong("user_serial", CollectorSchema.normalizeUserSerial(row.userSerial))
        put("launch_result", row.launchResult)
        putNullableString("failure_category", row.failureCategory)
        put("timezone_id", row.timezoneId)
        put("utc_offset_ms", row.utcOffsetMs)
        putNullableInt("boot_count", row.bootCount)
    }

    private fun toCatalogueHistoryValues(row: CatalogueHistoryRow): ContentValues = ContentValues().apply {
        put("catalogue_seq", row.catalogueSeq)
        put("effective_wall_ms", row.effectiveWallMs)
        put("effective_elapsed_realtime_ms", row.effectiveElapsedRealtimeMs)
        put("change_type", row.changeType)
        put("app_id", row.appId)
        put("package_name", row.packageName)
        put("class_name", row.className)
        putNullableLong("user_serial", CollectorSchema.normalizeUserSerial(row.userSerial))
        put("historical_label", row.historicalLabel)
        putNullableInt("is_launchable", row.isLaunchable)
        put("timezone_id", row.timezoneId)
        put("utc_offset_ms", row.utcOffsetMs)
        putNullableInt("boot_count", row.bootCount)
        putNullableString("gap_note", row.gapNote)
    }

    private fun toImportLogValues(row: ImportLogRow): ContentValues = ContentValues().apply {
        put("import_batch_id", row.importBatchId)
        put("query_start_wall_ms", row.queryStartWallMs)
        put("query_end_wall_ms", row.queryEndWallMs)
        put("attempt_wall_ms", row.attemptWallMs)
        put("attempt_elapsed_realtime_ms", row.attemptElapsedRealtimeMs)
        put("timezone_id", row.timezoneId)
        put("utc_offset_ms", row.utcOffsetMs)
        putNullableInt("boot_count", row.bootCount)
        put("status", row.status)
        putNullableString("failure_category", row.failureCategory)
        put("raw_count", row.rawCount)
        put("inserted_count", row.insertedCount)
        put("deduplicated_count", row.deduplicatedCount)
        putNullableString("gap_notes", row.gapNotes)
    }

    private fun readUsageEventRow(c: Cursor): UsageEventRow = UsageEventRow(
        localEventId = c.getLongOrNull(0),
        importBatchId = c.getString(1),
        originalOrderIndex = c.getInt(2),
        eventWallMs = c.getLong(3),
        eventElapsedRealtimeMs = c.getLongOrNull(4),
        eventType = c.getInt(5),
        packageName = c.getString(6),
        className = c.getStringOrNull(7),
        timezoneId = c.getString(8),
        utcOffsetMs = c.getInt(9),
        dedupKey = c.getString(10)
    )

    private fun readHomeSessionRow(c: Cursor): HomeSessionRow = HomeSessionRow(
        sessionId = c.getString(0),
        processRunId = c.getString(1),
        sessionSeq = c.getLong(2),
        entryWallMs = c.getLong(3),
        entryElapsedRealtimeMs = c.getLong(4),
        exitWallMs = c.getLongOrNull(5),
        exitElapsedRealtimeMs = c.getLongOrNull(6),
        terminationReason = c.getStringOrNull(7),
        gapFlag = c.getStringOrNull(8),
        timezoneId = c.getString(9),
        utcOffsetMs = c.getInt(10),
        bootCount = c.getIntOrNull(11),
        prevAppId = c.getStringOrNull(12),
        prevAppPackage = c.getStringOrNull(13),
        prevAppClass = c.getStringOrNull(14),
        prevAppEventWallMs = c.getLongOrNull(15),
        prevAppAgeMs = c.getLongOrNull(16),
        contextStatus = c.getStringOrNull(17),
        exclusionPolicyVersion = c.getStringOrNull(18),
        catalogueSeq = c.getLongOrNull(19),
        entryInstanceId = c.getInt(20),
        exitInstanceId = c.getIntOrNull(21)
    )

    private fun readLaunchEventRow(c: Cursor): LaunchEventRow = LaunchEventRow(
        selectionId = c.getString(0),
        processRunId = c.getString(1),
        selectionSeq = c.getLong(2),
        sessionId = c.getStringOrNull(3),
        tapWallMs = c.getLong(4),
        tapElapsedRealtimeMs = c.getLong(5),
        resultWallMs = c.getLong(6),
        resultElapsedRealtimeMs = c.getLong(7),
        appId = c.getString(8),
        packageName = c.getString(9),
        className = c.getStringOrNull(10),
        userSerial = c.getLongOrNull(11),
        launchResult = c.getString(12),
        failureCategory = c.getStringOrNull(13),
        timezoneId = c.getString(14),
        utcOffsetMs = c.getInt(15),
        bootCount = c.getIntOrNull(16)
    )

    private fun readCatalogueHistoryRow(c: Cursor): CatalogueHistoryRow = CatalogueHistoryRow(
        historyId = c.getLongOrNull(0),
        catalogueSeq = c.getLong(1),
        effectiveWallMs = c.getLong(2),
        effectiveElapsedRealtimeMs = c.getLong(3),
        changeType = c.getString(4),
        appId = c.getString(5),
        packageName = c.getString(6),
        className = c.getString(7),
        userSerial = c.getLongOrNull(8),
        historicalLabel = c.getString(9),
        isLaunchable = c.getIntOrNull(10),
        timezoneId = c.getString(11),
        utcOffsetMs = c.getInt(12),
        bootCount = c.getIntOrNull(13),
        gapNote = c.getStringOrNull(14)
    )

    private fun readImportLogRow(c: Cursor): ImportLogRow = ImportLogRow(
        importBatchId = c.getString(0),
        queryStartWallMs = c.getLong(1),
        queryEndWallMs = c.getLong(2),
        attemptWallMs = c.getLong(3),
        attemptElapsedRealtimeMs = c.getLong(4),
        timezoneId = c.getString(5),
        utcOffsetMs = c.getInt(6),
        bootCount = c.getIntOrNull(7),
        status = c.getString(8),
        failureCategory = c.getStringOrNull(9),
        rawCount = c.getInt(10),
        insertedCount = c.getInt(11),
        deduplicatedCount = c.getInt(12),
        gapNotes = c.getStringOrNull(13)
    )

    private fun ContentValues.putNullableLong(key: String, value: Long?) {
        if (value == null) putNull(key) else put(key, value)
    }

    private fun ContentValues.putNullableInt(key: String, value: Int?) {
        if (value == null) putNull(key) else put(key, value)
    }

    private fun ContentValues.putNullableString(key: String, value: String?) {
        if (value == null) putNull(key) else put(key, value)
    }

    private fun Cursor.getLongOrNull(index: Int): Long? = if (isNull(index)) null else getLong(index)

    private fun Cursor.getIntOrNull(index: Int): Int? = if (isNull(index)) null else getInt(index)

    private fun Cursor.getStringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)

    private companion object {
        const val WRITER_THREAD_NAME = "reflect-collector-db"
        const val DEFAULT_FLUSH_TIMEOUT_MS = 5_000L
        const val DEFAULT_CLOSE_TIMEOUT_MS = 2_000L
    }
}
