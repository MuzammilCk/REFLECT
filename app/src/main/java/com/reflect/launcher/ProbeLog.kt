package com.reflect.launcher

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.util.Log

internal class ProbeLog(private val activity: Activity) {
    // One logger per Activity, constructed on the main thread. IDs restart per process.
    private val instanceId = ++lastInstanceId
    private var registered = false

    // Read-only current eligible opportunity ID for later Activity wiring. Main thread only.
    val currentSessionId: Long? get() = HomeSession.currentSessionId

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON -> record("SCREEN_ON")
                Intent.ACTION_SCREEN_OFF -> record("SCREEN_OFF")
                Intent.ACTION_USER_PRESENT -> record("USER_PRESENT")
            }
        }
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                activity.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                activity.registerReceiver(receiver, filter)
            }
            registered = true
        } catch (_: RuntimeException) {
            record("receiverRegistrationFailed")
        }
    }

    fun unregister() {
        if (!registered) return
        try {
            activity.unregisterReceiver(receiver)
        } catch (_: RuntimeException) {
            record("receiverUnregistrationFailed")
        } finally {
            registered = false
        }
    }

    fun record(event: String, value: Boolean? = null) {
        val wallMs = System.currentTimeMillis()
        val elapsedMs = SystemClock.elapsedRealtime()
        val focusBool = snapshotBool { activity.hasWindowFocus() }
        val interactiveBool = snapshotBool { activity.getSystemService(PowerManager::class.java)?.isInteractive }
        val keyguardLockedBool = snapshotBool { activity.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked }
        val deviceLockedBool = snapshotBool { activity.getSystemService(KeyguardManager::class.java)?.isDeviceLocked }
        val focus = focusBool?.toString() ?: "unknown"
        val interactive = interactiveBool?.toString() ?: "unknown"
        val keyguardLocked = keyguardLockedBool?.toString() ?: "unknown"
        val deviceLocked = deviceLockedBool?.toString() ?: "unknown"
        val argument = if (value == null) "" else " value=$value"
        Log.i(
            "ReflectHome",
            "wallMs=$wallMs elapsedRealtimeMs=$elapsedMs pid=${Process.myPid()} " +
                "instanceId=$instanceId event=$event$argument windowFocus=$focus " +
                "interactive=$interactive keyguardLocked=$keyguardLocked deviceLocked=$deviceLocked"
        )

        // Feed one observation per event to the session state machine.
        val obs = HomeSession.Observation(
            event = event,
            value = value,
            wallMs = wallMs,
            elapsedRealtimeMs = elapsedMs,
            pid = Process.myPid(),
            instanceId = instanceId,
            windowFocus = focusBool,
            interactive = interactiveBool,
            keyguardLocked = keyguardLockedBool,
            deviceLocked = deviceLockedBool
        )
        val transition = HomeSession.observe(obs)
        transition?.let { emitSessionDiagnostic(it, wallMs, elapsedMs) }
    }

    private fun emitSessionDiagnostic(transition: HomeSession.Transition, wallMs: Long, elapsedMs: Long) {
        when (transition.reason) {
            "homeEntry" -> {
                Log.i(
                    "ReflectHome",
                    "event=homeEntry sessionId=${transition.sessionId} pid=${Process.myPid()} " +
                        "wallMs=$wallMs elapsedRealtimeMs=$elapsedMs"
                )
            }
            "lock" -> {
                Log.i(
                    "ReflectHome",
                    "event=homeExit sessionId=${transition.sessionId} pid=${Process.myPid()} " +
                        "wallMs=$wallMs elapsedRealtimeMs=$elapsedMs reason=lock"
                )
            }
            else -> Unit
        }
    }

    private inline fun snapshotBool(read: () -> Boolean?): Boolean? = try {
        read()
    } catch (_: RuntimeException) {
        null
    }

    private companion object {
        var lastInstanceId = 0
    }
}
