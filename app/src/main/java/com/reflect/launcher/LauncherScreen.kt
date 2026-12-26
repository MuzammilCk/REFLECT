package com.reflect.launcher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

internal data class LauncherRowSortKey(
    val label: String,
    val packageName: String,
    val className: String,
    val profileSerial: Long,
    val profileHash: Int,
)

internal val launcherRowSortOrder: Comparator<LauncherRowSortKey> = compareBy(
    { it.label.lowercase(Locale.ROOT) },
    { it.packageName },
    { it.className },
    { it.profileSerial },
    { it.profileHash },
)

internal fun <T> sortLauncherRows(items: List<T>, key: (T) -> LauncherRowSortKey): List<T> =
    items.sortedWith(compareBy(launcherRowSortOrder, key))

internal fun duplicateLauncherLabels(labels: List<String>): Set<String> =
    labels.groupingBy { it.lowercase(Locale.ROOT) }
        .eachCount()
        .filterValues { it > 1 }
        .keys

internal fun launcherRowText(
    label: String?,
    packageName: String,
    className: String,
    profileLabel: String,
    duplicateLabels: Set<String>,
): String {
    val primary = label ?: packageName
    val showDetail = label == null || label.lowercase(Locale.ROOT) in duplicateLabels
    return if (showDetail) {
        "$primary\n$packageName/$className · $profileLabel"
    } else {
        primary
    }
}

// One token per foreground refresh, shared by the loader and its bound rows.
internal class LauncherLoad {
    @Volatile
    var valid = true
        private set

    fun invalidate() { valid = false }

    // Check and deliver on the main thread, serialized with pause/refresh/close.
    fun deliver(action: () -> Unit) {
        if (valid) action()
    }
}

internal class LauncherScreen(
    private val activity: Activity,
    private val onSelection: (ComponentName, UserHandle) -> Unit,
    private val onOpenTools: () -> Unit = {},
    private val onOpenUsageAccessSettings: () -> Unit = {},
    private val onImportUsage: () -> Unit = {},
    private val onImportUsageOverlap1h: () -> Unit = {},
    private val onExportCsv: () -> Unit = {},
) {
    private data class ProfileInfo(
        val label: String,
        val serial: Long,
        val hash: Int,
    )

    private data class Entry(
        val displayLabel: String?,
        val component: ComponentName,
        val user: UserHandle,
        val sortKey: LauncherRowSortKey,
        val profileLabel: String,
    )

    private data class LoadResult(
        val entries: List<Entry>,
        val errorMessage: String?,
        val limitations: List<String>,
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val appContext: Context = activity.applicationContext

    private val workerLock = Any()
    private var workerThread: Thread? = null
    private var pending: LauncherLoad? = null
    private var current: LauncherLoad? = null
    private var closed = false

    private lateinit var scroll: ScrollView
    private lateinit var tools: LinearLayout
    private lateinit var apps: LinearLayout
    private lateinit var toggle: Button

    // Invoked only by a confirmed Home entry. Refresh and focus changes do not
    // move the list underneath a user who is still in the same visit.
    fun startVisit() {
        if (closed || !contentInstalled) return
        closeTools()
        scroll.scrollTo(0, 0)
    }

    fun closeTools() {
        if (closed || !contentInstalled || tools.visibility == View.GONE) return
        tools.visibility = View.GONE
        apps.visibility = View.VISIBLE
        toggle.text = "Tools"
        scroll.scrollTo(0, 0)
    }

    private var contentInstalled = false
    private var statusView: TextView? = null
    private var collectorStatusView: TextView? = null
    private var limitationsView: TextView? = null
    private var listContainer: LinearLayout? = null
    private val rowButtons = ArrayList<Button>()
    private var displayed: LoadResult? = null

    fun show() {
        if (closed || contentInstalled) return
        contentInstalled = true
        activity.setContentView(buildContentView())
        render()
    }

    fun refresh() {
        if (closed) return
        pause()
        statusView?.text = "Loading apps…"
        val load = LauncherLoad()
        current = load
        synchronized(workerLock) {
            pending = load
            if (workerThread == null) {
                val thread = Thread({ workerLoop() }, "reflect-app-list")
                thread.isDaemon = true
                workerThread = thread
                thread.start()
            }
        }
    }

    fun pause() {
        current?.invalidate()
        current = null
        synchronized(workerLock) { pending = null }
        mainHandler.removeCallbacksAndMessages(null)
        for (button in rowButtons) button.isEnabled = false
        displayed = null
    }

    fun close() {
        if (closed) return
        closed = true
        pause()
        for (button in rowButtons) button.setOnClickListener(null)
        rowButtons.clear()
        listContainer?.removeAllViews()
        listContainer = null
        statusView = null
        collectorStatusView = null
        limitationsView = null
    }

    // Non-sensitive collector status text (counts/versions/permission/result only).
    fun updateCollectorStatus(text: String) {
        mainHandler.post {
            if (closed) return@post
            collectorStatusView?.text = text
        }
    }

    private fun workerLoop() {
        while (true) {
            val load = synchronized(workerLock) {
                val next = pending
                if (next == null) {
                    workerThread = null
                    return
                }
                pending = null
                next
            }
            val result = try {
                loadEntries(load)
            } catch (_: RuntimeException) {
                LoadResult(emptyList(), LOAD_FAILED, emptyList())
            }
            if (load.valid) {
                mainHandler.post {
                    load.deliver {
                        displayed = result
                        render()
                    }
                }
            }
        }
    }

    private fun loadEntries(load: LauncherLoad): LoadResult {
        val limitations = ArrayList<String>()
        val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            ?: return LoadResult(emptyList(), LOAD_FAILED, emptyList())
        val userManager = appContext.getSystemService(Context.USER_SERVICE) as? UserManager
        val profileCache = HashMap<UserHandle, ProfileInfo>()

        fun profileInfo(user: UserHandle): ProfileInfo = profileCache.getOrPut(user) {
            val serial = try {
                userManager?.getSerialNumberForUser(user)
            } catch (_: RuntimeException) {
                null
            }?.takeIf { it >= 0L }
            val hash = user.hashCode()
            ProfileInfo(
                label = if (serial != null) "Profile $serial" else "Profile $hash",
                serial = serial ?: -1L,
                hash = hash,
            )
        }

        val reportedProfiles: List<UserHandle>? = try {
            launcherApps.getProfiles().toList()
        } catch (_: RuntimeException) {
            limitations.add("Profiles could not be listed; showing this user only.")
            null
        }
        val profiles = when {
            reportedProfiles == null -> listOf(Process.myUserHandle())
            reportedProfiles.isEmpty() -> {
                limitations.add("No profiles were reported; showing this user only.")
                listOf(Process.myUserHandle())
            }
            else -> reportedProfiles
        }

        val entries = ArrayList<Entry>()
        var failedProfiles = 0
        var missingLabels = 0
        var skippedEntries = 0

        for (profile in profiles) {
            if (!load.valid) return LoadResult(emptyList(), null, emptyList())
            val activities: List<LauncherActivityInfo> = try {
                launcherApps.getActivityList(null, profile)
            } catch (_: RuntimeException) {
                failedProfiles += 1
                limitations.add("Could not read apps for ${profileInfo(profile).label}.")
                continue
            }
            for (activityInfo in activities) {
                if (!load.valid) return LoadResult(emptyList(), null, emptyList())
                val component: ComponentName? = try {
                    activityInfo.componentName
                } catch (_: RuntimeException) {
                    null
                }
                if (component == null) {
                    skippedEntries += 1
                    continue
                }
                val user: UserHandle = try {
                    activityInfo.user ?: profile
                } catch (_: RuntimeException) {
                    profile
                }
                val rawLabel: String? = try {
                    activityInfo.label?.toString()
                } catch (_: RuntimeException) {
                    null
                }
                val label = rawLabel?.trim()?.takeIf { it.isNotEmpty() }
                if (label == null) missingLabels += 1
                val info = profileInfo(user)
                entries.add(
                    Entry(
                        displayLabel = label,
                        component = component,
                        user = user,
                        sortKey = LauncherRowSortKey(
                            label = label ?: component.packageName,
                            packageName = component.packageName,
                            className = component.className,
                            profileSerial = info.serial,
                            profileHash = info.hash,
                        ),
                        profileLabel = info.label,
                    )
                )
            }
        }

        if (skippedEntries > 0) {
            limitations.add(
                if (skippedEntries == 1) {
                    "1 app entry could not be read."
                } else {
                    "$skippedEntries app entries could not be read."
                }
            )
        }
        if (missingLabels > 0) {
            limitations.add(
                if (missingLabels == 1) {
                    "1 app label could not be loaded; package names are shown instead."
                } else {
                    "$missingLabels app labels could not be loaded; package names are shown instead."
                }
            )
        }
        if (failedProfiles > 0 && failedProfiles == profiles.size) {
            return LoadResult(emptyList(), LOAD_FAILED, limitations)
        }

        val sorted = sortLauncherRows(entries) { it.sortKey }
        return LoadResult(sorted, null, limitations)
    }

    private fun render() {
        val status = statusView ?: return
        val limitations = limitationsView ?: return
        val container = listContainer ?: return

        for (button in rowButtons) button.setOnClickListener(null)
        rowButtons.clear()
        container.removeAllViews()

        val result = displayed
        when {
            result == null -> {
                status.text = "Loading apps…"
                showLimitations(limitations, emptyList())
            }
            result.errorMessage != null -> {
                status.text = result.errorMessage
                showLimitations(limitations, result.limitations)
            }
            result.entries.isEmpty() -> {
                status.text = "No launchable apps found."
                showLimitations(limitations, result.limitations)
            }
            else -> {
                status.text = "Select an app."
                showLimitations(limitations, result.limitations)
                current?.let { bindRows(container, result.entries, it) }
            }
        }
    }

    private fun showLimitations(view: TextView, limitations: List<String>) {
        if (limitations.isEmpty()) {
            view.text = ""
            view.visibility = View.GONE
        } else {
            view.text = limitations.joinToString("\n")
            view.visibility = View.VISIBLE
        }
    }

    private fun bindRows(container: LinearLayout, entries: List<Entry>, load: LauncherLoad) {
        val duplicateLabels = duplicateLauncherLabels(entries.mapNotNull { it.displayLabel })
        for (entry in entries) {
            val rowText = launcherRowText(
                label = entry.displayLabel,
                packageName = entry.component.packageName,
                className = entry.component.className,
                profileLabel = entry.profileLabel,
                duplicateLabels = duplicateLabels,
            )
            val component = entry.component
            val user = entry.user
            val button = Button(activity).apply {
                text = rowText
                textSize = 18f
                isAllCaps = false
                setSingleLine(false)
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                setOnClickListener {
                    load.deliver { onSelection(component, user) }
                }
            }
            rowButtons.add(button)
            container.addView(button)
        }
    }

    private fun buildContentView(): View {
        val spacing = (24 * activity.resources.displayMetrics.density).toInt()
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        toggle = Button(activity).apply {
            text = "Tools"
            isAllCaps = false
            setOnClickListener {
                if (tools.visibility == View.VISIBLE) {
                    closeTools()
                } else {
                    apps.visibility = View.GONE
                    tools.visibility = View.VISIBLE
                    text = "Back to apps"
                    scroll.scrollTo(0, 0)
                    onOpenTools()
                }
            }
        }
        root.addView(toggle)
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(spacing, 0, spacing, spacing)
        }
        tools = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        apps = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        content.addView(tools)
        content.addView(apps)
        tools.addView(TextView(activity).apply {
            text = "Supervised testing only. Restore your stock launcher as the default Home app after each test."
            textSize = 17f
            setPadding(0, spacing / 2, 0, spacing / 2)
        })

        fun addRecoveryButton(label: String, onClick: () -> Unit) {
            tools.addView(Button(activity).apply {
                text = label
                isAllCaps = false
                setSingleLine(false)
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
                setOnClickListener { onClick() }
            })
        }

        addRecoveryButton("Change default Home app") {
            if (!openSettings(Settings.ACTION_HOME_SETTINGS) && !openSettings(Settings.ACTION_SETTINGS)) {
                showRecoveryToast()
            }
        }
        addRecoveryButton("Open system Settings") {
            if (!openSettings(Settings.ACTION_SETTINGS)) {
                showRecoveryToast()
            }
        }

        tools.addView(TextView(activity).apply {
            text = "In Settings, search for “Home app” or “Default apps”. If Settings won’t open, use the verified ADB recovery route on your laptop."
            textSize = 15f
            setPadding(0, spacing / 2, 0, 0)
        })
        tools.addView(TextView(activity).apply {
            text = "Usage access is optional. When granted, REFLECT imports usage on each new Home visit. The first import reads available history. Data stays on this phone until you export it."
            textSize = 15f
            setPadding(0, spacing / 2, 0, 0)
        })

        // Minimal non-adaptive collector controls. The alphabetical app list stays pure.
        addRecoveryButton("Usage access settings") { onOpenUsageAccessSettings() }
        addRecoveryButton("Import usage events") { onImportUsage() }
        addRecoveryButton("Re-import last 1h") { onImportUsageOverlap1h() }
        addRecoveryButton("Export CSVs") { onExportCsv() }

        val collectorStatus = TextView(activity).apply {
            text = COLLECTOR_STATUS_INITIAL
            textSize = 14f
            setPadding(0, spacing / 4, 0, spacing / 2)
            setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE)
        }
        collectorStatusView = collectorStatus
        tools.addView(collectorStatus)

        val status = TextView(activity).apply {
            text = "Loading apps…"
            textSize = 18f
            setPadding(0, spacing / 2, 0, spacing / 4)
            setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE)
        }
        statusView = status
        apps.addView(status)

        val limits = TextView(activity).apply {
            textSize = 15f
            visibility = View.GONE
            setPadding(0, 0, 0, spacing / 2)
        }
        limitationsView = limits
        apps.addView(limits)

        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        listContainer = list
        apps.addView(list)

        scroll = ScrollView(activity).apply {
            isFillViewport = true
            isSaveEnabled = false
            addView(content)
        }
        root.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return root.apply {
            setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                insets
            }
        }
    }

    private fun openSettings(action: String): Boolean = try {
        activity.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun showRecoveryToast() {
        Toast.makeText(activity, "Settings unavailable. Use laptop recovery.", Toast.LENGTH_LONG).show()
    }

    private companion object {
        const val LOAD_FAILED = "Could not load apps. Recovery controls are still available."
        const val COLLECTOR_STATUS_INITIAL = "Collector status: not refreshed."
    }
}
