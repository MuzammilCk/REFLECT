package com.reflect.launcher

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.provider.Settings
import java.util.TimeZone

internal data class CatalogueScanResult(
    val scanInput: CatalogueScanInput,
    val diffResult: CatalogueDiffResult,
)

/**
 * Lifecycle-scoped adapter around LauncherApps.Callback.
 * Holds applicationContext only, coalesces callbacks onto a single bounded daemon thread,
 * and never logs app lists, package names, or labels to Logcat.
 */
internal class CatalogueTracker(
    context: Context,
    private val historyProvider: (() -> List<CatalogueEntryRecord>)? = null,
    private val nextSeqProvider: (() -> Long)? = null,
    private val onScanResult: ((CatalogueScanResult) -> Unit)? = null,
    // Optional serializer used by the process-scoped coordinator so baseline load, diff and
    // batch append run serialized through the single store writer and rapid callbacks can
    // never collide on catalogue_seq.
    private val storageSerializer: ((() -> Unit) -> Unit)? = null,
    // Optional cached boot count provider (Wave 3B supplies a background-cached value).
    private val bootCountProvider: (() -> Int?)? = null,
) {
    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val stateLock = Any()
    private var active = false
    private var registeredLauncherApps: LauncherApps? = null
    private var scanRequested = false
    private var forceSnapshotRequested = false
    private var workerThread: Thread? = null

    // Accessed only on the single daemon worker thread when historyProvider is null.
    private val inMemoryHistory = ArrayList<CatalogueEntryRecord>()

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            requestScanIfActive()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            requestScanIfActive()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            requestScanIfActive()
        }

        override fun onPackagesAvailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) {
            requestScanIfActive()
        }

        override fun onPackagesUnavailable(
            packageNames: Array<out String>,
            user: UserHandle,
            replacing: Boolean,
        ) {
            requestScanIfActive()
        }
    }

    fun start(scanImmediately: Boolean = false) {
        val launcherApps = try {
            appContext.getSystemService(LauncherApps::class.java)
        } catch (_: RuntimeException) {
            null
        }

        synchronized(stateLock) {
            if (active) {
                if (scanImmediately) enqueueLocked(forceSnapshot = false)
                return
            }
            active = true
            registeredLauncherApps = launcherApps
        }

        if (launcherApps != null) {
            try {
                launcherApps.registerCallback(launcherCallback, mainHandler)
            } catch (_: RuntimeException) {
                synchronized(stateLock) { registeredLauncherApps = null }
            }
        }

        if (scanImmediately) {
            requestScan(forceSnapshot = false)
        }
    }

    fun stop() {
        val launcherAppsToUnregister: LauncherApps?
        synchronized(stateLock) {
            if (!active) return
            active = false
            scanRequested = false
            forceSnapshotRequested = false
            launcherAppsToUnregister = registeredLauncherApps
            registeredLauncherApps = null
        }

        if (launcherAppsToUnregister != null) {
            try {
                launcherAppsToUnregister.unregisterCallback(launcherCallback)
            } catch (_: RuntimeException) {
                // Best-effort cleanup on stop; do not throw during host teardown.
            }
        }
    }

    fun requestScan(forceSnapshot: Boolean = false) {
        synchronized(stateLock) {
            enqueueLocked(forceSnapshot)
        }
    }

    private fun requestScanIfActive() {
        synchronized(stateLock) {
            if (!active) return
            enqueueLocked(forceSnapshot = false)
        }
    }

    private fun enqueueLocked(forceSnapshot: Boolean) {
        scanRequested = true
        if (forceSnapshot) forceSnapshotRequested = true
        if (workerThread == null) {
            val thread = Thread({ workerLoop() }, "reflect-catalogue")
            thread.isDaemon = true
            workerThread = thread
            thread.start()
        }
    }

    private fun workerLoop() {
        while (true) {
            val forceSnapshot: Boolean
            synchronized(stateLock) {
                if (!scanRequested) {
                    workerThread = null
                    return
                }
                scanRequested = false
                forceSnapshot = forceSnapshotRequested
                forceSnapshotRequested = false
            }

            runSingleScan(forceSnapshot)
        }
    }

    private fun runSingleScan(forceSnapshot: Boolean) {
        val serializer = storageSerializer
        if (serializer != null) {
            serializer { runSingleScanSerialized(forceSnapshot) }
        } else {
            runSingleScanSerialized(forceSnapshot)
        }
    }

    private fun runSingleScanSerialized(forceSnapshot: Boolean) {
        val baseline = loadBaselineHistory() ?: return
        val nextSeq = loadNextSeq()

        val scanInput = captureScanInput(forceSnapshot)
        val diffResult = try {
            CatalogueLogic.diffCatalogue(
                previousHistory = baseline,
                scan = scanInput,
                nextSeqIfEmitted = nextSeq,
            )
        } catch (_: IllegalArgumentException) {
            return
        }

        if (historyProvider == null && diffResult.rows.isNotEmpty()) {
            inMemoryHistory.addAll(diffResult.rows)
        }

        val shouldDeliver = synchronized(stateLock) { active }
        if (shouldDeliver) {
            onScanResult?.invoke(CatalogueScanResult(scanInput = scanInput, diffResult = diffResult))
        }
    }

    private fun loadBaselineHistory(): List<CatalogueEntryRecord>? {
        val provider = historyProvider ?: return ArrayList(inMemoryHistory)
        return try {
            provider()
        } catch (_: RuntimeException) {
            // Do not fabricate an empty baseline on read failure.
            null
        }
    }

    private fun loadNextSeq(): Long? {
        val provider = nextSeqProvider ?: return null
        return try {
            provider()
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun captureScanInput(forceSnapshot: Boolean): CatalogueScanInput {
        val launcherApps = try {
            appContext.getSystemService(LauncherApps::class.java)
        } catch (_: RuntimeException) {
            null
        }

        if (launcherApps == null) {
            return buildScanInput(
                forceSnapshot = forceSnapshot,
                profilesAvailable = false,
                profiles = emptyList(),
            )
        }

        val profiles = try {
            launcherApps.profiles
        } catch (_: RuntimeException) {
            null
        }

        if (profiles.isNullOrEmpty()) {
            return buildScanInput(
                forceSnapshot = forceSnapshot,
                profilesAvailable = false,
                profiles = emptyList(),
            )
        }

        val userManager = try {
            appContext.getSystemService(UserManager::class.java)
        } catch (_: RuntimeException) {
            null
        }

        val outcomes = ArrayList<ProfileScanOutcome>(profiles.size)
        for (profile in profiles) {
            val serial = readUserSerial(userManager, profile)
            val activities: List<LauncherActivityInfo>? = try {
                // An inaccessible profile can appear to have no activities. Do not turn
                // a locked/quiet profile (or a failed availability check) into removals.
                if (userManager != null && userManager.isUserUnlocked(profile) &&
                    !userManager.isQuietModeEnabled(profile)
                ) launcherApps.getActivityList(null, profile) else null
            } catch (_: RuntimeException) {
                null
            }

            if (activities == null) {
                outcomes.add(
                    ProfileScanOutcome(
                        userSerial = serial,
                        entries = emptyList(),
                        readSucceeded = false,
                    ),
                )
            } else {
                val entries = ArrayList<RawCatalogueEntry>(activities.size)
                var skippedEntries = 0
                for (info in activities) {
                    val component = try {
                        info.componentName
                    } catch (_: RuntimeException) {
                        null
                    }
                    if (component == null) {
                        skippedEntries++
                        continue
                    }
                    val label = try {
                        info.label?.toString()
                    } catch (_: RuntimeException) {
                        null
                    }
                    entries.add(
                        RawCatalogueEntry(
                            packageName = component.packageName,
                            className = component.className,
                            userSerial = serial,
                            rawLabel = label,
                        ),
                    )
                }
                outcomes.add(
                    ProfileScanOutcome(
                        userSerial = serial,
                        entries = entries,
                        readSucceeded = true,
                        skippedEntryCount = skippedEntries,
                    ),
                )
            }
        }

        return buildScanInput(
            forceSnapshot = forceSnapshot,
            profilesAvailable = true,
            profiles = outcomes,
        )
    }

    private fun buildScanInput(
        forceSnapshot: Boolean,
        profilesAvailable: Boolean,
        profiles: List<ProfileScanOutcome>,
    ): CatalogueScanInput {
        // Capture timestamps and timezone AFTER enumeration finishes so the snapshot reflects
        // the completed observation rather than predating slow LauncherApps enumeration.
        val wallMs = System.currentTimeMillis()
        val elapsedMs = SystemClock.elapsedRealtime()
        val tz = TimeZone.getDefault()
        val timezoneId = tz.id
        val utcOffsetMs = tz.getOffset(wallMs)
        val bootCount = readBootCount()

        return CatalogueScanInput(
            effectiveWallMs = wallMs,
            effectiveElapsedRealtimeMs = elapsedMs,
            timezoneId = timezoneId,
            utcOffsetMs = utcOffsetMs,
            bootCount = bootCount,
            profilesAvailable = profilesAvailable,
            profiles = profiles,
            forceSnapshot = forceSnapshot,
        )
    }

    private fun readUserSerial(userManager: UserManager?, profile: UserHandle): Long? {
        if (userManager == null) return null
        return try {
            CatalogueLogic.normalizeUserSerial(userManager.getSerialNumberForUser(profile))
        } catch (_: RuntimeException) {
            null
        }
    }

    private fun readBootCount(): Int? {
        val provider = bootCountProvider
        if (provider != null) {
            return try {
                provider()
            } catch (_: RuntimeException) {
                null
            }
        }
        return try {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT)
        } catch (_: Settings.SettingNotFoundException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }
}
