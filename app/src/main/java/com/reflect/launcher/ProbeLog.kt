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
import java.util.TimeZone

internal class ProbeLog(
    private val activity: Activity,
    var onBoundaryEvent: ((SessionBoundaryEvent) -> Unit)? = null,
    private val bootCountProvider: () -> Int? = { null }
) {
    // One logger per Activity, constructed on the main thread. Instance IDs restart per process.
    private val instanceId = ++lastInstanceId
    private var registered = false

    // Read-only current eligible opportunity ID for later Activity wiring. Main thread only.
    val currentSessionId: Long? get() = sessions.currentSessionId(instanceId)

    // Durable process-scoped session key ("$processRunId:$sessionSeq") when eligible.
    val currentSessionKey: String? get() = sessions.currentSessionKey(instanceId)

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
        val pid = Process.myPid()
        val focusBool = snapshotBool { activity.hasWindowFocus() }
        val interactiveBool = snapshotBool { activity.getSystemService(PowerManager::class.java)?.isInteractive }
        val keyguardLockedBool = snapshotBool { activity.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked }
        val deviceLockedBool = snapshotBool { activity.getSystemService(KeyguardManager::class.java)?.isDeviceLocked }
        val configOrDestroy = event == "onStop" || event == "onDestroy"
        val changingConfigurations = configOrDestroy && activity.isChangingConfigurations
        val isFinishing = configOrDestroy && activity.isFinishing
        val timezone = TimeZone.getDefault()
        val timezoneId = timezone.id
        val utcOffsetMs = timezone.getOffset(wallMs)
        val bootCount = readBootCount()
        Log.i(
            "ReflectHome",
            formatRawEventLine(
                wallMs = wallMs,
                elapsedRealtimeMs = elapsedMs,
                pid = pid,
                instanceId = instanceId,
                event = event,
                value = value,
                windowFocus = focusBool,
                interactive = interactiveBool,
                keyguardLocked = keyguardLockedBool,
                deviceLocked = deviceLockedBool,
                changingConfigurations = changingConfigurations,
                isFinishing = isFinishing
            )
        )

        // Feed one observation per event to the session state machine.
        val obs = HomeSession.Observation(
            event = event,
            value = value,
            wallMs = wallMs,
            elapsedRealtimeMs = elapsedMs,
            pid = pid,
            instanceId = instanceId,
            windowFocus = focusBool,
            interactive = interactiveBool,
            keyguardLocked = keyguardLockedBool,
            deviceLocked = deviceLockedBool,
            changingConfigurations = changingConfigurations,
            isFinishing = isFinishing,
            timezoneId = timezoneId,
            utcOffsetMs = utcOffsetMs,
            bootCount = bootCount
        )
        val result = sessions.observeEvent(obs) ?: return
        result.diagnostic?.let { Log.i("ReflectHome", it) }
        val listener = onBoundaryEvent ?: return
        fun deliver(boundary: SessionBoundaryEvent) {
            try {
                // Wave 2 hands off to a background SQLite writer; keep it non-crashing.
                listener(boundary)
            } catch (_: RuntimeException) {
                // Persistence handoff must never crash Home or block recovery.
            }
        }
        result.additionalGap?.let { deliver(it) }
        result.boundaryEvent?.let { deliver(it) }
    }

    // BOOT_COUNT is optional evidence supplied via non-blocking provider; never throws.
    private fun readBootCount(): Int? = try {
        bootCountProvider()
    } catch (_: Exception) {
        null
    }

    private inline fun snapshotBool(read: () -> Boolean?): Boolean? = try {
        read()
    } catch (_: RuntimeException) {
        null
    }

    companion object {
        // One process-wide run ID; generated once per process start with zero disk I/O.
        val processRunId: String = generateProcessRunId()
        private val sessions = HomeSession(processRunId = processRunId)
        private var lastInstanceId = 0
    }
}
