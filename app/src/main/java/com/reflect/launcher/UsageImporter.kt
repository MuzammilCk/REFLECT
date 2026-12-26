package com.reflect.launcher

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import java.util.TimeZone

/**
 * On-demand Android adapter for Usage Access checks and `UsageEvents` import.
 *
 * Wave 2 integration requirements:
 * - Add exact permission line to `app/src/main/AndroidManifest.xml`:
 *   `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" />`
 * - Call [importRange] strictly off the UI thread (e.g., dedicated background executor).
 * - Persist returned rows via `CollectorStore` and update `importLog` counts using
 *   `UsageImportLogic.ImportLogRecord.withPersistenceCounts(inserted, deduplicated)`.
 *
 * Privacy and lifecycle guarantees:
 * - Uses `context.applicationContext` only; never retains an `Activity` reference.
 * - Zero background polling, `WorkManager`, `JobScheduler`, `AlarmManager`, or services.
 * - Zero Logcat logging of package names, event contents, or raw exception messages.
 *
 * Device caveat: `UsageStatsManager` retention window and `AppOpsManager` behavior on
 * Realme UI (RMX2189, Android 11 / API 30) remain unverified until Build 003/004 C12 testing.
 */
internal object UsageImporter {
    private const val GAP_PARTIAL_ITERATION_INTERRUPTED = "partialRead:iterationInterrupted"
    private const val GAP_MISSING_USAGE_STATS_SERVICE = "serviceUnavailable:usageStatsManagerNull"
    private const val GAP_NULL_USAGE_EVENTS = "serviceUnavailable:queryEventsReturnedNull"

    /**
     * Checks whether Usage Access is currently granted without crashing or showing dialogs.
     * Uses `AppOpsManager.unsafeCheckOpNoThrow` (API 29+; module minSdk is 30).
     */
    fun hasUsageAccess(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName
            )
            when (mode) {
                AppOpsManager.MODE_ALLOWED -> true
                AppOpsManager.MODE_DEFAULT ->
                    appContext.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                        PackageManager.PERMISSION_GRANTED
                else -> false
            }
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }

    /**
     * Returns an Intent to open the system Usage Access Settings screen.
     * Callers should guard `startActivity` against `ActivityNotFoundException` or
     * `SecurityException` and fall back to `Intent(Settings.ACTION_SETTINGS)` if needed.
     */
    fun createUsageAccessSettingsIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    /**
     * Executes a single on-demand `UsageStatsManager.queryEvents(startWallMs, endWallMs)` import.
     * MUST be called off the UI thread.
     */
    fun importRange(
        context: Context,
        processRunId: String,
        batchSeq: Long,
        startWallMs: Long,
        endWallMs: Long,
        previousQueryEndWallMs: Long? = null,
        bootCount: Long? = null
    ): UsageImportLogic.UsageImportResult {
        val mainLooper = Looper.getMainLooper()
        check(mainLooper == null || Looper.myLooper() != mainLooper) {
            "UsageImporter.importRange must be called off the UI thread"
        }

        val appContext = context.applicationContext ?: context
        val attemptWallMs = System.currentTimeMillis()
        val attemptElapsedRealtimeMs = SystemClock.elapsedRealtime()
        val timeZone = TimeZone.getDefault()
        val timezoneId = timeZone.id
        val utcOffsetMs = timeZone.getOffset(attemptWallMs)

        if (endWallMs < startWallMs) {
            return UsageImportLogic.failedResult(
                processRunId = processRunId,
                batchSeq = batchSeq,
                queryStartWallMs = startWallMs,
                queryEndWallMs = endWallMs,
                attemptWallMs = attemptWallMs,
                attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
                timezoneId = timezoneId,
                utcOffsetMs = utcOffsetMs,
                bootCount = bootCount,
                failureCategory = UsageImportLogic.FAILURE_INVALID_RANGE,
                previousQueryEndWallMs = previousQueryEndWallMs
            )
        }

        if (!hasUsageAccess(appContext)) {
            return UsageImportLogic.permissionDeniedResult(
                processRunId = processRunId,
                batchSeq = batchSeq,
                queryStartWallMs = startWallMs,
                queryEndWallMs = endWallMs,
                attemptWallMs = attemptWallMs,
                attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
                timezoneId = timezoneId,
                utcOffsetMs = utcOffsetMs,
                bootCount = bootCount,
                previousQueryEndWallMs = previousQueryEndWallMs
            )
        }

        val usageStatsManager =
            appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return UsageImportLogic.failedResult(
                    processRunId = processRunId,
                    batchSeq = batchSeq,
                    queryStartWallMs = startWallMs,
                    queryEndWallMs = endWallMs,
                    attemptWallMs = attemptWallMs,
                    attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
                    timezoneId = timezoneId,
                    utcOffsetMs = utcOffsetMs,
                    bootCount = bootCount,
                    failureCategory = UsageImportLogic.FAILURE_SERVICE_UNAVAILABLE,
                    previousQueryEndWallMs = previousQueryEndWallMs,
                    extraGapNotes = listOf(GAP_MISSING_USAGE_STATS_SERVICE)
                )

        val rawEvents = mutableListOf<UsageImportLogic.RawUsageEvent>()
        var interruptedFailureCategory: String? = null
        try {
            val usageEvents = usageStatsManager.queryEvents(startWallMs, endWallMs)
                ?: return UsageImportLogic.failedResult(
                    processRunId = processRunId,
                    batchSeq = batchSeq,
                    queryStartWallMs = startWallMs,
                    queryEndWallMs = endWallMs,
                    attemptWallMs = attemptWallMs,
                    attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
                    timezoneId = timezoneId,
                    utcOffsetMs = utcOffsetMs,
                    bootCount = bootCount,
                    failureCategory = UsageImportLogic.FAILURE_SERVICE_UNAVAILABLE,
                    previousQueryEndWallMs = previousQueryEndWallMs,
                    extraGapNotes = listOf(GAP_NULL_USAGE_EVENTS)
                )

            val reusableEvent = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                if (!usageEvents.getNextEvent(reusableEvent)) {
                    interruptedFailureCategory = UsageImportLogic.FAILURE_QUERY_FAILED
                    break
                }
                val pkg = reusableEvent.packageName
                if (pkg.isNullOrBlank()) {
                    interruptedFailureCategory = UsageImportLogic.FAILURE_QUERY_FAILED
                    continue
                }
                rawEvents.add(
                    UsageImportLogic.RawUsageEvent(
                        eventWallMs = reusableEvent.timeStamp,
                        eventType = reusableEvent.eventType,
                        packageName = pkg,
                        className = reusableEvent.className
                    )
                )
            }
        } catch (_: SecurityException) {
            interruptedFailureCategory = UsageImportLogic.FAILURE_SECURITY_EXCEPTION
        } catch (_: RuntimeException) {
            interruptedFailureCategory = UsageImportLogic.FAILURE_QUERY_FAILED
        }

        if (interruptedFailureCategory != null) {
            if (rawEvents.isEmpty()) {
                return UsageImportLogic.failedResult(
                    processRunId = processRunId,
                    batchSeq = batchSeq,
                    queryStartWallMs = startWallMs,
                    queryEndWallMs = endWallMs,
                    attemptWallMs = attemptWallMs,
                    attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
                    timezoneId = timezoneId,
                    utcOffsetMs = utcOffsetMs,
                    bootCount = bootCount,
                    failureCategory = interruptedFailureCategory,
                    previousQueryEndWallMs = previousQueryEndWallMs
                )
            }
            return UsageImportLogic.buildImportBatch(
                processRunId = processRunId,
                batchSeq = batchSeq,
                queryStartWallMs = startWallMs,
                queryEndWallMs = endWallMs,
                attemptWallMs = attemptWallMs,
                attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
                timezoneId = timezoneId,
                utcOffsetMs = utcOffsetMs,
                bootCount = bootCount,
                rawEvents = rawEvents,
                previousQueryEndWallMs = previousQueryEndWallMs,
                statusOverride = UsageImportLogic.STATUS_PARTIAL,
                failureCategory = interruptedFailureCategory,
                extraGapNotes = listOf(GAP_PARTIAL_ITERATION_INTERRUPTED)
            )
        }

        return UsageImportLogic.buildImportBatch(
            processRunId = processRunId,
            batchSeq = batchSeq,
            queryStartWallMs = startWallMs,
            queryEndWallMs = endWallMs,
            attemptWallMs = attemptWallMs,
            attemptElapsedRealtimeMs = attemptElapsedRealtimeMs,
            timezoneId = timezoneId,
            utcOffsetMs = utcOffsetMs,
            bootCount = bootCount,
            rawEvents = rawEvents,
            previousQueryEndWallMs = previousQueryEndWallMs
        )
    }
}
