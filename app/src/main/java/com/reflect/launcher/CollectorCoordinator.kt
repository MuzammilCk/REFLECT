package com.reflect.launcher

import android.content.Context
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.DocumentsContract
import android.provider.Settings
import java.io.OutputStreamWriter
import java.util.concurrent.ConcurrentHashMap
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
 * - Caches `bootCount` and `UserHandle -> serial` off the UI thread so `ProbeLog` and
 *   `AppLaunch` perform zero synchronous `Settings` / `UserManager` IPC on the UI thread (V09).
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
    private val userSerialCache = ConcurrentHashMap<UserHandle, Long>()

    @Volatile private var cachedBootCountValue: Int? = null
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
        },
        bootCountProvider = { cachedBootCount() }
    )

    init {
        submit { refreshDeviceCaches() }
    }

    fun attachProbe(probe: ProbeLog) {
        probe.onBoundaryEvent = { event -> onBoundaryEvent(event) }
    }

    // Non-blocking background-cached reads for UI-thread callers (V09).
    fun cachedBootCount(): Int? = cachedBootCountValue

    fun cachedUserSerial(user: UserHandle): Long? = userSerialCache[user]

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
        submit { refreshDeviceCaches() }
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
        // Drain prior queued writes so the context query and catalogue history are current
        // and the entry insert runs before any later exit update on the store writer.
        store.flush()
        val usageAccessGranted = UsageImporter.hasUsageAccess(appContext)
        val importAvailable = try {
            store.hasSuccessfulOrPartialImport()
        } catch (_: RuntimeException) {
            false
        }
        val policy = UsageImportLogic.ExclusionPolicy()
        val resolved = resolveEntryContextAndCatalogue(
            entryWallMs = event.wallMs,
            usageAccessGranted = usageAccessGranted,
            importAvailable = importAvailable,
            policy = policy
        )
        val row = HomeSessionRow(
            sessionId = event.sessionKey,
            processRunId = event.processRunId,
            sessionSeq = event.sessionSeq,
            entryWallMs = event.wallMs,
            entryElapsedRealtimeMs = event.elapsedRealtimeMs,
            gapFlag = resolved.gapFlagToMerge,
            timezoneId = event.timezoneId,
            utcOffsetMs = event.utcOffsetMs,
            bootCount = event.bootCount,
            prevAppId = resolved.context.prevAppId,
            prevAppPackage = resolved.context.prevAppPackage,
            prevAppClass = resolved.context.prevAppClass,
            prevAppEventWallMs = resolved.context.prevAppEventWallMs,
            prevAppAgeMs = resolved.context.prevAppAgeMs,
            contextStatus = resolved.context.contextStatus,
            exclusionPolicyVersion = resolved.context.exclusionPolicyVersion,
            catalogueSeq = resolved.catalogueSeq,
            entryInstanceId = event.entryInstanceId
        )
        store.enqueueSessionEntry(row)
    }

    private fun resolveEntryContextAndCatalogue(
        entryWallMs: Long,
        usageAccessGranted: Boolean,
        importAvailable: Boolean,
        policy: UsageImportLogic.ExclusionPolicy
    ): CollectorCoordinatorLogic.ResolvedSessionContext {
        val catalogueHistory = try {
            store.queryCatalogueHistoryAll().map(CollectorCoordinatorLogic::toCatalogueEntryRecord)
        } catch (_: RuntimeException) {
            emptyList()
        }
        return try {
            val allEvents = if (importAvailable) {
                store.queryAllUsageEventsForContext().map(CollectorCoordinatorLogic::toUsageEventRecord)
            } else {
                emptyList()
            }
            CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
                entryWallMs = entryWallMs,
                allEvents = allEvents,
                usageAccessGranted = usageAccessGranted,
                importAvailable = importAvailable,
                policy = policy,
                catalogueHistory = catalogueHistory
            )
        } catch (_: RuntimeException) {
            // Never invent a previous app on read failure; keep status explicit and preserve
            // entry-bounded catalogue linkage when available.
            val catalogueSeq = CatalogueLogic.reconstructAtWallMsWithStatus(
                history = catalogueHistory,
                atWallMs = entryWallMs
            ).targetSeq
            val fallbackContext = UsageImportLogic.PreviousAppContext(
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
            CollectorCoordinatorLogic.ResolvedSessionContext(
                context = fallbackContext,
                catalogueSeq = catalogueSeq,
                gapFlagToMerge = if (fallbackContext.hasUnverifiedExclusions) {
                    CollectorCoordinatorLogic.GAP_UNVERIFIED_EXCLUSIONS
                } else {
                    null
                }
            )
        }
    }

    /**
     * Reconciles eligible sessions (including stale `'resolved'` sessions with
     * `entry_wall_ms >= importStartWallMs`) after a `success` or `partial` import (V01, V05, V07).
     * Lets store read exceptions propagate so the caller never overwrites valid rows.
     */
    private fun reconcileSessionsAfterImport(importStartWallMs: Long): Int {
        store.flush()
        val usageAccessGranted = UsageImporter.hasUsageAccess(appContext)
        val importAvailable = store.hasSuccessfulOrPartialImport()
        val policy = UsageImportLogic.ExclusionPolicy()
        val allEvents = if (importAvailable) {
            store.queryAllUsageEventsForContext().map(CollectorCoordinatorLogic::toUsageEventRecord)
        } else {
            emptyList()
        }
        val catalogueHistory = store.queryCatalogueHistoryAll()
            .map(CollectorCoordinatorLogic::toCatalogueEntryRecord)
        val sessions = store.querySessionsForContextReconciliation(fromEntryWallMs = importStartWallMs)
        var reconciledCount = 0
        for (session in sessions) {
            if (!CollectorCoordinatorLogic.shouldReconcileSession(session, importStartWallMs)) {
                continue
            }
            val resolved = CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
                entryWallMs = session.entryWallMs,
                allEvents = allEvents,
                usageAccessGranted = usageAccessGranted,
                importAvailable = importAvailable,
                policy = policy,
                catalogueHistory = catalogueHistory
            )
            val update = CollectorCoordinatorLogic.computeSessionContextUpdate(session, resolved)
                ?: continue
            val updated = store.updateSessionContext(
                sessionId = update.sessionId,
                prevAppId = update.prevAppId,
                prevAppPackage = update.prevAppPackage,
                prevAppClass = update.prevAppClass,
                prevAppEventWallMs = update.prevAppEventWallMs,
                prevAppAgeMs = update.prevAppAgeMs,
                contextStatus = update.contextStatus,
                exclusionPolicyVersion = update.exclusionPolicyVersion,
                gapFlagToMerge = update.gapFlagToMerge,
                catalogueSeq = update.catalogueSeq
            )
            if (updated) reconciledCount++
        }
        return reconciledCount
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
        store.queryCatalogueHistoryAll().map(CollectorCoordinatorLogic::toCatalogueEntryRecord)

    private fun loadNextCatalogueSeq(): Long =
        store.querySummaryCounts().lastCatalogueSeq + 1L

    // -------------------------------------------------------------------------
    // On-demand usage import (V01, V04, V05, V07, V10)
    // -------------------------------------------------------------------------

    fun importUsageNow(onDone: (CollectorStatusSnapshot) -> Unit) {
        performImport(CollectorCoordinatorLogic.ImportMode.INCREMENTAL, onDone)
    }

    fun importUsageOverlap1h(onDone: (CollectorStatusSnapshot) -> Unit) {
        performImport(CollectorCoordinatorLogic.ImportMode.OVERLAP_1H, onDone)
    }

    private fun performImport(
        mode: CollectorCoordinatorLogic.ImportMode,
        onDone: (CollectorStatusSnapshot) -> Unit
    ) {
        submit {
            val nowWallMs = System.currentTimeMillis()
            val previousEnd = try {
                // Strictly 'success'-only watermark; partial/failed/denied never advance it (V04).
                store.queryLastCompletedImportEnd()
            } catch (_: RuntimeException) {
                null
            }
            val window = CollectorCoordinatorLogic.computeNextImportWindow(
                lastCompletedEndWallMs = previousEnd,
                nowWallMs = nowWallMs,
                mode = mode
            )
            val batchSeq = importBatchSeq.incrementAndGet()
            val bootInt = readBootCount()
            cachedBootCountValue = bootInt
            val result = try {
                UsageImporter.importRange(
                    context = appContext,
                    processRunId = ProbeLog.processRunId,
                    batchSeq = batchSeq,
                    startWallMs = window.startWallMs,
                    endWallMs = window.endWallMs,
                    previousQueryEndWallMs = window.previousQueryEndWallMs,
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
                    val reconciledSuffix = if (
                        log.status == UsageImportLogic.STATUS_SUCCESS ||
                        log.status == UsageImportLogic.STATUS_PARTIAL
                    ) {
                        val reconciled = try {
                            reconcileSessionsAfterImport(window.startWallMs)
                        } catch (_: RuntimeException) {
                            null
                        }
                        if (reconciled == null) " reconcile=failed" else " reconciled=$reconciled"
                    } else {
                        ""
                    }
                    lastImportStatus =
                        "${log.status} raw=${counts.rawCount} inserted=${counts.insertedCount} dedup=${counts.deduplicatedCount}$reconciledSuffix"
                } catch (_: RuntimeException) {
                    lastImportStatus = "persistFailed"
                }
            }
            deliverStatus(onDone)
        }
    }

    // -------------------------------------------------------------------------
    // On-demand CSV export via SAF tree URI with read-back verification (V08)
    // -------------------------------------------------------------------------

    fun exportAllCsvToTree(treeUri: Uri, onDone: (CollectorStatusSnapshot) -> Unit) {
        submit {
            lastExportStatus = try {
                performTreeExport(treeUri)
            } catch (_: ExportParityException) {
                "failed"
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
        val createdUris = LinkedHashMap<String, Uri>()
        val summary = store.exportAllCsvVerified(
            writerProvider = { fileName ->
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
                createdUris[fileName] = documentUri
                val output = resolver.openOutputStream(documentUri)
                    ?: throw IllegalStateException("Could not open export document")
                OutputStreamWriter(output, Charsets.UTF_8)
            },
            readBackProvider = { fileName ->
                val documentUri = createdUris[fileName]
                    ?: throw ExportParityException("Missing created export URI for $fileName")
                resolver.openInputStream(documentUri)
                    ?: throw ExportParityException("Could not open read-back stream for $fileName")
            }
        )
        return if (summary.parityVerified) {
            "ok files=${summary.files.size} rows=${summary.totalRowsWritten} verified=true"
        } else {
            "failed"
        }
    }

    // -------------------------------------------------------------------------
    // Background caches & status snapshot
    // -------------------------------------------------------------------------

    private fun refreshDeviceCaches() {
        cachedBootCountValue = readBootCount()
        val userManager = try {
            appContext.getSystemService(UserManager::class.java)
        } catch (_: RuntimeException) {
            null
        } ?: return
        val launcherApps = try {
            appContext.getSystemService(LauncherApps::class.java)
        } catch (_: RuntimeException) {
            null
        }
        val profiles = try {
            launcherApps?.profiles
        } catch (_: RuntimeException) {
            null
        }?.takeIf { it.isNotEmpty() } ?: listOf(Process.myUserHandle())
        for (profile in profiles) {
            val serial = try {
                CatalogueLogic.normalizeUserSerial(userManager.getSerialNumberForUser(profile))
            } catch (_: RuntimeException) {
                null
            }
            if (serial != null) {
                userSerialCache[profile] = serial
            } else {
                userSerialCache.remove(profile)
            }
        }
    }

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
        refreshDeviceCaches()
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
