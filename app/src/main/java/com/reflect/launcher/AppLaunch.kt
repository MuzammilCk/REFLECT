package com.reflect.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import java.lang.ref.WeakReference
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicLong

// One instance per Activity. Holds only a WeakReference so it never retains an Activity past teardown.
internal class AppLaunch(
    activity: Activity,
    private val processRunId: String = ProbeLog.processRunId,
    private val onLaunchPersisted: ((LaunchEventRow) -> Unit)? = null
) {
    private val activityRef = WeakReference(activity)

    // Most recent selection pair, main thread only (select() runs synchronously on the main thread).
    private var pendingTap: SelectionRecord? = null
    private var pendingComponent: ComponentName? = null
    private var pendingSessionKey: String? = null

    private val dispatcher = SelectionDispatcher(
        nextSelectionId = lastSelectionId::incrementAndGet,
        pidProvider = Process::myPid,
        clock = SelectionClock(
            wallMs = System::currentTimeMillis,
            elapsedRealtimeMs = SystemClock::elapsedRealtime
        ),
        log = { record ->
            // Keep the existing non-sensitive diagnostic wording unchanged.
            Log.i(LOG_TAG, record.formatLogLine())
            handleSelectionRecord(record)
        }
    )

    // Main-thread entry point for an explicit app-row activation only.
    fun select(
        component: ComponentName,
        user: UserHandle,
        sessionId: Long?,
        sessionKey: String? = null
    ) {
        val activity = activityRef.get()
        val target = LaunchTarget(
            componentRef = component.flattenToString(),
            userSerial = readUserSerial(activity, user)
        )
        pendingComponent = component
        pendingSessionKey = sessionKey
        val outcome = dispatcher.select(target, sessionId) {
            performLaunch(activity, component, user)
        }
        if (outcome is LaunchRequestResult.Failed) {
            showFailureFeedback(activity, outcome.category)
        }
        pendingComponent = null
        pendingSessionKey = null
        pendingTap = null
    }

    private fun handleSelectionRecord(record: SelectionRecord) {
        when (record.event) {
            SelectionRecord.EVENT_APP_TAP -> {
                pendingTap = record
            }
            SelectionRecord.EVENT_LAUNCH_RESULT -> {
                val tap = pendingTap
                pendingTap = null
                if (tap == null || tap.selectionId != record.selectionId) return
                val row = buildLaunchEventRow(tap, record) ?: return
                val listener = onLaunchPersisted ?: return
                try {
                    // Zero disk I/O here: the coordinator hands off to its background writer.
                    listener(row)
                } catch (_: RuntimeException) {
                    // Persistence handoff must never crash Home or block recovery.
                }
            }
        }
    }

    private fun buildLaunchEventRow(
        tap: SelectionRecord,
        result: SelectionRecord
    ): LaunchEventRow? {
        val component = pendingComponent ?: return null
        val packageName = try {
            component.packageName
        } catch (_: RuntimeException) {
            ""
        }
        if (packageName.isBlank()) return null
        val className = try {
            component.className ?: ""
        } catch (_: RuntimeException) {
            ""
        }
        val userSerial = tap.userSerial?.takeIf { it >= 0L }
        val activity = activityRef.get()
        val wallMs = result.wallMs
        val timezone = TimeZone.getDefault()
        val launchResult: String
        val failureCategory: String?
        when (val outcome = result.result) {
            LaunchRequestResult.Requested -> {
                launchResult = "requested"
                failureCategory = null
            }
            is LaunchRequestResult.Failed -> {
                launchResult = "failed"
                failureCategory = outcome.category.logValue
            }
            null -> {
                launchResult = "failed"
                failureCategory = LaunchFailureCategory.REQUEST_FAILED.logValue
            }
        }
        return LaunchEventRow(
            selectionId = CollectorSchema.formatSelectionId(processRunId, tap.selectionId),
            processRunId = processRunId,
            selectionSeq = tap.selectionId,
            // Nullable by design so orphan taps are always preserved.
            sessionId = pendingSessionKey,
            tapWallMs = tap.wallMs,
            tapElapsedRealtimeMs = tap.elapsedRealtimeMs,
            resultWallMs = result.wallMs,
            resultElapsedRealtimeMs = result.elapsedRealtimeMs,
            appId = CatalogueLogic.buildAppId(packageName, className, userSerial),
            packageName = packageName,
            className = className,
            userSerial = userSerial,
            // requested only means the request was accepted; it is not proof of render.
            launchResult = launchResult,
            failureCategory = failureCategory,
            timezoneId = timezone.id,
            utcOffsetMs = timezone.getOffset(wallMs),
            bootCount = readBootCount(activity)
        )
    }

    private fun readBootCount(activity: Activity?): Int? {
        if (activity == null || activity.isDestroyed) return null
        return try {
            Settings.Global.getInt(activity.contentResolver, Settings.Global.BOOT_COUNT)
        } catch (_: Exception) {
            null
        }
    }

    private fun performLaunch(
        activity: Activity?,
        component: ComponentName,
        user: UserHandle
    ): LaunchRequestResult {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return LaunchRequestResult.Failed(LaunchFailureCategory.SERVICE_UNAVAILABLE)
        }
        val launcherApps = try {
            activity.getSystemService(LauncherApps::class.java)
        } catch (_: RuntimeException) {
            null
        } ?: return LaunchRequestResult.Failed(LaunchFailureCategory.SERVICE_UNAVAILABLE)

        return try {
            launcherApps.startMainActivity(component, user, null, null)
            // Normal return indicates only that the request was accepted; not proof of rendering.
            LaunchRequestResult.Requested
        } catch (_: ActivityNotFoundException) {
            LaunchRequestResult.Failed(LaunchFailureCategory.TARGET_NOT_FOUND)
        } catch (_: SecurityException) {
            LaunchRequestResult.Failed(LaunchFailureCategory.ACCESS_DENIED)
        } catch (_: IllegalArgumentException) {
            LaunchRequestResult.Failed(LaunchFailureCategory.INVALID_TARGET)
        } catch (_: IllegalStateException) {
            LaunchRequestResult.Failed(LaunchFailureCategory.SERVICE_UNAVAILABLE)
        } catch (_: RuntimeException) {
            LaunchRequestResult.Failed(LaunchFailureCategory.REQUEST_FAILED)
        }
    }

    private fun readUserSerial(activity: Activity?, user: UserHandle): Long? {
        if (activity == null || activity.isDestroyed) return null
        return try {
            activity.getSystemService(UserManager::class.java)
                ?.getSerialNumberForUser(user)
                ?.takeIf { it >= 0L }
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun showFailureFeedback(activity: Activity?, category: LaunchFailureCategory) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        val message = when (category) {
            LaunchFailureCategory.TARGET_NOT_FOUND -> "App is no longer available."
            LaunchFailureCategory.ACCESS_DENIED -> "App could not be opened."
            LaunchFailureCategory.INVALID_TARGET -> "App selection is no longer valid."
            LaunchFailureCategory.SERVICE_UNAVAILABLE -> "Launcher service unavailable. Try again or use Settings."
            LaunchFailureCategory.REQUEST_FAILED -> "Could not request app launch."
        }
        try {
            Toast.makeText(activity, message, Toast.LENGTH_SHORT).show()
        } catch (_: RuntimeException) {
            // Feedback must never crash Home or block recovery.
        }
    }

    private companion object {
        const val LOG_TAG = "ReflectHome"
        // Process-local monotonic counter; restarts at 1 after process restart.
        val lastSelectionId = AtomicLong(0L)
    }
}
