package com.reflect.launcher

import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.Writer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest

/**
 * Thrown loudly when exported CSV row counts, filenames, versions, or SHA-256
 * hashes fail parity verification against the DB snapshot or written stream.
 */
internal class ExportParityException(message: String) : IllegalStateException(message)

internal data class ExportFileResult(
    val fileName: String,
    val rowCount: Long,
    val sha256Hex: String,
    val schemaVersion: Int = CollectorSchema.SCHEMA_VERSION,
    val exportFormatVersion: String = CollectorSchema.EXPORT_FORMAT_VERSION,
    val readBackVerified: Boolean = false,
    val actualRowCount: Long? = null,
    val actualSha256Hex: String? = null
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

    /**
     * Streaming RFC-4180 UTF-8 record counter.
     *
     * Handles quoted commas, doubled quotes (`""`), and embedded `\r`/`\n`/`\r\n` inside
     * double-quoted fields accurately without buffering the whole file or counting raw newlines.
     * Returns the total RFC-4180 record count in [utf8Stream] (including the header row if
     * present; `0L` for an empty stream). Throws [ExportParityException] on malformed quoting,
     * invalid UTF-8, bare LF/CR outside quotes, or truncated trailing data.
     */
    fun parseRfc4180RecordCount(utf8Stream: InputStream): Long =
        parseRfc4180Stream(
            utf8Stream = utf8Stream,
            captureHeader = false,
            expectedColumnCount = null
        ).totalRecords

    /**
     * Re-reads the actual written destination bytes from [readStream], computes their true
     * SHA-256 digest and header-excluded RFC-4180 data record count in a single streaming pass,
     * and validates non-empty stream, exact header columns, per-row column counts, record count,
     * and SHA-256 match against [expected].
     *
     * Closes the stream returned by [readStream]. Throws [ExportParityException] on any error
     * or mismatch, including missing/empty/truncated streams and fabricated all-zero digests.
     */
    fun verifyWrittenStream(
        expected: ExportFileResult,
        readStream: () -> InputStream
    ): ExportFileResult = verifyWrittenStream(
        expected = expected,
        expectedColumns = expectedColumnsForFile(expected.fileName),
        readStream = readStream
    )

    fun verifyWrittenStream(
        expected: ExportFileResult,
        expectedColumns: List<String>?,
        readStream: () -> InputStream
    ): ExportFileResult {
        if (expected.rowCount < 0L) {
            throw ExportParityException(
                "Invalid negative expected rowCount for ${expected.fileName}: ${expected.rowCount}"
            )
        }
        if (!isLowerSha256Hex(expected.sha256Hex) || expected.sha256Hex == ZERO_SHA256_HEX) {
            throw ExportParityException(
                "Invalid or fabricated expected SHA-256 digest for ${expected.fileName}"
            )
        }
        val columns = expectedColumns
            ?: throw ExportParityException(
                "Unknown export file for header verification: ${expected.fileName}"
            )

        val stream = try {
            readStream()
        } catch (e: ExportParityException) {
            throw e
        } catch (e: Exception) {
            throw ExportParityException(
                "Failed to open read-back stream for ${expected.fileName}: ${e.javaClass.simpleName}"
            )
        }

        val digest = MessageDigest.getInstance("SHA-256")
        val hashingStream = HashingInputStream(stream, digest)
        val parsed = hashingStream.use { input ->
            parseRfc4180Stream(
                utf8Stream = input,
                captureHeader = true,
                expectedColumnCount = columns.size
            )
        }

        if (hashingStream.totalBytes == 0L || parsed.totalRecords == 0L) {
            throw ExportParityException(
                "Read-back stream is empty or missing header for ${expected.fileName}"
            )
        }
        if (parsed.headerFields != columns) {
            throw ExportParityException(
                "Header mismatch for ${expected.fileName}"
            )
        }

        val actualRowCount = parsed.totalRecords - 1L
        val actualSha256Hex = bytesToLowerHex(digest.digest())

        if (actualSha256Hex == ZERO_SHA256_HEX) {
            throw ExportParityException(
                "Rejected fabricated all-zero SHA-256 digest for ${expected.fileName}"
            )
        }
        if (actualRowCount != expected.rowCount) {
            throw ExportParityException(
                "Read-back row count mismatch for ${expected.fileName}: expected ${expected.rowCount}, actual $actualRowCount"
            )
        }
        if (actualSha256Hex != expected.sha256Hex) {
            throw ExportParityException(
                "Read-back SHA-256 mismatch for ${expected.fileName}: expected ${expected.sha256Hex}, actual $actualSha256Hex"
            )
        }

        return expected.copy(
            readBackVerified = true,
            actualRowCount = actualRowCount,
            actualSha256Hex = actualSha256Hex
        )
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
            if (!isLowerSha256Hex(file.sha256Hex) || file.sha256Hex == ZERO_SHA256_HEX) {
                throw ExportParityException("Invalid SHA-256 hex digest for ${file.fileName}")
            }
            if (!file.readBackVerified) {
                throw ExportParityException(
                    "Export file ${file.fileName} was not read-back verified"
                )
            }
            val actualRowCount = file.actualRowCount
                ?: throw ExportParityException(
                    "Missing read-back actualRowCount for ${file.fileName}"
                )
            if (actualRowCount != expected) {
                throw ExportParityException(
                    "Read-back row count mismatch for ${file.fileName}: expected $expected, actual $actualRowCount"
                )
            }
            val actualSha256Hex = file.actualSha256Hex
                ?: throw ExportParityException(
                    "Missing read-back actualSha256Hex for ${file.fileName}"
                )
            if (!isLowerSha256Hex(actualSha256Hex) || actualSha256Hex == ZERO_SHA256_HEX) {
                throw ExportParityException(
                    "Invalid read-back SHA-256 hex digest for ${file.fileName}"
                )
            }
            if (actualSha256Hex != file.sha256Hex) {
                throw ExportParityException(
                    "Read-back SHA-256 mismatch for ${file.fileName}: expected ${file.sha256Hex}, actual $actualSha256Hex"
                )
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

    private const val ZERO_SHA256_HEX =
        "0000000000000000000000000000000000000000000000000000000000000000"

    private const val STATE_START_OF_FIELD = 0
    private const val STATE_IN_UNQUOTED_FIELD = 1
    private const val STATE_IN_QUOTED_FIELD = 2
    private const val STATE_AFTER_CLOSING_QUOTE = 3
    private const val STATE_EXPECT_LF = 4

    private data class ParsedCsvStream(
        val totalRecords: Long,
        val headerFields: List<String>?
    )

    private class HashingInputStream(
        private val delegate: InputStream,
        private val digest: MessageDigest
    ) : InputStream() {
        var totalBytes: Long = 0L
            private set

        override fun read(): Int {
            val value = delegate.read()
            if (value >= 0) {
                digest.update(value.toByte())
                totalBytes++
            }
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val count = delegate.read(b, off, len)
            if (count > 0) {
                digest.update(b, off, count)
                totalBytes += count
            }
            return count
        }

        override fun close() {
            delegate.close()
        }
    }

    private fun expectedColumnsForFile(fileName: String): List<String>? = when (fileName) {
        CollectorSchema.CSV_USAGE_EVENTS -> CollectorSchema.USAGE_EVENTS_COLUMNS
        CollectorSchema.CSV_HOME_SESSIONS -> CollectorSchema.HOME_SESSIONS_COLUMNS
        CollectorSchema.CSV_LAUNCH_EVENTS -> CollectorSchema.LAUNCH_EVENTS_COLUMNS
        CollectorSchema.CSV_CATALOGUE_HISTORY -> CollectorSchema.CATALOGUE_HISTORY_COLUMNS
        CollectorSchema.CSV_IMPORT_LOG -> CollectorSchema.IMPORT_LOG_COLUMNS
        else -> null
    }

    private fun parseRfc4180Stream(
        utf8Stream: InputStream,
        captureHeader: Boolean,
        expectedColumnCount: Int?
    ): ParsedCsvStream {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val reader = InputStreamReader(utf8Stream, decoder)
        val buffer = CharArray(8192)

        var state = STATE_START_OF_FIELD
        var atStartOfRecord = true
        var totalRecords = 0L
        var fieldsInCurrentRecord = 0
        val headerFields: MutableList<String>? = if (captureHeader) mutableListOf() else null
        var currentField: StringBuilder? = if (captureHeader) StringBuilder() else null
        var offset = 0L

        fun finishField() {
            fieldsInCurrentRecord++
            val field = currentField
            if (headerFields != null && field != null && totalRecords == 0L) {
                headerFields.add(field.toString())
                field.setLength(0)
            }
        }

        fun finishRecord() {
            totalRecords++
            if (totalRecords == 1L && captureHeader) {
                currentField = null
            } else if (expectedColumnCount != null && fieldsInCurrentRecord != expectedColumnCount) {
                throw ExportParityException(
                    "CSV column count mismatch at record $totalRecords: expected $expectedColumnCount, got $fieldsInCurrentRecord"
                )
            }
            fieldsInCurrentRecord = 0
            atStartOfRecord = true
        }

        try {
            while (true) {
                val readCount = reader.read(buffer)
                if (readCount < 0) break
                for (i in 0 until readCount) {
                    val ch = buffer[i]
                    offset++
                    when (state) {
                        STATE_START_OF_FIELD -> when (ch) {
                            '"' -> {
                                atStartOfRecord = false
                                state = STATE_IN_QUOTED_FIELD
                            }
                            ',' -> {
                                atStartOfRecord = false
                                finishField()
                                state = STATE_START_OF_FIELD
                            }
                            '\r' -> {
                                atStartOfRecord = false
                                finishField()
                                state = STATE_EXPECT_LF
                            }
                            '\n' -> throw ExportParityException(
                                "Unexpected bare LF outside quotes at char $offset"
                            )
                            else -> {
                                atStartOfRecord = false
                                if (totalRecords == 0L) {
                                    currentField?.append(ch)
                                }
                                state = STATE_IN_UNQUOTED_FIELD
                            }
                        }
                        STATE_IN_UNQUOTED_FIELD -> when (ch) {
                            ',' -> {
                                finishField()
                                state = STATE_START_OF_FIELD
                            }
                            '\r' -> {
                                finishField()
                                state = STATE_EXPECT_LF
                            }
                            '\n' -> throw ExportParityException(
                                "Unexpected bare LF outside quotes at char $offset"
                            )
                            '"' -> throw ExportParityException(
                                "Unexpected quote inside unquoted field at char $offset"
                            )
                            else -> {
                                if (totalRecords == 0L) {
                                    currentField?.append(ch)
                                }
                            }
                        }
                        STATE_IN_QUOTED_FIELD -> {
                            if (ch == '"') {
                                state = STATE_AFTER_CLOSING_QUOTE
                            } else {
                                if (totalRecords == 0L) {
                                    currentField?.append(ch)
                                }
                            }
                        }
                        STATE_AFTER_CLOSING_QUOTE -> when (ch) {
                            '"' -> {
                                if (totalRecords == 0L) {
                                    currentField?.append('"')
                                }
                                state = STATE_IN_QUOTED_FIELD
                            }
                            ',' -> {
                                finishField()
                                state = STATE_START_OF_FIELD
                            }
                            '\r' -> {
                                finishField()
                                state = STATE_EXPECT_LF
                            }
                            '\n' -> throw ExportParityException(
                                "Unexpected bare LF outside quotes at char $offset"
                            )
                            else -> throw ExportParityException(
                                "Unexpected character after closing quote at char $offset"
                            )
                        }
                        STATE_EXPECT_LF -> {
                            if (ch != '\n') {
                                throw ExportParityException(
                                    "Expected LF after CR outside quotes at char $offset"
                                )
                            }
                            finishRecord()
                            state = STATE_START_OF_FIELD
                        }
                    }
                }
            }
        } catch (e: ExportParityException) {
            throw e
        } catch (_: CharacterCodingException) {
            throw ExportParityException("Invalid UTF-8 byte sequence in CSV stream")
        } catch (e: IOException) {
            throw ExportParityException("Failed reading CSV stream: ${e.javaClass.simpleName}")
        }

        if (state == STATE_IN_QUOTED_FIELD) {
            throw ExportParityException("Unterminated quoted field in CSV stream")
        }
        if (state == STATE_AFTER_CLOSING_QUOTE || state == STATE_EXPECT_LF || !atStartOfRecord) {
            throw ExportParityException("Truncated CSV stream: missing trailing CRLF")
        }

        return ParsedCsvStream(
            totalRecords = totalRecords,
            headerFields = headerFields
        )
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
