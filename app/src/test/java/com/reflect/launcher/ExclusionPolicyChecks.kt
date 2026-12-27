package com.reflect.launcher

import com.reflect.launcher.UsageImportLogic.ExclusionPolicy
import com.reflect.launcher.UsageImportLogic.UsageEventRecord
import java.io.File
import java.security.MessageDigest

// Host-only conformance vectors for the Experiment 001 export contract. No device input.
fun main() {
    val file = File("app/src/test/resources/experiment001-exclusions-v2.txt")
    val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
    check(digest.joinToString("") { "%02x".format(it) } ==
        "df7b00c6850cdddb22fc54c0c1f9936ec3aa2b6b75349b1df6fa142684575ea5")
    val entries = file.readLines()
    val (packages, components) = entries.partition { '/' !in it }
    check(packages == listOf("com.reflect.launcher"))
    check(components.size == 6 && components.toSet().size == 6)
    val v2 = ExclusionPolicy("2", packages.toSet(), components.toSet())
    val v1 = ExclusionPolicy()
    check(v1.version == "1" && v1.isExcluded("com.oppo.launcher", ".Launcher"))
    check(v2.isExcluded("com.oppo.launcher", ".Launcher"))
    check(v2.isExcluded("com.reflect.launcher", null))
    check(!v2.isExcluded("com.oppo.launcher", ".RecentsActivity"))
    check(!v2.isExcluded("com.google.android.permissioncontroller", ".role.ui.DefaultAppActivity"))

    fun event(at: Long, pkg: String, cls: String?, index: Int = 0, batch: String = "b") =
        UsageEventRecord(batch, index, at, packageName = pkg, className = cls,
            eventType = 1, timezoneId = "Asia/Kolkata", utcOffsetMs = 19800000,
            dedupKey = UsageImportLogic.computeDedupKey(at, 1, pkg, cls, 0))
    fun prior(events: List<UsageEventRecord>, policy: ExclusionPolicy = v2,
              start: Long = 10, coverage: List<LongRange> = listOf(0L..30L)) =
        CollectorCoordinatorLogic.resolveSessionContextAndCatalogue(
            entryWallMs = 30, entryElapsedRealtimeMs = 30, entryBootCount = 1,
            clockJumpWindows = emptyList(), allEvents = events.filter { it.eventWallMs >= start },
            usageAccessGranted = true, coverage = coverage, policy = policy,
            catalogueHistory = emptyList()
        ).context

    // The v1 resolver compares raw ties and may return a package without an activity.
    // Apply the offline contract before tie comparison and after winner selection.
    fun feature(events: List<UsageEventRecord>): String? {
        val normalized = events.map { row ->
            require(row.packageName.isNotBlank())
            val cls = row.className
            if (cls != null && cls.startsWith(".")) row.copy(className = row.packageName + cls) else row
        }
        val winner = prior(normalized)
        return winner.prevAppId.takeIf {
            winner.contextStatus == "resolved" && !winner.prevAppClass.isNullOrBlank()
        }
    }

    val real = event(10, "example", "Main")
    val future = event(31, "later", "Future", 2)
    for (component in components) {
        val (pkg, cls) = component.split('/')
        val system = event(20, pkg, cls, 1)
        val stream = listOf(real, system, future)
        val before = prior(stream, v1)
        check(before.prevAppPackage == if (pkg == "com.oppo.launcher" && cls.endsWith(".Launcher")) "example" else pkg)
        val after = prior(stream)
        check(after.exclusionPolicyVersion == "2" && after.prevAppPackage == "example" && after.prevAppAgeMs == 20L)
        check(prior(stream, start = 11).prevAppId == null)
        check(prior(stream, coverage = listOf(0L..14L, 18L..30L)).prevAppId == null)
        check(prior(stream, coverage = listOf(0L until 30L)).prevAppId == null)
        check(!v2.isExcluded(pkg, cls + "Other") && !v2.isExcluded("other", cls))
    }
    val later = event(10, "second", "Main", 1)
    check(prior(listOf(later, real)).prevAppPackage == "second")
    check(prior(listOf(real, later.copy(importBatchId = "other"))).contextStatus == "ambiguousUsageOrder")
    val short = event(20, "example", ".Main")
    val full = event(20, "example", "example.Main", batch = "other")
    check(feature(listOf(short, full)) == "example/example.Main")
    check(feature(listOf(full, short)) == "example/example.Main")
    check(feature(listOf(real, event(20, "example", null))) == null)
    check(feature(listOf(real, event(20, "example", ""))) == null)
    println("Experiment 001 exclusion v2 conformance passed")
}
