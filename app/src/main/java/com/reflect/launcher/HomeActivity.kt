package com.reflect.launcher

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class HomeActivity : Activity() {
    private lateinit var probe: ProbeLog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        probe = ProbeLog(this)
        probe.record("onCreate")
        probe.register()
        showProbeScreen()
    }

    override fun onStart() {
        super.onStart()
        probe.record("onStart")
    }

    override fun onResume() {
        super.onResume()
        probe.record("onResume")
    }

    override fun onPause() {
        probe.record("onPause")
        super.onPause()
    }

    override fun onStop() {
        probe.record("onStop")
        super.onStop()
    }

    override fun onDestroy() {
        probe.record("onDestroy")
        probe.unregister()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        probe.record("onNewIntent")
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        probe.record("onWindowFocusChanged", hasFocus)
    }

    override fun onTopResumedActivityChanged(isTopResumedActivity: Boolean) {
        super.onTopResumedActivityChanged(isTopResumedActivity)
        probe.record("onTopResumedActivityChanged", isTopResumedActivity)
    }

    // Keep both recovery controls available at the root of Home.
    @Deprecated("Home consumes Back")
    override fun onBackPressed() = Unit
}
