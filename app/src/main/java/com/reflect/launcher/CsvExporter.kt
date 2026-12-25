package com.reflect.launcher

import java.io.Writer
import java.security.MessageDigest

/**
 * Thrown loudly when exported CSV row counts, filenames, versions, or SHA-256
 * hashes fail parity verification against the DB snapshot.
 */
internal class ExportParityException(message: String) : IllegalStateException(message)

internal data class ExportFileResult(
    val fileName: String,
    val rowCount: Long,
    val sha256Hex: String,
    val schemaVersion: Int = CollectorSchema.SCHEMA_VERSION,
    val exportFormatVersion: String = CollectorSchema.EXPORT_FORMAT_VERSION
)

internal data class ExportSummary(
    val files: List<ExportFileResult>,
    val expectedCounts: Map<String, Long>,
    val schemaVersion: Int = CollectorSchema.SCHEMA_VERSION,
    val exportFormatVersion: String = CollectorSchema.EXPORT_FORMAT_VERSION,
    val parityVerified: Boolean = true,
    val totalRowsWritten: Long = files.sumOf { it.rowCount }
)

/**
 * Strict RFC-4180 UTF-8 (no BOM) CSV exporter using CRLF (`\r\n`) record terminators.
 *
 * Pure Kotlin (zero Android imports, JVM-testable).
 *
 * Null & identity discipline:
 * - SQL `NULL` values serialize as empty unquoted fields (never `"null"`, never `"0"`).
 * - Non-null empty strings `""` serialize as `""` (RFC-4180 quoted empty) to distinguish
 *   them from `NULL` in raw text while still parsing as empty string in CSV readers.
 * - Fields containing `,`, `"`, `\r`, `\n`, or leading/trailing whitespace are double-quoted
 *   with internal `"` doubled (`""`).
 * - Unicode strings and raw research labels/identifiers (including formula-like prefixes
 *   such as `=`, `+`, `-`, `@`) are preserved verbatim without stripping or prefix mutation.
 *   These exports are raw research artifacts for programmatic ingestion, not interactive
 *   spreadsheet scripts.
 *
 * Callers providing a [Writer] MUST encode as UTF-8 so SHA-256 matches exact file bytes.
 */
internal object CsvExporter {
    const val CRLF: String = "\r\n"

    fun formatField(value: String?): String {
        if (value == null) return ""
        if (value.isEmpty()) return "\"\""
        val needsQuoting = value.first().isWhitespace() ||
            value.last().isWhitespace() ||
            value.any { ch -> ch == ',' || ch == '"' || ch == '\r' || ch == '\n' }
        if (!needsQuoting) return value
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            if (ch == '"') {
                sb.append("\"\"")
            } else {
                sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun formatRow(fields: List<String?>): String {
        val sb = StringBuilder()
        for (i in fields.indices) {
            if (i > 0) sb.append(',')
            sb.append(formatField(fields[i]))
        }
        sb.append(CRLF)
        return sb.toString()
    }

    fun formatHeader(columns: List<String>): String = formatRow(columns)

    fun toUsageEventFields(row: UsageEventRow): List<String?> = listOf(
        row.localEventId?.toString(),
        row.importBatchId,
        row.originalOrderIndex.toString(),
        row.eventWallMs.toString(),
        row.eventElapsedRealtimeMs?.toString(),
        row.eventType.toString(),
        row.packageName,
        row.className,
        row.timezoneId,
        row.utcOffsetMs.toString(),
        row.dedupKey
    )

    fun toHomeSessionFields(row: HomeSessionRow): List<String?> = listOf(
        row.sessionId,
        row.processRunId,
        row.sessionSeq.toString(),
        row.entryWallMs.toString(),
        row.entryElapsedRealtimeMs.toString(),
        row.exitWallMs?.toString(),
        row.exitElapsedRealtimeMs?.toString(),
        row.terminationReason,
        row.gapFlag,
        row.timezoneId,
        row.utcOffsetMs.toString(),
        row.bootCount?.toString(),
        row.prevAppId,
        row.prevAppPackage,
        row.prevAppClass,
        row.prevAppEventWallMs?.toString(),
        row.prevAppAgeMs?.toString(),
        row.contextStatus,
        row.exclusionPolicyVersion,
        row.catalogueSeq?.toString(),
        row.entryInstanceId.toString(),
        row.exitInstanceId?.toString()
    )

    fun toLaunchEventFields(row: LaunchEventRow): List<String?> = listOf(
        row.selectionId,
        row.processRunId,
        row.selectionSeq.toString(),
        row.sessionId,
        row.tapWallMs.toString(),
        row.tapElapsedRealtimeMs.toString(),
        row.resultWallMs.toString(),
        row.resultElapsedRealtimeMs.toString(),
        row.appId,
        row.packageName,
        row.className,
        CollectorSchema.normalizeUserSerial(row.userSerial)?.toString(),
        row.launchResult,
        row.failureCategory,
        row.timezoneId,
        row.utcOffsetMs.toString(),
        row.bootCount?.toString()
    )

    fun toCatalogueHistoryFields(row: CatalogueHistoryRow): List<String?> = listOf(
        row.historyId?.toString(),
        row.catalogueSeq.toString(),
        row.effectiveWallMs.toString(),
        row.effectiveElapsedRealtimeMs.toString(),
        row.changeType,
        row.appId,
        row.packageName,
        row.className,
        CollectorSchema.normalizeUserSerial(row.userSerial)?.toString(),
        row.historicalLabel,
        row.isLaunchable?.toString(),
        row.timezoneId,
        row.utcOffsetMs.toString(),
        row.bootCount?.toString(),
        row.gapNote
    )

    fun toImportLogFields(row: ImportLogRow): List<String?> = listOf(
        row.importBatchId,
        row.queryStartWallMs.toString(),
        row.queryEndWallMs.toString(),
        row.attemptWallMs.toString(),
        row.attemptElapsedRealtimeMs.toString(),
        row.timezoneId,
        row.utcOffsetMs.toString(),
        row.bootCount?.toString(),
        row.status,
        row.failureCategory,
        row.rawCount.toString(),
        row.insertedCount.toString(),
        row.deduplicatedCount.toString(),
        row.gapNotes
    )

    fun writeTable(
        fileName: String,
        columns: List<String>,
        writer: Writer,
        expectedRowCount: Long,
        streamRows: (emit: (List<String?>) -> Unit) -> Unit
    ): ExportFileResult {
        val digest = MessageDigest.getInstance("SHA-256")
        var writtenRows = 0L

        fun writeChunk(text: String) {
            val bytes = text.toByteArray(Charsets.UTF_8)
            digest.update(bytes)
            writer.write(text)
        }

        writeChunk(formatHeader(columns))

        streamRows { fields ->
            if (fields.size != columns.size) {
                throw ExportParityException(
                    "Column count mismatch for $fileName: expected ${columns.size}, got ${fields.size}"
                )
            }
            writeChunk(formatRow(fields))
            writtenRows++
        }

        writer.flush()

        if (writtenRows != expectedRowCount) {
            throw ExportParityException(
                "Row count mismatch for $fileName: DB snapshot expected $expectedRowCount, wrote $writtenRows"
            )
        }

        return ExportFileResult(
            fileName = fileName,
            rowCount = writtenRows,
            sha256Hex = bytesToLowerHex(digest.digest()),
            schemaVersion = CollectorSchema.SCHEMA_VERSION,
            exportFormatVersion = CollectorSchema.EXPORT_FORMAT_VERSION
        )
    }

    fun exportUsageEvents(
        writer: Writer,
        rows: Sequence<UsageEventRow>,
        expectedRowCount: Long
    ): ExportFileResult = writeTable(
        fileName = CollectorSchema.CSV_USAGE_EVENTS,
        columns = CollectorSchema.USAGE_EVENTS_COLUMNS,
        writer = writer,
        expectedRowCount = expectedRowCount
    ) { emit ->
        for (row in rows) {
            emit(toUsageEventFields(row))
        }
    }

    fun exportHomeSessions(
        writer: Writer,
        rows: Sequence<HomeSessionRow>,
        expectedRowCount: Long
    ): ExportFileResult = writeTable(
        fileName = CollectorSchema.CSV_HOME_SESSIONS,
        columns = CollectorSchema.HOME_SESSIONS_COLUMNS,
        writer = writer,
        expectedRowCount = expectedRowCount
    ) { emit ->
        for (row in rows) {
            emit(toHomeSessionFields(row))
        }
    }

    fun exportLaunchEvents(
        writer: Writer,
        rows: Sequence<LaunchEventRow>,
        expectedRowCount: Long
    ): ExportFileResult = writeTable(
        fileName = CollectorSchema.CSV_LAUNCH_EVENTS,
        columns = CollectorSchema.LAUNCH_EVENTS_COLUMNS,
        writer = writer,
        expectedRowCount = expectedRowCount
    ) { emit ->
        for (row in rows) {
            emit(toLaunchEventFields(row))
        }
    }

    fun exportCatalogueHistory(
        writer: Writer,
        rows: Sequence<CatalogueHistoryRow>,
        expectedRowCount: Long
    ): ExportFileResult = writeTable(
        fileName = CollectorSchema.CSV_CATALOGUE_HISTORY,
        columns = CollectorSchema.CATALOGUE_HISTORY_COLUMNS,
        writer = writer,
        expectedRowCount = expectedRowCount
    ) { emit ->
        for (row in rows) {
            emit(toCatalogueHistoryFields(row))
        }
    }

    fun exportImportLog(
        writer: Writer,
        rows: Sequence<ImportLogRow>,
        expectedRowCount: Long
    ): ExportFileResult = writeTable(
        fileName = CollectorSchema.CSV_IMPORT_LOG,
        columns = CollectorSchema.IMPORT_LOG_COLUMNS,
        writer = writer,
        expectedRowCount = expectedRowCount
    ) { emit ->
        for (row in rows) {
            emit(toImportLogFields(row))
        }
    }

    fun verifyExportParity(
        files: List<ExportFileResult>,
        expectedCounts: Map<String, Long>,
        expectedFileNames: Set<String> = CollectorSchema.ALL_EXPORT_CSV_FILES.toSet()
    ): ExportSummary {
        val actualNames = files.map { it.fileName }
        if (actualNames.size != actualNames.toSet().size) {
            throw ExportParityException("Duplicate export file entries detected: $actualNames")
        }
        val actualNameSet = actualNames.toSet()
        if (actualNameSet != expectedFileNames) {
            throw ExportParityException(
                "Export file set mismatch: expected $expectedFileNames, got $actualNameSet"
            )
        }
        for (file in files) {
            val expected = expectedCounts[file.fileName]
                ?: throw ExportParityException("Missing expected row count for ${file.fileName}")
            if (file.rowCount != expected) {
                throw ExportParityException(
                    "Row count mismatch for ${file.fileName}: expected $expected, wrote ${file.rowCount}"
                )
            }
            if (!isLowerSha256Hex(file.sha256Hex)) {
                throw ExportParityException("Invalid SHA-256 hex digest for ${file.fileName}")
            }
            if (file.schemaVersion != CollectorSchema.SCHEMA_VERSION) {
                throw ExportParityException(
                    "Schema version mismatch for ${file.fileName}: expected ${CollectorSchema.SCHEMA_VERSION}, got ${file.schemaVersion}"
                )
            }
            if (file.exportFormatVersion != CollectorSchema.EXPORT_FORMAT_VERSION) {
                throw ExportParityException(
                    "Export format version mismatch for ${file.fileName}: expected ${CollectorSchema.EXPORT_FORMAT_VERSION}, got ${file.exportFormatVersion}"
                )
            }
        }
        return ExportSummary(
            files = files,
            expectedCounts = expectedCounts.toMap(),
            schemaVersion = CollectorSchema.SCHEMA_VERSION,
            exportFormatVersion = CollectorSchema.EXPORT_FORMAT_VERSION,
            parityVerified = true
        )
    }

    fun sha256Hex(utf8Text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return bytesToLowerHex(digest.digest(utf8Text.toByteArray(Charsets.UTF_8)))
    }

    private fun isLowerSha256Hex(value: String): Boolean {
        if (value.length != 64) return false
        return value.all { it in '0'..'9' || it in 'a'..'f' }
    }

    private fun bytesToLowerHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }
}
