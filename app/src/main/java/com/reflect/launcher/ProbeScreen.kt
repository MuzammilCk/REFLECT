package com.reflect.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

internal fun Activity.showProbeScreen() {
    val spacing = (24 * resources.displayMetrics.density).toInt()
    val panel = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(spacing, spacing, spacing, spacing)
    }

    panel.addView(TextView(this).apply {
        text = "REFLECT Home Probe"
        textSize = 26f
        isAccessibilityHeading = true
    })
    panel.addView(TextView(this).apply {
        text = "Supervised testing only. Restore your stock launcher as the default Home app after each test."
        textSize = 17f
        setPadding(0, spacing / 2, 0, spacing)
    })

    fun addAction(label: String, vararg actions: String) {
        panel.addView(Button(this).apply {
            text = label
            isAllCaps = false
            setSingleLine(false)
            setOnClickListener {
                if (actions.none { openSettings(it) }) {
                    Toast.makeText(context, "Settings unavailable. Use laptop recovery.", Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    addAction("Change default Home app", Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS)
    addAction("Open system Settings", Settings.ACTION_SETTINGS)
    panel.addView(TextView(this).apply {
        text = "In Settings, search for “Home app” or “Default apps”. If Settings won’t open, use the verified ADB recovery route on your laptop."
        textSize = 15f
        setPadding(0, spacing / 2, 0, 0)
    })

    setContentView(ScrollView(this).apply {
        isFillViewport = true
        setOnApplyWindowInsetsListener { view, insets ->
            val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }
        addView(panel)
    })
}

private fun Activity.openSettings(action: String): Boolean = try {
    startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}
