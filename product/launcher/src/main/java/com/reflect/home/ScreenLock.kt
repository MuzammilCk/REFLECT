package com.reflect.home

import android.app.KeyguardManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

// No action on activation, broadcasts, intents, unlock or resume.
class LockAdmin : DeviceAdminReceiver()

private val HomeActivity.admin get() = ComponentName(this,LockAdmin::class.java)
private val HomeActivity.policy get() = getSystemService(DevicePolicyManager::class.java)
private fun HomeActivity.credentialReady():Boolean =
    getSystemService(KeyguardManager::class.java)?.let { it.isDeviceSecure && !it.isDeviceLocked } == true

internal fun HomeActivity.screenLockOptions() {
    val active = runCatching { policy?.isAdminActive(admin) }.getOrNull()
    panel("Screen lock") {
        val connected = AccessibilityLock.connected
        note(if (connected) "Lock service connected. Double-tap the clock or use Lock screen now. Android decides whether fingerprint unlock is available."
            else "Clock locking is off. To use it, enable REFLECT lock only in Android Accessibility settings. Check double-tap wake first.")
        note("Accessibility is powerful. This optional service only requests the system lock action. It requests no screen content, events, screenshots or key access.")
        if (connected) option("Lock screen now",true) { requestScreenLock() }
        option("Android accessibility settings") { external(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        note("Separate device admin lock requires a PIN, pattern or password after locking. Deactivate admin before uninstalling.")
        if (active == true) {
            option("Lock with device admin") { requestScreenLock(useAdmin = true) }
            option("Deactivate screen lock") {
                runCatching { requireNotNull(policy).removeActiveAdmin(admin) }
                    .onSuccess { message("Removal requested. Reopen Screen lock to verify.") }
                    .onFailure { message("Deactivate in Android Security settings.") }
            }
        } else if (active == false && packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)
            && credentialReady()) {
            option("Review device admin in Android",true) {
                external(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .setPackage("com.android.settings")
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,admin)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Allow manual screen locking only. A PIN, pattern or password is required after locking."))
            }
        } else note("Device admin unavailable. A secure device credential and Android device admin support are required.")
        option("Android security settings") { external(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
    }
}

private fun HomeActivity.requestScreenLock(useAdmin:Boolean = false) {
    if (!readyForInput() || revision == null || failed) return
    try {
        val manager = policy
        val available = if (useAdmin) manager?.isAdminActive(admin) == true else AccessibilityLock.connected
        if (!available || !credentialReady()) {
            message("Lock unavailable. Check Screen lock in More.")
            return
        }
        interrupt()
        // Drop any authenticated view before asking Android to lock the device.
        go(Page.HOME)
        // A lost accessibility connection must never silently force a PIN.
        if (useAdmin) requireNotNull(manager).lockNow()
        else if (!AccessibilityLock.lock()) message("System lock unavailable. Check Screen lock in More.")
    } catch (_:RuntimeException) {
        message("Lock unavailable. Check Screen lock in More.")
    }
}

// A visible button in More supplies the same action for keyboard and TalkBack.
@Suppress("ClickableViewAccessibility")
internal fun HomeActivity.clockLock(clock:View) {
    val config = ViewConfiguration.get(this)
    val taps = LockTap(config.scaledTouchSlop * 2,ViewConfiguration.getDoubleTapTimeout().toLong())
    clockTaps = taps
    var visit = epoch
    clock.filterTouchesWhenObscured = true
    clock.setOnTouchListener { view,event ->
        if (visit != epoch) {
            taps.cancel()
            visit = epoch
        }
        if (!readyForInput() || !surfaceFocused() || !view.isShown || shape || panel != null ||
            page != Page.HOME || event.pointerCount != 1 ||
            event.flags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED != 0) {
            taps.cancel()
        } else when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> taps.down(event.eventTime,event.x,event.y)
            MotionEvent.ACTION_MOVE -> taps.move(event.x,event.y)
            MotionEvent.ACTION_UP -> if (taps.up(event.eventTime,event.x,event.y)) requestScreenLock()
            else -> taps.cancel()
        }
        true
    }
}
