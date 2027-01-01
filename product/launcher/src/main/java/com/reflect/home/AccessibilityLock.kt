package com.reflect.home

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

// Same process, main thread only. No intent or broadcast triggers this action.
class AccessibilityLock : AccessibilityService() {
    companion object {
        private val connection = LockConnection<AccessibilityLock>()
        internal val connected get() = connection.connected
        internal fun lock() = connection.request { it.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connection.attach(this)
    }

    override fun onUnbind(intent:Intent?):Boolean {
        connection.detach(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        connection.detach(this)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event:AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit
}
