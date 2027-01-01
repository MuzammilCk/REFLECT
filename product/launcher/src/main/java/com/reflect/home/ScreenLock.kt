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
        note("Double-tap the clock or use Lock screen now. After locking, enter your PIN, pattern or password. Verify double-tap wake first.")
        note("Optional device admin access permits only locking. Deactivate before uninstalling. You can also use Android Settings → Security → Device admin apps.")
        if (active == true) {
            option("Lock screen now",true) { requestScreenLock() }
            option("Deactivate screen lock") {
                runCatching { requireNotNull(policy).removeActiveAdmin(admin) }
                    .onSuccess { message("Removal requested. Reopen Screen lock to verify.") }
                    .onFailure { message("Deactivate in Android Security settings.") }
            }
        } else if (active == false && packageManager.hasSystemFeature(PackageManager.FEATURE_DEVICE_ADMIN)
            && credentialReady()) {
            option("Review activation in Android",true) {
                external(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .setPackage("com.android.settings")
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,admin)
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "Allow manual screen locking only. A PIN, pattern or password is required after locking."))
            }
        } else note("Screen lock unavailable. A secure device credential and Android device admin support are required.")
        option("Android security settings") { external(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
    }
}

private fun HomeActivity.requestScreenLock() {
    if (!readyForInput() || revision == null || failed) return
    try {
        val manager = policy
        if (manager == null || !manager.isAdminActive(admin) || !credentialReady()) {
            message("Lock unavailable. Check Screen lock in More.")
            return
        }
        interrupt()
        // Drop any authenticated view before asking Android to lock the device.
        go(Page.HOME)
        manager.lockNow()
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
        if (!readyForInput() || !hasWindowFocus() || !view.isShown || shape || panel != null ||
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
