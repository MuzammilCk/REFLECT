package com.reflect.launcher

import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.StringWriter

private fun requireCheck(condition: Boolean, message: () -> String) {
    if (!condition) {
        throw AssertionError(message())
    }
}

private fun expectThrows(label: String, block: () -> Unit) {
    var threw = false
    try {
        block()
    } catch (_: Throwable) {
        threw = true
    }
    requireCheck(threw) { "Expected exception for: $label" }
}

private fun extractDdlColumnNames(createSql: String): List<String> {
    val open = createSql.indexOf('(')
    val close = createSql.lastIndexOf(')')
    requireCheck(open > 0 && close > open) { "Malformed CREATE TABLE SQL: $createSql" }
    val body = createSql.substring(open + 1, close)
    val entries = mutableListOf<String>()
    val current = StringBuilder()
    var depth = 0
    for (ch in body) {
        when (ch) {
            '(' -> {
                depth++
                current.append(ch)
            }
            ')' -> {
                depth--
                current.append(ch)
            }
            ',' -> {
                if (depth == 0) {
                    entries.add(current.toString().trim())
                    current.setLength(0)
                } else {
                    current.append(ch)
                }
            }
            else -> current.append(ch)
        }
    }
    if (current.isNotBlank()) entries.add(current.toString().trim())
    return entries.map { entry ->
        entry.split(Regex("\\s+")).first()
    }
}

internal fun parseRfc4180Rows(csv: String): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val row = mutableListOf<String>()
    val field = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < csv.length) {
        val ch = csv[i]
        if (inQuotes) {
            if (ch == '"') {
                if (i + 1 < csv.length && csv[i + 1] == '"') {
                    field.append('"')
                    i += 2
                    continue
                } else {
                    inQuotes = false
                    i++
                    continue
                }
            } else {
                field.append(ch)
                i++
                continue
            }
        } else {
            when (ch) {
                '"' -> {
                    requireCheck(field.isEmpty()) { "Unexpected quote mid-field in CSV at $i" }
                    inQuotes = true
                    i++
                }
                ',' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    i++
                }
                '\r' -> {
                    requireCheck(i + 1 < csv.length && csv[i + 1] == '\n') { "Expected CRLF at $i" }
                    row.add(field.toString())
                    field.setLength(0)
                    rows.add(row.toList())
                    row.clear()
                    i += 2
                }
                '\n' -> throw AssertionError("Unexpected bare LF outside quotes at $i")
                else -> {
                    field.append(ch)
                    i++
                }
            }
        }
    }
    requireCheck(!inQuotes) { "Unterminated quoted field in CSV" }
    requireCheck(row.isEmpty() && field.isEmpty()) { "Expected trailing CRLF at end of CSV" }
    return rows
}

private fun checkVersionConstantsAndExactHeaders() {
    requireCheck(CollectorSchema.SCHEMA_VERSION == 1) { "SCHEMA_VERSION must be 1" }
    requireCheck(CollectorSchema.EXPORT_FORMAT_VERSION == "1") { "EXPORT_FORMAT_VERSION must be \"1\"" }
    requireCheck(CollectorSchema.EXCLUSION_POLICY_VERSION == "1") { "EXCLUSION_POLICY_VERSION must be \"1\"" }

    requireCheck(
        CollectorSchema.USAGE_EVENTS_HEADER ==
            "local_event_id,import_batch_id,original_order_index,event_wall_ms,event_elapsed_realtime_ms," +
            "event_type,package_name,class_name,timezone_id,utc_offset_ms,dedup_key"
    ) { "usage_events.csv header mismatch: ${CollectorSchema.USAGE_EVENTS_HEADER}" }

    requireCheck(
        CollectorSchema.HOME_SESSIONS_HEADER ==
            "session_id,process_run_id,session_seq,entry_wall_ms,entry_elapsed_realtime_ms," +
            "exit_wall_ms,exit_elapsed_realtime_ms,termination_reason,gap_flag,timezone_id," +
            "utc_offset_ms,boot_count,prev_app_id,prev_app_package,prev_app_class," +
            "prev_app_event_wall_ms,prev_app_age_ms,context_status,exclusion_policy_version," +
            "catalogue_seq,entry_instance_id,exit_instance_id"
    ) { "home_sessions.csv header mismatch: ${CollectorSchema.HOME_SESSIONS_HEADER}" }

    requireCheck(
        CollectorSchema.LAUNCH_EVENTS_HEADER ==
            "selection_id,process_run_id,selection_seq,session_id,tap_wall_ms,tap_elapsed_realtime_ms," +
            "result_wall_ms,result_elapsed_realtime_ms,app_id,package_name,class_name,user_serial," +
            "launch_result,failure_category,timezone_id,utc_offset_ms,boot_count"
    ) { "launch_events.csv header mismatch: ${CollectorSchema.LAUNCH_EVENTS_HEADER}" }

    requireCheck(
        CollectorSchema.CATALOGUE_HISTORY_HEADER ==
            "history_id,catalogue_seq,effective_wall_ms,effective_elapsed_realtime_ms,change_type," +
            "app_id,package_name,class_name,user_serial,historical_label,is_launchable,timezone_id," +
            "utc_offset_ms,boot_count,gap_note"
    ) { "catalogue_history.csv header mismatch: ${CollectorSchema.CATALOGUE_HISTORY_HEADER}" }

    requireCheck(
        CollectorSchema.IMPORT_LOG_HEADER ==
            "import_batch_id,query_start_wall_ms,query_end_wall_ms,attempt_wall_ms," +
            "attempt_elapsed_realtime_ms,timezone_id,utc_offset_ms,boot_count,status," +
            "failure_category,raw_count,inserted_count,deduplicated_count,gap_notes"
    ) { "import_log.csv header mismatch: ${CollectorSchema.IMPORT_LOG_HEADER}" }
}

private fun checkSchemaDdlTablesKeysAndColumnOrder() {
    requireCheck(CollectorSchema.ALL_TABLE_NAMES.size == 7) { "Expected 7 SQLite tables" }
    requireCheck(CollectorSchema.ALL_EXPORT_CSV_FILES.size == 5) { "Expected 5 CSV export files" }

    val metaCols = extractDdlColumnNames(CollectorSchema.CREATE_COLLECTOR_META_SQL)
    requireCheck(metaCols == listOf("key", "value")) { "collector_meta columns mismatch: $metaCols" }
    requireCheck(CollectorSchema.CREATE_COLLECTOR_META_SQL.contains("key TEXT PRIMARY KEY")) {
        "collector_meta missing primary key"
    }

    val gapCols = extractDdlColumnNames(CollectorSchema.CREATE_SESSION_GAPS_SQL)
    requireCheck(
        gapCols == listOf(
            "gap_id", "process_run_id", "session_id", "wall_ms", "elapsed_realtime_ms",
            "instance_id", "reason", "timezone_id", "utc_offset_ms", "boot_count"
        )
    ) { "session_gaps columns mismatch: $gapCols" }

    requireCheck(extractDdlColumnNames(CollectorSchema.CREATE_USAGE_EVENTS_SQL) == CollectorSchema.USAGE_EVENTS_COLUMNS) {
        "usage_events DDL column order mismatch"
    }
    requireCheck(CollectorSchema.CREATE_USAGE_EVENTS_SQL.contains("dedup_key TEXT NOT NULL UNIQUE")) {
        "usage_events missing UNIQUE dedup_key"
    }
    requireCheck(!CollectorSchema.CREATE_USAGE_EVENTS_SQL.contains("event_elapsed_realtime_ms INTEGER NOT NULL")) {
        "event_elapsed_realtime_ms must stay nullable"
    }

    requireCheck(extractDdlColumnNames(CollectorSchema.CREATE_HOME_SESSIONS_SQL) == CollectorSchema.HOME_SESSIONS_COLUMNS) {
        "home_sessions DDL column order mismatch"
    }
    requireCheck(CollectorSchema.CREATE_HOME_SESSIONS_SQL.contains("session_id TEXT PRIMARY KEY")) {
        "home_sessions missing primary key"
    }

    requireCheck(extractDdlColumnNames(CollectorSchema.CREATE_LAUNCH_EVENTS_SQL) == CollectorSchema.LAUNCH_EVENTS_COLUMNS) {
        "launch_events DDL column order mismatch"
    }
    requireCheck(CollectorSchema.CREATE_LAUNCH_EVENTS_SQL.contains("selection_id TEXT PRIMARY KEY")) {
        "launch_events missing primary key"
    }
    requireCheck(!CollectorSchema.CREATE_LAUNCH_EVENTS_SQL.contains("FOREIGN KEY")) {
        "launch_events must NOT reject orphan session_id via FK"
    }
    requireCheck(CollectorSchema.INDEX_STATEMENTS.any { it.contains("idx_launch_events_session_id") }) {
        "Missing launch_events(session_id) index"
    }

    requireCheck(extractDdlColumnNames(CollectorSchema.CREATE_CATALOGUE_HISTORY_SQL) == CollectorSchema.CATALOGUE_HISTORY_COLUMNS) {
        "catalogue_history DDL column order mismatch"
    }
    requireCheck(CollectorSchema.INDEX_STATEMENTS.any { it.contains("idx_catalogue_history_seq_app") }) {
        "Missing catalogue_history(catalogue_seq, app_id) index"
    }

    requireCheck(extractDdlColumnNames(CollectorSchema.CREATE_IMPORT_LOG_SQL) == CollectorSchema.IMPORT_LOG_COLUMNS) {
        "import_log DDL column order mismatch"
    }
    requireCheck(CollectorSchema.CREATE_IMPORT_LOG_SQL.contains("import_batch_id TEXT PRIMARY KEY")) {
        "import_log missing primary key"
    }
}

private fun checkRfc4180EscapingAndVerbatimPreservation() {
    requireCheck(CsvExporter.formatField(null) == "") { "null must serialize as unquoted empty" }
    requireCheck(CsvExporter.formatField("") == "\"\"") { "non-null empty string must serialize as quoted empty" }
    requireCheck(CsvExporter.formatField("plain") == "plain") { "plain field should remain unquoted" }
    requireCheck(CsvExporter.formatField("a,b") == "\"a,b\"") { "comma must be quoted" }
    requireCheck(CsvExporter.formatField("a\"b") == "\"a\"\"b\"") { "double quote must be doubled and quoted" }
    requireCheck(CsvExporter.formatField("line1\nline2") == "\"line1\nline2\"") { "embedded LF must be quoted" }
    requireCheck(CsvExporter.formatField("line1\r\nline2") == "\"line1\r\nline2\"") { "embedded CRLF must be quoted" }
    requireCheck(CsvExporter.formatField(" lead") == "\" lead\"") { "leading space must be quoted" }
    requireCheck(CsvExporter.formatField("trail ") == "\"trail \"") { "trailing space must be quoted" }

    val unicode = "日本語 · Café · ऐप · 🚀"
    requireCheck(CsvExporter.formatField(unicode) == unicode) { "Unicode label must be preserved verbatim" }

    val formula = "=cmd|' /C calc'!A0"
    requireCheck(CsvExporter.formatField(formula) == formula) { "Formula-like string must be preserved verbatim" }
    requireCheck(CsvExporter.formatField("+SUM(1,2)") == "\"+SUM(1,2)\"") { "Formula with comma must be quoted verbatim" }

    requireCheck(CsvExporter.formatField(Long.MIN_VALUE.toString()) == "-9223372036854775808") {
        "Long.MIN_VALUE must serialize exactly"
    }
    requireCheck(CsvExporter.formatField(Long.MAX_VALUE.toString()) == "9223372036854775807") {
        "Long.MAX_VALUE must serialize exactly"
    }

    val tricky = listOf(null, "", "a,b", "x\"y", "l1\nl2", "c1\r\nc2", " sp ", unicode, formula, Long.MIN_VALUE.toString())
    val encoded = CsvExporter.formatRow(tricky)
    requireCheck(encoded.endsWith(CsvExporter.CRLF)) { "Row must end with CRLF" }
    val parsed = parseRfc4180Rows(encoded)
    requireCheck(parsed.size == 1) { "Expected 1 parsed row" }
    requireCheck(
        parsed[0] == listOf("", "", "a,b", "x\"y", "l1\nl2", "c1\r\nc2", " sp ", unicode, formula, Long.MIN_VALUE.toString())
    ) { "RFC-4180 round-trip mismatch: ${parsed[0]}" }
}

private fun checkNullDisciplineAcrossAllExports() {
    val usageRow = UsageEventRow(
        localEventId = 1L,
        importBatchId = "imp:run1:1",
        originalOrderIndex = 0,
        eventWallMs = 1_700_000_000_000L,
        eventElapsedRealtimeMs = null,
        eventType = 1,
        packageName = "com.example.app",
        className = null,
        timezoneId = "Asia/Kolkata",
        utcOffsetMs = 19_800_000,
        dedupKey = "1700000000000|1|com.example.app||0"
    )
    val usageWriter = StringWriter()
    val usageResult = CsvExporter.exportUsageEvents(usageWriter, sequenceOf(usageRow), expectedRowCount = 1L)
    val usageParsed = parseRfc4180Rows(usageWriter.toString())
    requireCheck(usageParsed[0] == CollectorSchema.USAGE_EVENTS_COLUMNS) { "Usage CSV header mismatch" }
    requireCheck(usageParsed[1][4] == "") { "event_elapsed_realtime_ms must serialize empty" }
    requireCheck(usageParsed[1][7] == "") { "null class_name must serialize empty" }
    requireCheck(!usageWriter.toString().contains("null")) { "Literal 'null' must never appear in usage CSV" }

    val sessionRow = HomeSessionRow(
        sessionId = CollectorSchema.formatSessionId("run1", 1L),
        processRunId = "run1",
        sessionSeq = 1L,
        entryWallMs = 1000L,
        entryElapsedRealtimeMs = 500L,
        exitWallMs = null,
        exitElapsedRealtimeMs = null,
        terminationReason = null,
        gapFlag = null,
        timezoneId = "UTC",
        utcOffsetMs = 0,
        bootCount = null,
        prevAppId = null,
        prevAppPackage = null,
        prevAppClass = null,
        prevAppEventWallMs = null,
        prevAppAgeMs = null,
        contextStatus = null,
        exclusionPolicyVersion = null,
        catalogueSeq = null,
        entryInstanceId = 1,
        exitInstanceId = null
    )
    val sessionWriter = StringWriter()
    val sessionResult = CsvExporter.exportHomeSessions(sessionWriter, sequenceOf(sessionRow), expectedRowCount = 1L)
    val sessionRaw = sessionWriter.toString()
    val sessionParsed = parseRfc4180Rows(sessionRaw)
    requireCheck(sessionParsed[0] == CollectorSchema.HOME_SESSIONS_COLUMNS) { "Session CSV header mismatch" }
    for (idx in listOf(5, 6, 7, 8, 11, 12, 13, 14, 15, 16, 17, 18, 19, 21)) {
        requireCheck(sessionParsed[1][idx] == "") { "Session nullable col $idx must be empty" }
    }
    requireCheck(!sessionRaw.contains("null")) { "Literal 'null' must never appear in session CSV" }

    val launchRow = LaunchEventRow(
        selectionId = CollectorSchema.formatSelectionId("run1", 1L),
        processRunId = "run1",
        selectionSeq = 1L,
        sessionId = null,
        tapWallMs = 2000L,
        tapElapsedRealtimeMs = 600L,
        resultWallMs = 2020L,
        resultElapsedRealtimeMs = 620L,
        appId = "com.example.x/com.example.x.Main@u_unknown",
        packageName = "com.example.x",
        className = "com.example.x.Main",
        userSerial = -1L,
        launchResult = "requested",
        failureCategory = null,
        timezoneId = "UTC",
        utcOffsetMs = 0,
        bootCount = null
    )
    val launchWriter = StringWriter()
    val launchResult = CsvExporter.exportLaunchEvents(launchWriter, sequenceOf(launchRow), expectedRowCount = 1L)
    val launchParsed = parseRfc4180Rows(launchWriter.toString())
    requireCheck(launchParsed[0] == CollectorSchema.LAUNCH_EVENTS_COLUMNS) { "Launch CSV header mismatch" }
    requireCheck(launchParsed[1][3] == "") { "Orphan nullable session_id must serialize empty" }
    requireCheck(launchParsed[1][11] == "") { "Negative/unknown user_serial must serialize empty" }
    requireCheck(launchParsed[1][13] == "") { "failure_category must serialize empty when requested" }
    requireCheck(launchParsed[1][16] == "") { "null boot_count must serialize empty" }

    val gapCatRow = CatalogueHistoryRow(
        historyId = 1L,
        catalogueSeq = 1L,
        effectiveWallMs = 3000L,
        effectiveElapsedRealtimeMs = 700L,
        changeType = "GAP",
        appId = "__gap__",
        packageName = "",
        className = "",
        userSerial = null,
        historicalLabel = "",
        isLaunchable = null,
        timezoneId = "UTC",
        utcOffsetMs = 0,
        bootCount = null,
        gapNote = "profilesUnavailable"
    )
    val catWriter = StringWriter()
    val catResult = CsvExporter.exportCatalogueHistory(catWriter, sequenceOf(gapCatRow), expectedRowCount = 1L)
    val catRaw = catWriter.toString()
    val catParsed = parseRfc4180Rows(catRaw)
    requireCheck(catParsed[0] == CollectorSchema.CATALOGUE_HISTORY_COLUMNS) { "Catalogue CSV header mismatch" }
    requireCheck(catParsed[1][8] == "") { "null user_serial on GAP must be empty" }
    requireCheck(catParsed[1][10] == "") { "null is_launchable on GAP must be empty" }
    requireCheck(catParsed[1][13] == "") { "null boot_count on GAP must be empty" }
    requireCheck(catRaw.contains(",\"\",\"\",,\"\",,")) {
        "Expected quoted empty strings distinct from unquoted NULLs in GAP row: $catRaw"
    }

    val importRow = ImportLogRow(
        importBatchId = "imp:run1:1",
        queryStartWallMs = 100L,
        queryEndWallMs = 500L,
        attemptWallMs = 550L,
        attemptElapsedRealtimeMs = 50L,
        timezoneId = "UTC",
        utcOffsetMs = 0,
        bootCount = null,
        status = "permissionDenied",
        failureCategory = null,
        rawCount = 0,
        insertedCount = 0,
        deduplicatedCount = 0,
        gapNotes = "usageAccessDenied"
    )
    val importWriter = StringWriter()
    val importResult = CsvExporter.exportImportLog(importWriter, sequenceOf(importRow), expectedRowCount = 1L)
    val importParsed = parseRfc4180Rows(importWriter.toString())
    requireCheck(importParsed[0] == CollectorSchema.IMPORT_LOG_COLUMNS) { "Import log CSV header mismatch" }
    requireCheck(importParsed[1][7] == "") { "null boot_count on import_log must be empty" }
    requireCheck(importParsed[1][9] == "") { "null failure_category on import_log must be empty" }

    val verifiedUsage = CsvExporter.verifyWrittenStream(usageResult) {
        ByteArrayInputStream(usageWriter.toString().toByteArray(Charsets.UTF_8))
    }
    val verifiedSession = CsvExporter.verifyWrittenStream(sessionResult) {
        ByteArrayInputStream(sessionRaw.toByteArray(Charsets.UTF_8))
    }
    val verifiedLaunch = CsvExporter.verifyWrittenStream(launchResult) {
        ByteArrayInputStream(launchWriter.toString().toByteArray(Charsets.UTF_8))
    }
    val verifiedCat = CsvExporter.verifyWrittenStream(catResult) {
        ByteArrayInputStream(catRaw.toByteArray(Charsets.UTF_8))
    }
    val verifiedImport = CsvExporter.verifyWrittenStream(importResult) {
        ByteArrayInputStream(importWriter.toString().toByteArray(Charsets.UTF_8))
    }

    val summary = CsvExporter.verifyExportParity(
        files = listOf(verifiedUsage, verifiedSession, verifiedLaunch, verifiedCat, verifiedImport),
        expectedCounts = mapOf(
            CollectorSchema.CSV_USAGE_EVENTS to 1L,
            CollectorSchema.CSV_HOME_SESSIONS to 1L,
            CollectorSchema.CSV_LAUNCH_EVENTS to 1L,
            CollectorSchema.CSV_CATALOGUE_HISTORY to 1L,
            CollectorSchema.CSV_IMPORT_LOG to 1L
        )
    )
    requireCheck(summary.parityVerified) { "Expected verified parity summary" }
    requireCheck(summary.files.all { it.readBackVerified }) { "All files must report readBackVerified=true" }
    requireCheck(summary.totalRowsWritten == 5L) { "Expected 5 total rows" }
    requireCheck(summary.schemaVersion == 1 && summary.exportFormatVersion == "1") {
        "Expected schema=1 and format=\"1\""
    }
    requireCheck(usageResult.sha256Hex == CsvExporter.sha256Hex(usageWriter.toString())) {
        "SHA-256 mismatch for usage_events.csv"
    }
}

private fun checkParityFailureDetectionAndInvariants() {
    val writer = StringWriter()
    expectThrows("row count mismatch must throw ExportParityException") {
        CsvExporter.exportUsageEvents(
            writer = writer,
            rows = emptySequence(),
            expectedRowCount = 1L
        )
    }

    val realDigest = CsvExporter.sha256Hex("test")
    val unverifiedResult = ExportFileResult(
        fileName = CollectorSchema.CSV_USAGE_EVENTS,
        rowCount = 2L,
        sha256Hex = realDigest
    )
    val validResult = unverifiedResult.copy(
        readBackVerified = true,
        actualRowCount = 2L,
        actualSha256Hex = realDigest
    )
    expectThrows("unverified result (readBackVerified=false) rejected in verifyExportParity") {
        CsvExporter.verifyExportParity(
            files = listOf(unverifiedResult),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("missing actualRowCount rejected even if readBackVerified=true") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult.copy(actualRowCount = null)),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("mismatched actualRowCount rejected") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult.copy(actualRowCount = 1L)),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("missing actualSha256Hex rejected even if readBackVerified=true") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult.copy(actualSha256Hex = null)),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("mismatched actualSha256Hex rejected") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult.copy(actualSha256Hex = CsvExporter.sha256Hex("other"))),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("missing files in verifyExportParity") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L)
        )
    }
    expectThrows("count mismatch in verifyExportParity") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 3L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("invalid sha256 in verifyExportParity") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult.copy(sha256Hex = "BADHASH")),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }
    expectThrows("wrong schema version in verifyExportParity") {
        CsvExporter.verifyExportParity(
            files = listOf(validResult.copy(schemaVersion = 99)),
            expectedCounts = mapOf(CollectorSchema.CSV_USAGE_EVENTS to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_USAGE_EVENTS)
        )
    }

    val validCounts = UsageImportCounts(rawCount = 10, insertedCount = 7, deduplicatedCount = 3)
    requireCheck(validCounts.rawCount == validCounts.insertedCount + validCounts.deduplicatedCount) {
        "UsageImportCounts invariant check"
    }
    expectThrows("raw != inserted + deduplicated") {
        UsageImportCounts(rawCount = 10, insertedCount = 7, deduplicatedCount = 2)
    }
    expectThrows("invalid termination reason") {
        CollectorSchema.validateTerminationReason("screenOff")
    }
    expectThrows("requested launch with failure category") {
        CollectorSchema.validateLaunchOutcome("requested", "targetNotFound")
    }
    expectThrows("failed launch without failure category") {
        CollectorSchema.validateLaunchOutcome("failed", null)
    }
    expectThrows("GAP with non-null is_launchable") {
        CollectorSchema.validateCatalogueRow("GAP", 1)
    }
    expectThrows("REMOVED with is_launchable=1") {
        CollectorSchema.validateCatalogueRow("REMOVED", 1)
    }
    expectThrows("invalid import status") {
        CollectorSchema.validateImportStatus("ok")
    }
}

private fun checkSha256AndMultiRowUtf8Digest() {
    val sampleRows = sequenceOf(
        CatalogueHistoryRow(
            historyId = 1L,
            catalogueSeq = 1L,
            effectiveWallMs = 100L,
            effectiveElapsedRealtimeMs = 10L,
            changeType = "INITIAL",
            appId = "com.example.a/com.example.a.Main@u0",
            packageName = "com.example.a",
            className = "com.example.a.Main",
            userSerial = 0L,
            historicalLabel = "Alpha, \"The\" App\n日本語",
            isLaunchable = 1,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            gapNote = null
        ),
        CatalogueHistoryRow(
            historyId = 2L,
            catalogueSeq = 1L,
            effectiveWallMs = 100L,
            effectiveElapsedRealtimeMs = 10L,
            changeType = "INITIAL",
            appId = "com.example.b/com.example.b.Main@u_unknown",
            packageName = "com.example.b",
            className = "com.example.b.Main",
            userSerial = null,
            historicalLabel = "=HYPERLINK(\"http://example.invalid\")",
            isLaunchable = 1,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            gapNote = "profileSerialUnknown"
        )
    )
    val writer = StringWriter()
    val res = CsvExporter.exportCatalogueHistory(writer, sampleRows, expectedRowCount = 2L)
    val text = writer.toString()
    requireCheck(res.rowCount == 2L) { "Expected 2 rows" }
    requireCheck(res.sha256Hex == CsvExporter.sha256Hex(text)) { "UTF-8 SHA-256 mismatch" }
    val parsed = parseRfc4180Rows(text)
    requireCheck(parsed.size == 3) { "Expected header + 2 rows" }
    requireCheck(parsed[1][9] == "Alpha, \"The\" App\n日本語") { "Unicode+quote+newline round-trip failed" }
    requireCheck(parsed[2][8] == "") { "Null user_serial must remain empty" }
    requireCheck(parsed[2][9] == "=HYPERLINK(\"http://example.invalid\")") { "Formula string altered" }
}

private fun checkPureKotlinIdAndSerialHelpers() {
    requireCheck(CollectorSchema.formatSessionId("uuid-a", 1L) == "uuid-a:1") { "sessionId format mismatch" }
    requireCheck(CollectorSchema.formatSelectionId("uuid-a", 2L) == "uuid-a:2") { "selectionId format mismatch" }
    requireCheck(CollectorSchema.normalizeUserSerial(0L) == 0L) { "serial 0 must be kept" }
    requireCheck(CollectorSchema.normalizeUserSerial(10L) == 10L) { "positive serial must be kept" }
    requireCheck(CollectorSchema.normalizeUserSerial(-1L) == null) { "negative serial must normalize to null" }
    requireCheck(CollectorSchema.normalizeUserSerial(null) == null) { "null serial must stay null" }
    expectThrows("sessionSeq 0 rejected") { CollectorSchema.formatSessionId("uuid-a", 0L) }
    expectThrows("blank processRunId rejected") { CollectorSchema.formatSelectionId(" ", 1L) }
}

private fun checkV08ReadBackVerificationAndRfc4180StreamingParser() {
    val zeroDigest = "0".repeat(64)

    // 1. Valid RFC-4180 UTF-8 CSV with embedded CRLF, LF, CR, commas, doubled quotes, Unicode, and NULLs.
    val trickyRows = listOf(
        CatalogueHistoryRow(
            historyId = 1L,
            catalogueSeq = 1L,
            effectiveWallMs = 1000L,
            effectiveElapsedRealtimeMs = 100L,
            changeType = "INITIAL",
            appId = "com.example.tricky/com.example.tricky.Main@u0",
            packageName = "com.example.tricky",
            className = "com.example.tricky.Main",
            userSerial = 0L,
            historicalLabel = "Line1\r\nLine2\nLine3\r\"Quoted\", 日本語 · ऐप · 🚀",
            isLaunchable = 1,
            timezoneId = "Asia/Kolkata",
            utcOffsetMs = 19_800_000,
            bootCount = 4,
            gapNote = null
        ),
        CatalogueHistoryRow(
            historyId = 2L,
            catalogueSeq = 1L,
            effectiveWallMs = 1000L,
            effectiveElapsedRealtimeMs = 100L,
            changeType = "GAP",
            appId = "__gap__",
            packageName = "",
            className = "",
            userSerial = null,
            historicalLabel = "",
            isLaunchable = null,
            timezoneId = "UTC",
            utcOffsetMs = 0,
            bootCount = null,
            gapNote = "profileReadFailed:10"
        )
    )
    val catWriter = StringWriter()
    val written = CsvExporter.exportCatalogueHistory(
        writer = catWriter,
        rows = trickyRows.asSequence(),
        expectedRowCount = 2L
    )
    val csvBytes = catWriter.toString().toByteArray(Charsets.UTF_8)

    // Streaming RFC-4180 record count (header + 2 records = 3), strictly less than raw newline count (6).
    val rawNewlineCount = csvBytes.count { it == '\n'.code.toByte() }
    requireCheck(rawNewlineCount > 3) { "Fixture should contain embedded newlines, got $rawNewlineCount" }
    val streamedRecords = CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream(csvBytes))
    requireCheck(streamedRecords == 3L) {
        "Expected 3 RFC-4180 records (header + 2 data rows), got $streamedRecords"
    }

    // Read-back verification passes and populates readBackVerified, actualRowCount, actualSha256Hex.
    requireCheck(!written.readBackVerified && written.actualRowCount == null && written.actualSha256Hex == null) {
        "writeTable must not mark readBackVerified before actual read-back"
    }
    val verified = CsvExporter.verifyWrittenStream(written) {
        ByteArrayInputStream(csvBytes)
    }
    requireCheck(verified.readBackVerified) { "Expected readBackVerified=true" }
    requireCheck(verified.actualRowCount == 2L) { "Expected header-excluded actualRowCount=2, got ${verified.actualRowCount}" }
    requireCheck(verified.actualSha256Hex == written.sha256Hex) { "Expected matching actualSha256Hex" }
    val verifiedSummary = CsvExporter.verifyExportParity(
        files = listOf(verified),
        expectedCounts = mapOf(CollectorSchema.CSV_CATALOGUE_HISTORY to 2L),
        expectedFileNames = setOf(CollectorSchema.CSV_CATALOGUE_HISTORY)
    )
    requireCheck(verifiedSummary.parityVerified && verifiedSummary.totalRowsWritten == 2L) {
        "Expected verified ExportSummary for tricky RFC-4180 stream"
    }

    // 2. Empty/discarded output stream rejected.
    requireCheck(CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream(ByteArray(0))) == 0L) {
        "Empty stream must report 0 RFC-4180 records"
    }
    expectThrows("discarded empty output stream must throw ExportParityException") {
        CsvExporter.verifyWrittenStream(written) {
            ByteArrayInputStream(ByteArray(0))
        }
    }

    // 3. Header-only (0 data rows) valid CSV passes read-back verification.
    val emptyCatWriter = StringWriter()
    val emptyWritten = CsvExporter.exportCatalogueHistory(
        writer = emptyCatWriter,
        rows = emptySequence(),
        expectedRowCount = 0L
    )
    val emptyBytes = emptyCatWriter.toString().toByteArray(Charsets.UTF_8)
    requireCheck(CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream(emptyBytes)) == 1L) {
        "Header-only stream must report 1 RFC-4180 record"
    }
    val emptyVerified = CsvExporter.verifyWrittenStream(emptyWritten) { ByteArrayInputStream(emptyBytes) }
    requireCheck(emptyVerified.readBackVerified && emptyVerified.actualRowCount == 0L) {
        "Header-only stream must verify with actualRowCount=0"
    }

    // 4. Fabricated 64-zero digest rejected in both verifyWrittenStream and verifyExportParity.
    expectThrows("fabricated 64-zero digest rejected in verifyWrittenStream") {
        CsvExporter.verifyWrittenStream(written.copy(sha256Hex = zeroDigest)) {
            ByteArrayInputStream(csvBytes)
        }
    }
    expectThrows("fabricated 64-zero digest rejected in verifyExportParity") {
        CsvExporter.verifyExportParity(
            files = listOf(
                verified.copy(
                    sha256Hex = zeroDigest,
                    actualSha256Hex = zeroDigest
                )
            ),
            expectedCounts = mapOf(CollectorSchema.CSV_CATALOGUE_HISTORY to 2L),
            expectedFileNames = setOf(CollectorSchema.CSV_CATALOGUE_HISTORY)
        )
    }

    // 5. Single-byte corruption anywhere in read-back bytes rejected.
    val corruptedData = csvBytes.copyOf()
    val targetIdx = corruptedData.indexOf('I'.code.toByte())
    requireCheck(targetIdx >= 0) { "Could not locate test byte to corrupt" }
    corruptedData[targetIdx] = 'J'.code.toByte()
    expectThrows("single-byte data corruption must throw ExportParityException") {
        CsvExporter.verifyWrittenStream(written) {
            ByteArrayInputStream(corruptedData)
        }
    }

    // 6. Invalid UTF-8 byte sequence rejected.
    val badUtf8 = csvBytes.copyOf()
    val utf8Idx = badUtf8.size - 3
    badUtf8[utf8Idx] = 0xFF.toByte()
    expectThrows("invalid UTF-8 byte must throw ExportParityException") {
        CsvExporter.verifyWrittenStream(written) {
            ByteArrayInputStream(badUtf8)
        }
    }

    // 7. Truncated stream (missing trailing CRLF) rejected.
    val truncatedBytes = csvBytes.copyOfRange(0, csvBytes.size - 2)
    expectThrows("truncated stream missing trailing CRLF must throw ExportParityException") {
        CsvExporter.verifyWrittenStream(written) {
            ByteArrayInputStream(truncatedBytes)
        }
    }

    // 8. Header mismatch & wrong record count rejected.
    val wrongHeaderCsv = (CollectorSchema.CATALOGUE_HISTORY_HEADER.replace("history_id", "wrong_id") + CsvExporter.CRLF)
        .toByteArray(Charsets.UTF_8)
    val wrongHeaderMeta = ExportFileResult(
        fileName = CollectorSchema.CSV_CATALOGUE_HISTORY,
        rowCount = 0L,
        sha256Hex = CsvExporter.sha256Hex(String(wrongHeaderCsv, Charsets.UTF_8))
    )
    expectThrows("header mismatch must throw ExportParityException") {
        CsvExporter.verifyWrittenStream(wrongHeaderMeta) {
            ByteArrayInputStream(wrongHeaderCsv)
        }
    }
    expectThrows("record count mismatch must throw ExportParityException") {
        CsvExporter.verifyWrittenStream(written.copy(rowCount = 1L)) {
            ByteArrayInputStream(csvBytes)
        }
    }

    // 9. Stream open error wrapped cleanly without leaking internal exception message.
    var openErrorMsg = ""
    try {
        CsvExporter.verifyWrittenStream(written) {
            throw IOException("sensitive-internal-path")
        }
    } catch (e: ExportParityException) {
        openErrorMsg = e.message.orEmpty()
    }
    requireCheck(openErrorMsg.isNotEmpty() && !openErrorMsg.contains("sensitive-internal-path")) {
        "Open error must throw ExportParityException without leaking exception text: $openErrorMsg"
    }

    // 10. Malformed RFC-4180 cases rejected by parseRfc4180RecordCount.
    expectThrows("unterminated quote rejected") {
        CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream("a,\"b\r\n".toByteArray(Charsets.UTF_8)))
    }
    expectThrows("bare LF outside quotes rejected") {
        CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream("a,b\n".toByteArray(Charsets.UTF_8)))
    }
    expectThrows("bare CR outside quotes rejected") {
        CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream("a,b\rc\r\n".toByteArray(Charsets.UTF_8)))
    }
    expectThrows("unexpected quote in unquoted field rejected") {
        CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream("a,b\"c\r\n".toByteArray(Charsets.UTF_8)))
    }
    expectThrows("missing trailing CRLF rejected") {
        CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream("a,b".toByteArray(Charsets.UTF_8)))
    }
    expectThrows("unexpected char after closing quote rejected") {
        CsvExporter.parseRfc4180RecordCount(ByteArrayInputStream("\"a\"x\r\n".toByteArray(Charsets.UTF_8)))
    }
}

fun main() {
    val checks = listOf(
        "versionConstantsAndExactHeaders" to ::checkVersionConstantsAndExactHeaders,
        "schemaDdlTablesKeysAndColumnOrder" to ::checkSchemaDdlTablesKeysAndColumnOrder,
        "rfc4180EscapingAndVerbatimPreservation" to ::checkRfc4180EscapingAndVerbatimPreservation,
        "nullDisciplineAcrossAllExports" to ::checkNullDisciplineAcrossAllExports,
        "parityFailureDetectionAndInvariants" to ::checkParityFailureDetectionAndInvariants,
        "sha256AndMultiRowUtf8Digest" to ::checkSha256AndMultiRowUtf8Digest,
        "pureKotlinIdAndSerialHelpers" to ::checkPureKotlinIdAndSerialHelpers,
        "v08ReadBackVerificationAndRfc4180StreamingParser" to ::checkV08ReadBackVerificationAndRfc4180StreamingParser
    )
    for ((name, check) in checks) {
        try {
            check()
        } catch (e: Throwable) {
            throw AssertionError("CollectorStorageCheck failed [$name]: ${e.message}", e)
        }
    }
    println("CollectorStorageChecks: PASS (${checks.size} checks)")
}
