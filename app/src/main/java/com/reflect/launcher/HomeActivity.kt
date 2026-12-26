package com.reflect.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

class HomeActivity : Activity() {
    private lateinit var probe: ProbeLog
    private lateinit var screen: LauncherScreen
    private lateinit var coordinator: CollectorCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        coordinator = CollectorCoordinator.get(this)
        probe = ProbeLog(
            activity = this,
            bootCountProvider = { coordinator.cachedBootCount() }
        )
        probe.onBoundaryEvent = { boundary ->
            coordinator.onBoundaryEvent(boundary)
            if (boundary is SessionBoundaryEvent.Entry) screen.startVisit()
        }
        probe.record("onCreate")
        probe.register()
        val launcher = AppLaunch(
            activity = this,
            processRunId = ProbeLog.processRunId,
            onLaunchPersisted = { row -> coordinator.persistLaunchEvent(row) },
            bootCountProvider = { coordinator.cachedBootCount() },
            userSerialProvider = { user -> coordinator.cachedUserSerial(user) }
        )
        screen = LauncherScreen(
            activity = this,
            onSelection = { component, user ->
                launcher.select(component, user, probe.currentSessionId, probe.currentSessionKey)
            },
            onOpenTools = {
                coordinator.refreshStatus { screen.updateCollectorStatus(formatCollectorStatus(it)) }
            },
            onOpenUsageAccessSettings = { openUsageAccessSettings() },
            onImportUsage = { importUsageNow() },
            onImportUsageOverlap1h = { importUsageOverlap1h() },
            onExportCsv = { launchExportTreePicker() }
        )
        screen.show()
    }

    override fun onStart() {
        super.onStart()
        probe.record("onStart")
        coordinator.startCatalogue()
    }

    override fun onResume() {
        super.onResume()
        probe.record("onResume")
        screen.refresh()
        coordinator.refreshStatus { snapshot ->
            screen.updateCollectorStatus(formatCollectorStatus(snapshot))
        }
    }

    override fun onPause() {
        probe.record("onPause")
        screen.pause()
        super.onPause()
    }

    override fun onStop() {
        probe.record("onStop")
        coordinator.stopCatalogue()
        super.onStop()
    }

    override fun onDestroy() {
        probe.record("onDestroy")
        // Unregister while the boundary listener is still attached so any failure gap is persisted.
        probe.unregister()
        probe.onBoundaryEvent = null
        // Process-scoped coordinator stays alive; Activity.onDestroy never awaits termination.
        coordinator.stopCatalogue()
        screen.close()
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

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_EXPORT_TREE) return
        val treeUri = if (resultCode == RESULT_OK) data?.data else null
        if (treeUri == null) {
            screen.updateCollectorStatus("Collector status: export cancelled.")
            return
        }
        screen.updateCollectorStatus("Collector status: exporting CSVs…")
        coordinator.exportAllCsvToTree(treeUri) { snapshot ->
            screen.updateCollectorStatus(formatCollectorStatus(snapshot))
        }
    }

    private fun openUsageAccessSettings() {
        val opened = try {
            startActivity(UsageImporter.createUsageAccessSettingsIntent())
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
        if (opened) return
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Usage access settings unavailable. Use laptop recovery.", Toast.LENGTH_LONG).show()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Usage access settings unavailable. Use laptop recovery.", Toast.LENGTH_LONG).show()
        }
    }

    private fun importUsageNow() {
        screen.updateCollectorStatus("Collector status: importing usage events…")
        coordinator.importUsageNow { snapshot ->
            screen.updateCollectorStatus(formatCollectorStatus(snapshot))
        }
    }

    private fun importUsageOverlap1h() {
        screen.updateCollectorStatus("Collector status: re-importing last 1h usage events…")
        coordinator.importUsageOverlap1h { snapshot ->
            screen.updateCollectorStatus(formatCollectorStatus(snapshot))
        }
    }

    private fun launchExportTreePicker() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                // Local-storage hint only; providers may still ignore it.
                .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                .addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            startActivityForResult(intent, REQUEST_EXPORT_TREE)
        } catch (_: ActivityNotFoundException) {
            screen.updateCollectorStatus("Collector status: export folder picker unavailable.")
        } catch (_: SecurityException) {
            screen.updateCollectorStatus("Collector status: export folder picker unavailable.")
        }
    }

    // Back closes tools and always leaves Home accessible.
    @Deprecated("Home consumes Back")
    override fun onBackPressed() = screen.closeTools()

    private companion object {
        const val REQUEST_EXPORT_TREE = 4103
    }
}
