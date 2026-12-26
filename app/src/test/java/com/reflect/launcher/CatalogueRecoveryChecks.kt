package com.reflect.launcher

private val alpha = RawCatalogueEntry("A", "Main", 0, "Notes")
private val work = alpha.copy(userSerial = 10)
private val beta = RawCatalogueEntry("B", "Main", 0, "Notes")
private val renamed = alpha.copy(rawLabel = "New, \"Notes\"\nΩ")
private val personal = ProfileScanOutcome(0, listOf(alpha))
private val managed = ProfileScanOutcome(10, listOf(work))
private val both = listOf(personal, managed)

private fun observation(
    wall: Long, elapsed: Long, boot: Int?,
    profiles: List<ProfileScanOutcome> = both, force: Boolean = false
) = CatalogueScanInput(wall, elapsed, "UTC", 0, boot, profiles = profiles, forceSnapshot = force)

private fun checkUnchangedReboot() {
    val first = CatalogueLogic.diffCatalogue(emptyList(), observation(100, 100, 7)).rows
    val recovery = CatalogueLogic.diffCatalogue(first, observation(200, 20, 8))
    val history = first + recovery.rows
    val link = CatalogueLogic.reconstructForEntry(history, 210, 30, 8)
    check(recovery.rows.size == 2 && link?.targetSeq == 2L) {
        "unchanged reboot scan emitted ${recovery.rows.size} rows, later link=${link?.targetSeq}"
    }
}

fun main() {
    checkUnchangedReboot()
    val a = CatalogueLogic.diffCatalogue(emptyList(), observation(100, 100, 7)).rows
    val expanded = listOf(personal.copy(entries = listOf(alpha, beta)), managed)
    val ab = a + CatalogueLogic.diffCatalogue(a, observation(300, 150, 7, expanded)).rows
    check(CatalogueLogic.reconstructForEntry(ab, 200, 170, 7) == null)
    val recovery = CatalogueLogic.diffCatalogue(ab, observation(180, 180, 7, expanded)).rows
    check(recovery.size == 3 && recovery.all { it.gapNote == "completeSnapshot:3" })
    val recovered = ab + recovery
    check(CatalogueLogic.reconstructForEntry(recovered, 200, 200, 7)!!.candidates.any { it.packageName == "B" })
    check(CatalogueLogic.reconstructForEntry(recovered, 140, 140, 7)!!.candidates.none { it.packageName == "B" })
    println("CatalogueRecoveryChecks: PASS")
}

internal fun checkCatalogueRecoveryPersistence(store: CollectorStore) {
    val history = mutableListOf<CatalogueEntryRecord>()
    fun scan(input: CatalogueScanInput) {
        val rows = CatalogueLogic.diffCatalogue(history, input).rows
        if (rows.isEmpty()) return
        history.addAll(rows)
        store.appendCatalogueBatch(rows.map { r ->
            CatalogueHistoryRow(null, r.catalogueSeq, r.effectiveWallMs, r.effectiveElapsedRealtimeMs,
                r.changeType, r.appId, r.packageName, r.className, r.userSerial, r.historicalLabel,
                r.isLaunchable, r.timezoneId, r.utcOffsetMs, r.bootCount, r.gapNote)
        })
    }
    fun entry(n: Long, wall: Long, elapsed: Long, boot: Int?, expected: Long?) {
        val actual = CatalogueLogic.reconstructForEntry(history, wall, elapsed, boot)
        check(actual?.targetSeq == expected)
        store.insertSessionEntry(HomeSessionRow("r:$n", "r", n, wall, elapsed, timezoneId = "UTC",
            utcOffsetMs = 0, bootCount = boot, entryInstanceId = 1, catalogueSeq = expected))
    }
    scan(observation(100, 100, 7))
    entry(1, 120, 120, 7, 1)
    entry(2, 180, 10, 8, null)
    scan(observation(200, 20, 8))
    check(history.takeLast(2).all { it.gapNote == "completeSnapshot:2" })
    entry(3, 200, 20, 8, null)
    entry(4, 210, 30, 8, 2)
    scan(observation(211, 31, 8))
    check(history.size == 4)
    scan(observation(215, 40, 8, listOf(personal.copy(entries = listOf(renamed, beta)), managed)))
    entry(5, 220, 50, 8, 3)
    scan(observation(230, 60, null))
    entry(6, 240, 70, null, null)
    scan(observation(250, 80, 8, listOf(personal, managed.copy(readSucceeded = false)), force = true))
    entry(7, 260, 90, 8, null)
    scan(observation(270, 100, 8, listOf(personal)))
    entry(8, 280, 110, 8, 6)
    scan(observation(290, 1, 9, listOf(personal)))
    entry(9, 300, 11, 9, 7)
    val log = ImportLogRow("imp:r:1", 0, 400, 400, 120, "UTC", 0, 9, "success", null, 0, 0, 0, null)
    store.insertUsageImportBatch(log, emptyList())
    store.reconcileSessionsAfterImport(log, true)
    check(store.reconcileSessionsAfterImport(log, true) == 0)
    val files = mutableMapOf<String, String>()
    val summary = store.exportAllCsvVerified({ name -> object : java.io.StringWriter() {
        override fun close() { files[name] = toString() }
    } }, { name -> files.getValue(name).byteInputStream() })
    check(summary.parityVerified)
    checkRecomputedExport(files)
    val sessions = parseRfc4180Rows(files.getValue("home_sessions.csv")).drop(1).sortedBy { it[2].toInt() }
    check(sessions.map { it[19] } == listOf("1", "", "", "2", "3", "", "", "6", "7"))
    val batches = parseRfc4180Rows(files.getValue("catalogue_history.csv")).drop(1).groupBy { it[1] }
    for (seq in listOf("2", "6", "7")) {
        val rows = batches.getValue(seq)
        check(rows.all { it[4] == "SNAPSHOT" && it[14] == "completeSnapshot:" + rows.size })
        check(rows.map { it[5] }.toSet() == if (seq == "2") setOf("A/Main@u0", "A/Main@u10") else setOf("A/Main@u0"))
    }
    check(batches.getValue("3").any { it[9] == renamed.rawLabel && it[4] == "UPDATED" })
    check(batches.getValue("5").any { it[4] == "GAP" })
    val unknown = CatalogueLogic.diffCatalogue(emptyList(), observation(10, 10, null)).rows
    val recovered = CatalogueLogic.diffCatalogue(unknown, observation(11, 11, 1)).rows
    check(CatalogueLogic.reconstructForEntry(unknown + recovered.drop(1), 12, 12, 1) == null)
    check(CatalogueLogic.reconstructForEntry(unknown + recovered, 12, 12, 1)?.targetSeq == 2L)
    println("CatalogueRecoveryHost: PASS (9 sessions, 7 batches)")
}
