package com.reflect.launcher

import java.io.StringWriter
import com.reflect.launcher.UsageImportLogic.RawUsageEvent

// Independent fixture contract. No file arguments, actual datasets, or model decisions.
private const val HOME = "home_sessions.csv"
private const val TAPS = "launch_events.csv"
private const val USAGE = "usage_events.csv"
private const val LOG = "import_log.csv"
private const val CATALOGUE = "catalogue_history.csv"
private val headers = mapOf(
    HOME to "session_id,process_run_id,session_seq,entry_wall_ms,entry_elapsed_realtime_ms,exit_wall_ms," +
        "exit_elapsed_realtime_ms,termination_reason,gap_flag,timezone_id,utc_offset_ms,boot_count,prev_app_id," +
        "prev_app_package,prev_app_class,prev_app_event_wall_ms,prev_app_age_ms,context_status," +
        "exclusion_policy_version,catalogue_seq,entry_instance_id,exit_instance_id",
    TAPS to "selection_id,process_run_id,selection_seq,session_id,tap_wall_ms,tap_elapsed_realtime_ms,result_wall_ms," +
        "result_elapsed_realtime_ms,app_id,package_name,class_name,user_serial,launch_result,failure_category," +
        "timezone_id,utc_offset_ms,boot_count",
    USAGE to "local_event_id,import_batch_id,original_order_index,event_wall_ms,event_elapsed_realtime_ms," +
        "event_type,package_name,class_name,timezone_id,utc_offset_ms,dedup_key",
    LOG to "import_batch_id,query_start_wall_ms,query_end_wall_ms,attempt_wall_ms,attempt_elapsed_realtime_ms," +
        "timezone_id,utc_offset_ms,boot_count,status,failure_category,raw_count,inserted_count,deduplicated_count,gap_notes",
    CATALOGUE to "history_id,catalogue_seq,effective_wall_ms,effective_elapsed_realtime_ms,change_type,app_id," +
        "package_name,class_name,user_serial,historical_label,is_launchable,timezone_id,utc_offset_ms,boot_count,gap_note"
)
private const val A = "a/M@u0"
private const val B = "b/M@u0"
private const val C = "c/M@u0"
private const val D = "c/M@u10"
private const val E = "e/M@u0"
private const val F = "f/M@u0"
private const val G = "g/M@u0"
private const val H = "h/M@u0"
private const val I = "i/M@u0"
private const val SPECIAL = "Echo, \"雪\"\r\n🌙"
private val initial = mapOf(A to "Alpha", B to "Bravo", C to "Charlie", D to "Delta", E to SPECIAL, F to "Zulu")

private fun generate(store: CollectorStore, alternate: Boolean): Map<String, String> {
    check(store.enqueueSessionGap(SessionGapRow(processRunId = "s", wallMs = 50, elapsedRealtimeMs = 50,
        instanceId = 1, reason = SessionGapCodes.PROCESS_START, timezoneId = "UTC", utcOffsetMs = 0)))
    fun scan(seq: Long, wall: Long, elapsed: Long, vararg changes: Triple<String, String, String>) {
        check(store.enqueueCatalogueBatch(changes.map { (type, id, label) ->
            CatalogueHistoryRow(catalogueSeq = seq, effectiveWallMs = wall, effectiveElapsedRealtimeMs = elapsed,
                changeType = type, appId = id, packageName = id.substringBefore('/'), className = "M",
                userSerial = id.substringAfter("@u").toLong(), historicalLabel = label,
                isLaunchable = if (type == "REMOVED") 0 else 1, timezoneId = "UTC", utcOffsetMs = 0, bootCount = 1)
        }))
    }
    var selections = 0L
    fun visit(seq: Long, at: Long, target: String? = null, failed: Boolean = false, boot: Int? = 1,
              during: () -> Unit = {}) {
        val id = "s:$seq"
        check(store.enqueueSessionEntry(HomeSessionRow(id, "s", seq, at, at, timezoneId = "UTC",
            utcOffsetMs = 0, bootCount = boot, entryInstanceId = 1)))
        during()
        if (target != null) {
            selections++
            check(store.enqueueLaunchEvent(LaunchEventRow("s:$selections", "s", selections, id, at + 20, at + 20,
                at + 22, at + 22, target, target.substringBefore('/'), "M", target.substringAfter("@u").toLong(),
                if (failed) "failed" else "requested", if (failed) "accessDenied" else null, "UTC", 0, boot)))
        }
        check(store.enqueueSessionExit(id, at + 30, at + 30, if (seq == 6L) "lock" else "stopped", 1))
    }
    fun import(seq: Long, start: Long, end: Long, expected: UsageImportCounts, vararg events: RawUsageEvent) {
        check(store.flush())
        val result = UsageImportLogic.buildImportBatch("s", seq, start, end, end, end, "UTC", 0, 1, events.toList())
        val log = CollectorCoordinatorLogic.toImportLogRow(result.importLog)
        check(store.insertUsageImportBatch(log, result.events.map(CollectorCoordinatorLogic::toUsageEventRow)) == expected)
        store.reconcileSessionsAfterImport(log, usageAccessGranted = true)
    }
    visit(1, 100)
    scan(1, 150, 150, *initial.map { Triple("INITIAL", it.key, it.value) }.toTypedArray())
    visit(2, 200, F) {
        // Wall clock rolled back. This whole batch arrived after entry but before tap.
        scan(2, 195, 205, Triple("REMOVED", D, "Delta"), Triple("UPDATED", B, "AA"),
            Triple("ADDED", G, "Able"), Triple("ADDED", H, "Hotel"))
    }
    val repeated = RawUsageEvent(245, 1, "f", "M")
    import(1, 0, 260, UsageImportCounts(5, 5, 0), RawUsageEvent(175, 1, "a", "M"),
        RawUsageEvent(175, 1, "f", "M"), RawUsageEvent(185, 1, "com.reflect.launcher", "Home"),
        RawUsageEvent(190, 1, "com.oppo.launcher", ".Launcher"), repeated)
    visit(3, 300, B, failed = true)
    visit(4, 400, D) // Explicit request for the removed profile.
    visit(5, 500, A)
    visit(6, 600)
    visit(7, 700, B, boot = null)
    visit(8, 800, if (alternate) E else G) {
        scan(3, 810, 810, Triple("UPDATED", H, if (alternate) "Aardvark" else "House"),
            Triple("ADDED", if (alternate) "j/M@u0" else I, "India"))
    }
    import(2, 230, 1500, UsageImportCounts(5, 4, 1), repeated, RawUsageEvent(650, 16, "screen", null),
        RawUsageEvent(550, 15, "screen", null), RawUsageEvent(680, 1, "c", "M"),
        RawUsageEvent(890, 1, if (alternate) "a" else "f", "M"))
    visit(9, DAY_MS + 1000, G)
    import(3, 1500, DAY_MS + 1400, UsageImportCounts(1, 1, 0), RawUsageEvent(DAY_MS + 1090, 1, "a", "M"))
    visit(10, 2 * DAY_MS + 1100)
    import(4, DAY_MS + 1400, 2 * DAY_MS + 1400, UsageImportCounts(0, 0, 0))

    // Version and independent process-start gap evidence exist outside the five streams.
    check(store.querySummaryCounts() == CollectorSummaryCounts(10, 10, 7, 12, 4, 1, 3, 1, "1", "1"))
    val closed = mutableMapOf<String, String>()
    val summary = store.exportAllCsvVerified({ name -> object : StringWriter() {
        override fun close() { closed[name] = toString() }
    } }, { name -> closed.getValue(name).byteInputStream() })
    check(summary.parityVerified && summary.schemaVersion == 1 && summary.exportFormatVersion == "1")
    check(summary.expectedCounts == mapOf(HOME to 10L, TAPS to 7L, LOG to 4L, USAGE to 10L, CATALOGUE to 12L))
    check(summary.totalRowsWritten == 43L && summary.files.size == 5)
    for (file in summary.files) {
        check(file.readBackVerified && file.actualRowCount == summary.expectedCounts.getValue(file.fileName))
        check(file.actualRowCount == parseRfc4180Rows(closed.getValue(file.fileName)).size - 1L)
    }
    val altered = closed.getValue(CATALOGUE).replace("Alpha", "Other")
    val damage = runCatching {
        CsvExporter.verifyWrittenStream(summary.files.single { it.fileName == CATALOGUE }) { altered.byteInputStream() }
    }
    check(damage.exceptionOrNull() is ExportParityException)
    return closed
}

private typealias Row = Map<String, String>
private typealias Tables = Map<String, List<Row>>
private fun Row.number(field: String) = getValue(field).toLong()

private fun parse(files: Map<String, String>): Tables {
    check(files.keys == headers.keys)
    return files.mapValues { (name, csv) ->
        val columns = headers.getValue(name).split(',')
        val rows = parseRfc4180Rows(csv)
        check(rows.first() == columns) { "header" }
        rows.drop(1).map { fields ->
            check(fields.size == columns.size) { "width" }
            columns.zip(fields).toMap()
        }
    }
}

private fun validate(tables: Tables) {
    for ((name, rows) in tables) {
        val ids = rows.map { it.getValue(headers.getValue(name).substringBefore(',')) }
        check(ids.none { it.isBlank() } && ids.distinct().size == rows.size) { "duplicate ID" }
        check(rows.all { it["timezone_id"] == "UTC" && it["utc_offset_ms"] == "0" })
    }
    for (row in tables.getValue(TAPS) + tables.getValue(CATALOGUE)) {
        check(row["app_id"] == "${row["package_name"]}/${row["class_name"]}@u${row["user_serial"]}") { "identity" }
    }
    val logs = tables.getValue(LOG).associateBy { it["import_batch_id"] }
    val usage = tables.getValue(USAGE)
    check(usage.distinctBy { it["dedup_key"] }.size == usage.size)
    for (event in usage) {
        val batch = checkNotNull(logs[event["import_batch_id"]]) { "unknown batch" }
        check(event.number("event_wall_ms") in batch.number("query_start_wall_ms") until batch.number("query_end_wall_ms"))
        check(event["event_elapsed_realtime_ms"] == "")
    }
    for ((id, batch) in logs) {
        val inserted = usage.filter { it["import_batch_id"] == id }
        check(batch["status"] == "success" && "timezoneBasis:importTimeObservationOnly" in batch.getValue("gap_notes"))
        check(batch.number("inserted_count") == inserted.size.toLong())
        check(batch.number("raw_count") == inserted.size + batch.number("deduplicated_count"))
        check(inserted.distinctBy { it["original_order_index"] }.size == inserted.size)
    }
    check(logs.getValue("imp:s:2").number("deduplicated_count") == 1L)
    val homes = tables.getValue(HOME).associateBy { it["session_id"] }
    val taps = tables.getValue(TAPS)
    check(taps.distinctBy { it["session_id"] }.size == taps.size) { "ambiguous taps" }
    for (tap in taps) {
        val session = checkNotNull(homes[tap["session_id"]]) { "unknown session" }
        check(tap["process_run_id"] == session["process_run_id"] && tap["boot_count"] == session["boot_count"])
        for (clock in listOf("wall_ms", "elapsed_realtime_ms")) {
            val times = listOf(session.number("entry_$clock"), tap.number("tap_$clock"),
                tap.number("result_$clock"), session.number("exit_$clock"))
            check(times == times.sorted()) { "tap chronology" }
        }
        check(when (tap["launch_result"]) {
            "requested" -> tap["failure_category"] == ""
            "failed" -> tap["failure_category"] == "accessDenied"
            else -> false
        })
    }
}

// Only the one known boot and INITIAL + delta batches emitted by this fixture.
private fun candidates(home: Row, history: List<Row>): Map<String, String> {
    val labels = mutableMapOf<String, String>()
    var link: Long? = null
    for ((seq, rows) in history.groupBy { it.number("catalogue_seq") }.toSortedMap()) {
        if (rows.any { it["boot_count"] != home["boot_count"] ||
                it.number("effective_wall_ms") > home.number("entry_wall_ms") ||
                it.number("effective_elapsed_realtime_ms") >= home.number("entry_elapsed_realtime_ms") }) continue
        for (row in rows) {
            val id = row.getValue("app_id")
            val label = row.getValue("historical_label")
            when (row["change_type"]) {
                "INITIAL", "ADDED" -> check(labels.put(id, label) == null)
                "UPDATED" -> check(labels.put(id, label) != null)
                "REMOVED" -> check(labels.remove(id) == label)
                else -> error("unexpected catalogue operation")
            }
            check(row["is_launchable"] == if (id in labels) "1" else "0")
        }
        link = seq
    }
    check(home["catalogue_seq"] == (link?.toString() ?: "")) { "catalogue link" }
    val flags = home.getValue("gap_flag").split(',')
    check("unverifiedExclusions" in flags && ("catalogueTimeUncertain" in flags) == (link == null))
    return labels
}

private fun prior(home: Row, tables: Tables): String? {
    val at = home.number("entry_wall_ms")
    val events = tables.getValue(USAGE).filter {
        it["event_type"] == "1" && it.number("event_wall_ms") <= at &&
            it["package_name"] != "com.reflect.launcher" &&
            !(it["package_name"] == "com.oppo.launcher" && it["class_name"] == ".Launcher")
    }
    val whenLast = events.maxOfOrNull { it.number("event_wall_ms") }
    val latest = events.filter { it.number("event_wall_ms") == whenLast }
    check(latest.distinctBy { it["import_batch_id"] }.size <= 1) { "unordered cross-batch tie" }
    val event = latest.maxByOrNull { it.number("original_order_index") }
    val id = event?.let { "${it["package_name"]}/${it["class_name"]}" }
    val jump = tables.getValue(LOG).any { batch ->
        Regex("clockJump:backwardMs=(\\d+)>(\\d+)").findAll(batch.getValue("gap_notes")).any {
            val (high, low) = it.destructured
            at in low.toLong() until high.toLong()
        }
    }
    val status = when {
        jump -> "clockJump"
        event == null -> "noPriorRealApp"
        else -> "resolved"
    }
    val age = if (!jump && whenLast != null) (at - whenLast).toString() else ""
    check(home["context_status"] == status && home["exclusion_policy_version"] == "1")
    check(home["prev_app_id"] == id.orEmpty() && home["prev_app_package"] == event?.get("package_name").orEmpty())
    check(home["prev_app_class"] == event?.get("class_name").orEmpty())
    check(home["prev_app_event_wall_ms"] == (whenLast?.toString() ?: "") && home["prev_app_age_ms"] == age)
    return id.takeUnless { jump }
}

// Synthetic eligibility only. Keep all excluded visits visible in the accounting.
private fun replay(tables: Tables, alternate: Boolean): List<Forecast> {
    validate(tables)
    val homes = tables.getValue(HOME).sortedBy { it.number("entry_elapsed_realtime_ms") }
    val taps = tables.getValue(TAPS).associateBy { it["session_id"] }
    val past = mutableListOf<Example>()
    val marks = mutableListOf<Mark>()
    val forecasts = mutableListOf<Forecast>()
    val excluded = mutableListOf<String>()
    for (home in homes) {
        val at = home.number("entry_wall_ms")
        val labels = candidates(home, tables.getValue(CATALOGUE))
        val previous = prior(home, tables)
        if (at == 200L) check(labels == initial && previous == "f/M")
        if (at == 800L) check(labels[H] == "Hotel" && D !in labels && labels[B] == "AA")
        val block = localBlock(at, home.number("utc_offset_ms"))
        // Freeze all six forecasts before looking up a target.
        val prediction = if (previous == null) emptyMap() else referenceAtEntry(labels, block, previous, past)
        forecasts.add(prediction)
        val tap = taps[home["session_id"]]
        val target = tap?.getValue("app_id")
        when {
            tap == null -> excluded.add("no selection")
            tap["launch_result"] == "failed" -> excluded.add("failed")
            labels.isEmpty() -> excluded.add("unlinked")
            target !in labels -> excluded.add("mismatch")
            else -> {
                val ranks = prediction.mapValues { (_, distribution) ->
                    (distribution.keys.indexOf(target) + 1).also { check(it > 0) }
                }
                marks.add(Mark(at / DAY_MS, ranks, past.none { it.target == target }))
                past.add(Example(block, checkNotNull(previous), checkNotNull(target)))
            }
        }
    }
    check(excluded == listOf("no selection", "failed", "mismatch", "no selection", "unlinked", "no selection"))
    if (!alternate) checkIllustrativeScores(marks, homes.map { it.number("entry_wall_ms") / DAY_MS }, taps.size)
    return forecasts
}

internal fun checkExportReplay(store: CollectorStore, changed: CollectorStore) {
    val original = parse(generate(store, false))
    val mutated = parse(generate(changed, true))
    val before = replay(original, false)
    val after = replay(mutated, true)
    check(before.take(8) == after.take(8) && before[8] != after[8])
    fun reject(name: String, rows: List<Row>, message: String) {
        val failure = runCatching { replay(original + (name to rows), false) }.exceptionOrNull()
        check(failure?.message == message) { "Expected rejection for $message, got $failure" }
    }
    val taps = original.getValue(TAPS)
    reject(TAPS, taps + taps.first(), "duplicate ID")
    reject(TAPS, listOf(taps.first() + ("tap_wall_ms" to "1")) + taps.drop(1), "tap chronology")
    reject(TAPS, listOf(taps.first() + ("session_id" to "lost")) + taps.drop(1), "unknown session")
    val homes = original.getValue(HOME)
    reject(HOME, homes.map { it + ("catalogue_seq" to "999") }, "catalogue link")
    println("ExportReplayHost: PASS (43 rows, 10 visits, 7 taps, 4 eligible, 6 rules, paired days, altered future)")
}
