package com.reflect.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.pm.LauncherApps
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.widget.Toast
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicLong

// One instance per Activity. Holds only a WeakReference so it never retains an Activity past teardown.
internal class AppLaunch(activity: Activity) {
    private val activityRef = WeakReference(activity)

    private val dispatcher = SelectionDispatcher(
        nextSelectionId = lastSelectionId::incrementAndGet,
        pidProvider = Process::myPid,
        clock = SelectionClock(
            wallMs = System::currentTimeMillis,
            elapsedRealtimeMs = SystemClock::elapsedRealtime
        ),
        log = { record -> Log.i(LOG_TAG, record.formatLogLine()) }
    )

    // Main-thread entry point for an explicit app-row activation only.
    fun select(component: ComponentName, user: UserHandle, sessionId: Long?) {
        val activity = activityRef.get()
        val target = LaunchTarget(
            componentRef = component.flattenToString(),
            userSerial = readUserSerial(activity, user)
        )
        val outcome = dispatcher.select(target, sessionId) {
            performLaunch(activity, component, user)
        }
        if (outcome is LaunchRequestResult.Failed) {
            showFailureFeedback(activity, outcome.category)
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
