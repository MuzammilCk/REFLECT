package com.reflect.launcher

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.Settings
import java.io.OutputStreamWriter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicLong

/** Non-sensitive collector status snapshot (counts/versions/permission/result only). */
internal data class CollectorStatusSnapshot(
    val usageAccessGranted: Boolean,
    val summary: CollectorSummaryCounts?,
    val lastImportStatus: String? = null,
    val lastExportStatus: String? = null,
    val statusError: String? = null
)

internal fun formatCollectorStatus(snapshot: CollectorStatusSnapshot): String {
    val builder = StringBuilder("Collector status: ")
    builder.append(if (snapshot.usageAccessGranted) "usage access granted" else "usage access not granted")
    val s = snapshot.summary
    if (s == null) {
        builder.append(", tables unavailable")
    } else {
        builder.append(", schema v${s.schemaVersion} export v${s.exportFormatVersion}")
        builder.append(", sessions=${s.homeSessionsCount} gaps=${s.sessionGapCount} taps=${s.launchEventsCount}")
        builder.append(", usage=${s.usageEventsCount} imports=${s.importLogCount} catalogue=${s.catalogueHistoryCount}")
        builder.append(", lastCatalogueSeq=${s.lastCatalogueSeq}, writeErrors=${s.writeErrorCount}")
    }
    snapshot.lastImportStatus?.let { builder.append(", lastImport=$it") }
    snapshot.lastExportStatus?.let { builder.append(", lastExport=$it") }
    snapshot.statusError?.let { builder.append(", status=$it") }
    return builder.toString()
}

/**
 * Process/application-scoped collector wiring for Build 003.
 *
 * - Holds `applicationContext` only; never retains an `Activity`.
 * - Every boundary event is handed off synchronously with zero disk I/O on the UI thread to
 *   one background daemon executor (`reflect-collector`).
 * - No background polling, services, scheduling, network calls, or automatic uploads.
 * - Never logs app names, labels, events, or exception text.
 */
internal class CollectorCoordinator private constructor(context: Context) {
    private val appContext: Context = context.applicationContext ?: context
    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, COLLECTOR_THREAD_NAME).apply { isDaemon = true }
    }
    private val store = CollectorStore(appContext)
    private val importBatchSeq = AtomicLong(0L)
    private val catalogueLock = Any()

    @Volatile private var lastImportStatus: String? = null
    @Volatile private var lastExportStatus: String? = null

    private val tracker = CatalogueTracker(
        context = appContext,
        historyProvider = { loadCatalogueBaseline() },
        nextSeqProvider = { loadNextCatalogueSeq() },
        onScanResult = { result -> persistCatalogueScan(result) },
        storageSerializer = { action ->
            synchronized(catalogueLock) {
                store.flush()
                try {
                    action()
                } finally {
                    store.flush()
                }
            }
        }
    )

    fun attachProbe(probe: ProbeLog) {
        probe.onBoundaryEvent = { event -> onBoundaryEvent(event) }
    }

    // Main-thread entry point from ProbeLog; only enqueues, never touches disk.
    fun onBoundaryEvent(event: SessionBoundaryEvent) {
        when (event) {
            is SessionBoundaryEvent.Entry -> submit { persistEntry(event) }
            is SessionBoundaryEvent.Exit -> submit { persistExit(event) }
            is SessionBoundaryEvent.Gap -> submit { persistGap(event) }
        }
    }

    // Main-thread entry point from AppLaunch; only enqueues, never touches disk.
    fun persistLaunchEvent(row: LaunchEventRow) {
        submit { store.enqueueLaunchEvent(row) }
    }

    fun startCatalogue() {
        tracker.start(scanImmediately = true)
    }

    fun stopCatalogue() {
        tracker.stop()
    }

    fun refreshStatus(onDone: (CollectorStatusSnapshot) -> Unit) {
        submit { deliverStatus(onDone) }
    }

    // -------------------------------------------------------------------------
    // Background persistence tasks
    // -------------------------------------------------------------------------

    private fun persistEntry(event: SessionBoundaryEvent.Entry) {
        // Drain prior queued writes so the context query and catalogue sequence are current
        // and the entry insert runs before any later exit update on the store writer.
        store.flush()
        val summary = try {
            store.querySummaryCounts()
        } catch (_: RuntimeException) {
            null
        }
        val usageAccessGranted = UsageImporter.hasUsageAccess(appContext)
        val importAvailable = (summary?.importLogCount ?: 0L) > 0L
        val policy = UsageImportLogic.ExclusionPolicy()
        val context = resolveContext(event.wallMs, usageAccessGranted, importAvailable, policy)
        val catalogueSeq = summary?.lastCatalogueSeq?.takeIf { it > 0L }
        val row = HomeSessionRow(
            sessionId = event.sessionKey,
            processRunId = event.processRunId,
            sessionSeq = event.sessionSeq,
            entryWallMs = event.wallMs,
            entryElapsedRealtimeMs = event.elapsedRealtimeMs,
            timezoneId = event.timezoneId,
            utcOffsetMs = event.utcOffsetMs,
            bootCount = event.bootCount,
            prevAppId = context.prevAppId,
            prevAppPackage = context.prevAppPackage,
            prevAppClass = context.prevAppClass,
            prevAppEventWallMs = context.prevAppEventWallMs,
            prevAppAgeMs = context.prevAppAgeMs,
            contextStatus = context.contextStatus,
            exclusionPolicyVersion = context.exclusionPolicyVersion,
            catalogueSeq = catalogueSeq,
            entryInstanceId = event.entryInstanceId
        )
        store.enqueueSessionEntry(row)
    }

    private fun resolveContext(
        homeEntryWallMs: Long,
        usageAccessGranted: Boolean,
        importAvailable: Boolean,
        policy: UsageImportLogic.ExclusionPolicy
    ): UsageImportLogic.PreviousAppContext {
        return try {
            val rows = if (importAvailable) store.queryUsageEventsForContext(homeEntryWallMs) else emptyList()
            val events = rows.map { row ->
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
            }
            UsageImportLogic.resolvePreviousAppContext(
                events = events,
                homeEntryWallMs = homeEntryWallMs,
                usageAccessGranted = usageAccessGranted,
                exclusionPolicy = policy,
                importAvailable = importAvailable
            )
        } catch (_: RuntimeException) {
            // Never invent a previous app on read failure; keep status explicit.
            UsageImportLogic.PreviousAppContext(
                prevAppId = null,
                prevAppPackage = null,
                prevAppClass = null,
                prevAppEventWallMs = null,
                prevAppAgeMs = null,
                contextStatus = UsageImportLogic.CTX_PENDING_IMPORT,
                exclusionPolicyVersion = policy.version,
                hasUnverifiedExclusions = policy.hasUnverifiedExclusions,
                userSerial = null
            )
        }
    }

    private fun persistExit(event: SessionBoundaryEvent.Exit) {
        val gapFlag = event.gapFlags.takeIf { it.isNotEmpty() }?.joinToString(",")
        store.enqueueSessionExit(
            sessionId = event.sessionKey,
            exitWallMs = event.wallMs,
            exitElapsedRealtimeMs = event.elapsedRealtimeMs,
            terminationReason = event.terminationReason,
            exitInstanceId = event.exitInstanceId,
            gapFlag = gapFlag
        )
    }

    private fun persistGap(event: SessionBoundaryEvent.Gap) {
        val row = SessionGapRow(
            processRunId = event.processRunId,
            sessionId = event.sessionKey,
            wallMs = event.wallMs,
            elapsedRealtimeMs = event.elapsedRealtimeMs,
            instanceId = event.instanceId,
            reason = event.code,
            timezoneId = event.timezoneId,
            utcOffsetMs = event.utcOffsetMs,
            bootCount = event.bootCount
        )
        store.enqueueSessionGap(row)
    }

    private fun persistCatalogueScan(result: CatalogueScanResult) {
        val sourceRows = result.diffResult.rows
        if (sourceRows.isEmpty()) return
        val historyRows = sourceRows.map { rec ->
            CatalogueHistoryRow(
                catalogueSeq = rec.catalogueSeq,
                effectiveWallMs = rec.effectiveWallMs,
                effectiveElapsedRealtimeMs = rec.effectiveElapsedRealtimeMs,
                changeType = rec.changeType,
                appId = rec.appId,
                packageName = rec.packageName,
                className = rec.className,
                userSerial = rec.userSerial,
                historicalLabel = rec.historicalLabel,
                isLaunchable = rec.isLaunchable,
                timezoneId = rec.timezoneId,
                utcOffsetMs = rec.utcOffsetMs,
                bootCount = rec.bootCount,
                gapNote = rec.gapNote
            )
        }
        store.enqueueCatalogueBatch(historyRows)
    }

    private fun loadCatalogueBaseline(): List<CatalogueEntryRecord> =
        store.queryCatalogueHistoryUpTo(Long.MAX_VALUE).map { row ->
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

    private fun loadNextCatalogueSeq(): Long =
        store.querySummaryCounts().lastCatalogueSeq + 1L

    // -------------------------------------------------------------------------
    // On-demand usage import
    // -------------------------------------------------------------------------

    fun importUsageNow(onDone: (CollectorStatusSnapshot) -> Unit) {
        submit {
            val nowWallMs = System.currentTimeMillis()
            val previousEnd = try {
                queryLastSuccessfulImportEnd()
            } catch (_: RuntimeException) {
                null
            }
            val startWallMs = previousEnd ?: (nowWallMs - FIRST_IMPORT_WINDOW_MS)
            val batchSeq = importBatchSeq.incrementAndGet()
            val bootInt = readBootCount()
            val result = try {
                UsageImporter.importRange(
                    context = appContext,
                    processRunId = ProbeLog.processRunId,
                    batchSeq = batchSeq,
                    startWallMs = startWallMs,
                    endWallMs = nowWallMs,
                    previousQueryEndWallMs = previousEnd,
                    bootCount = bootInt?.toLong()
                )
            } catch (_: RuntimeException) {
                null
            }
            if (result == null) {
                lastImportStatus = "error"
            } else {
                val log = result.importLog
                val logRow = ImportLogRow(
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
                val eventRows = result.events.map { ev ->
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
                }
                try {
                    // SQLite records the actual raw/inserted/deduplicated counts in import_log.
                    val counts = store.insertUsageImportBatch(logRow, eventRows)
                    lastImportStatus =
                        "${log.status} raw=${counts.rawCount} inserted=${counts.insertedCount} dedup=${counts.deduplicatedCount}"
                } catch (_: RuntimeException) {
                    lastImportStatus = "persistFailed"
                }
            }
            deliverStatus(onDone)
        }
    }

    private fun queryLastSuccessfulImportEnd(): Long? {
        val db = store.readableDatabase
        db.rawQuery(
            "SELECT MAX(query_end_wall_ms) FROM ${CollectorSchema.TABLE_IMPORT_LOG} " +
                "WHERE status IN ('success', 'partial') AND query_end_wall_ms > 0",
            null
        ).use { cursor ->
            if (!cursor.moveToFirst() || cursor.isNull(0)) return null
            return cursor.getLong(0).takeIf { it > 0L }
        }
    }

    // -------------------------------------------------------------------------
    // On-demand CSV export via SAF tree URI (no storage permission)
    // -------------------------------------------------------------------------

    fun exportAllCsvToTree(treeUri: Uri, onDone: (CollectorStatusSnapshot) -> Unit) {
        submit {
            lastExportStatus = try {
                performTreeExport(treeUri)
            } catch (_: RuntimeException) {
                "failed"
            } catch (_: Exception) {
                "failed"
            }
            deliverStatus(onDone)
        }
    }

    private fun performTreeExport(treeUri: Uri): String {
        val resolver = appContext.contentResolver
        val treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocumentId)
        val wallMs = System.currentTimeMillis()
        val folderName = "reflect-export-$wallMs"
        val createdFolder = try {
            DocumentsContract.createDocument(
                resolver,
                parentUri,
                DocumentsContract.Document.MIME_TYPE_DIR,
                folderName
            )
        } catch (_: Exception) {
            null
        }
        val folderUri = createdFolder ?: parentUri
        val namePrefix = if (createdFolder != null) "" else "$folderName-"
        val summary = store.exportAllCsv { fileName ->
            val documentUri = try {
                DocumentsContract.createDocument(
                    resolver,
                    folderUri,
                    "text/csv",
                    namePrefix + fileName
                )
            } catch (_: Exception) {
                null
            } ?: throw IllegalStateException("Could not create export document")
            val output = resolver.openOutputStream(documentUri)
                ?: throw IllegalStateException("Could not open export document")
            OutputStreamWriter(output, Charsets.UTF_8)
        }
        return "ok files=${summary.files.size} rows=${summary.totalRowsWritten} parity=${summary.parityVerified}"
    }

    // -------------------------------------------------------------------------
    // Status snapshot
    // -------------------------------------------------------------------------

    private fun deliverStatus(onDone: (CollectorStatusSnapshot) -> Unit) {
        val snapshot = buildSnapshot()
        mainHandler.post {
            try {
                onDone(snapshot)
            } catch (_: RuntimeException) {
                // Status display must never crash Home.
            }
        }
    }

    private fun buildSnapshot(): CollectorStatusSnapshot {
        val usageAccess = UsageImporter.hasUsageAccess(appContext)
        val summary = try {
            store.flush(STATUS_FLUSH_TIMEOUT_MS)
            store.querySummaryCounts()
        } catch (_: RuntimeException) {
            null
        }
        return CollectorStatusSnapshot(
            usageAccessGranted = usageAccess,
            summary = summary,
            lastImportStatus = lastImportStatus,
            lastExportStatus = lastExportStatus
        )
    }

    private fun readBootCount(): Int? = try {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT)
    } catch (_: Exception) {
        null
    }

    private fun longToIntOrNull(value: Long?): Int? {
        if (value == null) return null
        if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) return null
        return value.toInt()
    }

    private fun submit(task: () -> Unit) {
        try {
            executor.execute {
                try {
                    task()
                } catch (_: RuntimeException) {
                    // Background task failures must never crash Home.
                }
            }
        } catch (_: RejectedExecutionException) {
            // Process is shutting down; ignore.
        }
    }

    companion object {
        private const val COLLECTOR_THREAD_NAME = "reflect-collector"
        private const val FIRST_IMPORT_WINDOW_MS = 24L * 60L * 60L * 1000L
        private const val STATUS_FLUSH_TIMEOUT_MS = 2_000L

        @Volatile
        private var instance: CollectorCoordinator? = null

        fun get(context: Context): CollectorCoordinator {
            val existing = instance
            if (existing != null) return existing
            synchronized(this) {
                val current = instance
                if (current != null) return current
                val created = CollectorCoordinator(context)
                instance = created
                return created
            }
        }
    }
}
