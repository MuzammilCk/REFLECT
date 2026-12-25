package com.reflect.launcher

/**
 * Single source of truth for Build 003 Collector Schema v1 (provisional until
 * owner and Build 004 freeze before Experiment 001 collection).
 *
 * Pure Kotlin (zero Android imports, JVM-testable).
 *
 * Raw research export note: exported CSV fields preserve original Unicode
 * strings, labels, package names, and identifiers verbatim without stripping
 * or spreadsheet-formula prefixing so historical app identity is never altered.
 */
internal object CollectorSchema {
    const val DB_NAME = "reflect_collector.db"
    const val SCHEMA_VERSION = 1
    const val EXPORT_FORMAT_VERSION = "1"
    const val EXCLUSION_POLICY_VERSION = "1"

    // Internal SQLite tables (not CSV exports).
    const val TABLE_COLLECTOR_META = "collector_meta"
    const val TABLE_SESSION_GAPS = "session_gaps"

    // Logical §7 export tables.
    const val TABLE_USAGE_EVENTS = "usage_events"
    const val TABLE_HOME_SESSIONS = "home_sessions"
    const val TABLE_LAUNCH_EVENTS = "launch_events"
    const val TABLE_CATALOGUE_HISTORY = "catalogue_history"
    const val TABLE_IMPORT_LOG = "import_log"

    // CSV file names matching spec.md §7.
    const val CSV_USAGE_EVENTS = "usage_events.csv"
    const val CSV_HOME_SESSIONS = "home_sessions.csv"
    const val CSV_LAUNCH_EVENTS = "launch_events.csv"
    const val CSV_CATALOGUE_HISTORY = "catalogue_history.csv"
    const val CSV_IMPORT_LOG = "import_log.csv"

    // collector_meta keys.
    const val META_SCHEMA_VERSION = "schema_version"
    const val META_EXPORT_FORMAT_VERSION = "export_format_version"
    const val META_EXCLUSION_POLICY_VERSION = "exclusion_policy_version"
    const val META_CREATED_WALL_MS = "created_wall_ms"
    const val META_LAST_CATALOGUE_SEQ = "last_catalogue_seq"

    // Allowed fixed token sets.
    val TERMINATION_REASONS: Set<String> = setOf(
        "lock",
        "stopped",
        "destroyedWithoutStop",
        "processGap"
    )

    val LAUNCH_RESULTS: Set<String> = setOf(
        "requested",
        "failed"
    )

    val FAILURE_CATEGORIES: Set<String> = setOf(
        "targetNotFound",
        "accessDenied",
        "invalidTarget",
        "serviceUnavailable",
        "requestFailed"
    )

    val CATALOGUE_CHANGE_TYPES: Set<String> = setOf(
        "INITIAL",
        "SNAPSHOT",
        "ADDED",
        "UPDATED",
        "REMOVED",
        "GAP"
    )

    val IMPORT_STATUSES: Set<String> = setOf(
        "success",
        "partial",
        "failed",
        "permissionDenied"
    )

    val USAGE_EVENTS_COLUMNS: List<String> = listOf(
        "local_event_id",
        "import_batch_id",
        "original_order_index",
        "event_wall_ms",
        "event_elapsed_realtime_ms",
        "event_type",
        "package_name",
        "class_name",
        "timezone_id",
        "utc_offset_ms",
        "dedup_key"
    )

    val HOME_SESSIONS_COLUMNS: List<String> = listOf(
        "session_id",
        "process_run_id",
        "session_seq",
        "entry_wall_ms",
        "entry_elapsed_realtime_ms",
        "exit_wall_ms",
        "exit_elapsed_realtime_ms",
        "termination_reason",
        "gap_flag",
        "timezone_id",
        "utc_offset_ms",
        "boot_count",
        "prev_app_id",
        "prev_app_package",
        "prev_app_class",
        "prev_app_event_wall_ms",
        "prev_app_age_ms",
        "context_status",
        "exclusion_policy_version",
        "catalogue_seq",
        "entry_instance_id",
        "exit_instance_id"
    )

    val LAUNCH_EVENTS_COLUMNS: List<String> = listOf(
        "selection_id",
        "process_run_id",
        "selection_seq",
        "session_id",
        "tap_wall_ms",
        "tap_elapsed_realtime_ms",
        "result_wall_ms",
        "result_elapsed_realtime_ms",
        "app_id",
        "package_name",
        "class_name",
        "user_serial",
        "launch_result",
        "failure_category",
        "timezone_id",
        "utc_offset_ms",
        "boot_count"
    )

    val CATALOGUE_HISTORY_COLUMNS: List<String> = listOf(
        "history_id",
        "catalogue_seq",
        "effective_wall_ms",
        "effective_elapsed_realtime_ms",
        "change_type",
        "app_id",
        "package_name",
        "class_name",
        "user_serial",
        "historical_label",
        "is_launchable",
        "timezone_id",
        "utc_offset_ms",
        "boot_count",
        "gap_note"
    )

    val IMPORT_LOG_COLUMNS: List<String> = listOf(
        "import_batch_id",
        "query_start_wall_ms",
        "query_end_wall_ms",
        "attempt_wall_ms",
        "attempt_elapsed_realtime_ms",
        "timezone_id",
        "utc_offset_ms",
        "boot_count",
        "status",
        "failure_category",
        "raw_count",
        "inserted_count",
        "deduplicated_count",
        "gap_notes"
    )

    val USAGE_EVENTS_HEADER: String = USAGE_EVENTS_COLUMNS.joinToString(",")
    val HOME_SESSIONS_HEADER: String = HOME_SESSIONS_COLUMNS.joinToString(",")
    val LAUNCH_EVENTS_HEADER: String = LAUNCH_EVENTS_COLUMNS.joinToString(",")
    val CATALOGUE_HISTORY_HEADER: String = CATALOGUE_HISTORY_COLUMNS.joinToString(",")
    val IMPORT_LOG_HEADER: String = IMPORT_LOG_COLUMNS.joinToString(",")

    val ALL_EXPORT_CSV_FILES: List<String> = listOf(
        CSV_USAGE_EVENTS,
        CSV_HOME_SESSIONS,
        CSV_LAUNCH_EVENTS,
        CSV_CATALOGUE_HISTORY,
        CSV_IMPORT_LOG
    )

    val ALL_TABLE_NAMES: List<String> = listOf(
        TABLE_COLLECTOR_META,
        TABLE_SESSION_GAPS,
        TABLE_USAGE_EVENTS,
        TABLE_HOME_SESSIONS,
        TABLE_LAUNCH_EVENTS,
        TABLE_CATALOGUE_HISTORY,
        TABLE_IMPORT_LOG
    )

    const val CREATE_COLLECTOR_META_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_COLLECTOR_META (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        )
        """

    const val CREATE_SESSION_GAPS_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_SESSION_GAPS (
            gap_id INTEGER PRIMARY KEY AUTOINCREMENT,
            process_run_id TEXT NOT NULL,
            session_id TEXT,
            wall_ms INTEGER NOT NULL,
            elapsed_realtime_ms INTEGER NOT NULL,
            instance_id INTEGER NOT NULL,
            reason TEXT NOT NULL,
            timezone_id TEXT NOT NULL,
            utc_offset_ms INTEGER NOT NULL,
            boot_count INTEGER
        )
        """

    // event_elapsed_realtime_ms MUST remain NULL for historical UsageEvents; never fabricate.
    const val CREATE_USAGE_EVENTS_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_USAGE_EVENTS (
            local_event_id INTEGER PRIMARY KEY AUTOINCREMENT,
            import_batch_id TEXT NOT NULL,
            original_order_index INTEGER NOT NULL,
            event_wall_ms INTEGER NOT NULL,
            event_elapsed_realtime_ms INTEGER,
            event_type INTEGER NOT NULL,
            package_name TEXT NOT NULL,
            class_name TEXT,
            timezone_id TEXT NOT NULL,
            utc_offset_ms INTEGER NOT NULL,
            dedup_key TEXT NOT NULL UNIQUE
        )
        """

    const val CREATE_HOME_SESSIONS_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_HOME_SESSIONS (
            session_id TEXT PRIMARY KEY,
            process_run_id TEXT NOT NULL,
            session_seq INTEGER NOT NULL,
            entry_wall_ms INTEGER NOT NULL,
            entry_elapsed_realtime_ms INTEGER NOT NULL,
            exit_wall_ms INTEGER,
            exit_elapsed_realtime_ms INTEGER,
            termination_reason TEXT CHECK (termination_reason IS NULL OR termination_reason IN ('lock', 'stopped', 'destroyedWithoutStop', 'processGap')),
            gap_flag TEXT,
            timezone_id TEXT NOT NULL,
            utc_offset_ms INTEGER NOT NULL,
            boot_count INTEGER,
            prev_app_id TEXT,
            prev_app_package TEXT,
            prev_app_class TEXT,
            prev_app_event_wall_ms INTEGER,
            prev_app_age_ms INTEGER,
            context_status TEXT,
            exclusion_policy_version TEXT,
            catalogue_seq INTEGER,
            entry_instance_id INTEGER NOT NULL,
            exit_instance_id INTEGER
        )
        """

    // session_id is nullable with NO foreign key rejection so orphan taps are always preserved.
    const val CREATE_LAUNCH_EVENTS_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_LAUNCH_EVENTS (
            selection_id TEXT PRIMARY KEY,
            process_run_id TEXT NOT NULL,
            selection_seq INTEGER NOT NULL,
            session_id TEXT,
            tap_wall_ms INTEGER NOT NULL,
            tap_elapsed_realtime_ms INTEGER NOT NULL,
            result_wall_ms INTEGER NOT NULL,
            result_elapsed_realtime_ms INTEGER NOT NULL,
            app_id TEXT NOT NULL,
            package_name TEXT NOT NULL,
            class_name TEXT,
            user_serial INTEGER,
            launch_result TEXT NOT NULL CHECK (launch_result IN ('requested', 'failed')),
            failure_category TEXT CHECK (
                (launch_result = 'requested' AND failure_category IS NULL) OR
                (launch_result = 'failed' AND failure_category IN ('targetNotFound', 'accessDenied', 'invalidTarget', 'serviceUnavailable', 'requestFailed'))
            ),
            timezone_id TEXT NOT NULL,
            utc_offset_ms INTEGER NOT NULL,
            boot_count INTEGER
        )
        """

    const val CREATE_CATALOGUE_HISTORY_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_CATALOGUE_HISTORY (
            history_id INTEGER PRIMARY KEY AUTOINCREMENT,
            catalogue_seq INTEGER NOT NULL,
            effective_wall_ms INTEGER NOT NULL,
            effective_elapsed_realtime_ms INTEGER NOT NULL,
            change_type TEXT NOT NULL CHECK (change_type IN ('INITIAL', 'SNAPSHOT', 'ADDED', 'UPDATED', 'REMOVED', 'GAP')),
            app_id TEXT NOT NULL,
            package_name TEXT NOT NULL,
            class_name TEXT NOT NULL,
            user_serial INTEGER,
            historical_label TEXT NOT NULL,
            is_launchable INTEGER CHECK (
                (change_type = 'GAP' AND is_launchable IS NULL) OR
                (change_type = 'REMOVED' AND is_launchable = 0) OR
                (change_type IN ('INITIAL', 'SNAPSHOT', 'ADDED', 'UPDATED') AND is_launchable = 1)
            ),
            timezone_id TEXT NOT NULL,
            utc_offset_ms INTEGER NOT NULL,
            boot_count INTEGER,
            gap_note TEXT
        )
        """

    const val CREATE_IMPORT_LOG_SQL: String =
        """
        CREATE TABLE IF NOT EXISTS $TABLE_IMPORT_LOG (
            import_batch_id TEXT PRIMARY KEY,
            query_start_wall_ms INTEGER NOT NULL,
            query_end_wall_ms INTEGER NOT NULL,
            attempt_wall_ms INTEGER NOT NULL,
            attempt_elapsed_realtime_ms INTEGER NOT NULL,
            timezone_id TEXT NOT NULL,
            utc_offset_ms INTEGER NOT NULL,
            boot_count INTEGER,
            status TEXT NOT NULL CHECK (status IN ('success', 'partial', 'failed', 'permissionDenied')),
            failure_category TEXT,
            raw_count INTEGER NOT NULL,
            inserted_count INTEGER NOT NULL,
            deduplicated_count INTEGER NOT NULL,
            gap_notes TEXT
        )
        """

    val INDEX_STATEMENTS: List<String> = listOf(
        "CREATE INDEX IF NOT EXISTS idx_session_gaps_session_id ON $TABLE_SESSION_GAPS(session_id)",
        "CREATE INDEX IF NOT EXISTS idx_session_gaps_process_run ON $TABLE_SESSION_GAPS(process_run_id, elapsed_realtime_ms)",
        "CREATE INDEX IF NOT EXISTS idx_usage_events_wall_order ON $TABLE_USAGE_EVENTS(event_wall_ms, original_order_index)",
        "CREATE INDEX IF NOT EXISTS idx_usage_events_batch ON $TABLE_USAGE_EVENTS(import_batch_id)",
        "CREATE INDEX IF NOT EXISTS idx_home_sessions_entry_wall ON $TABLE_HOME_SESSIONS(entry_wall_ms, session_seq)",
        "CREATE INDEX IF NOT EXISTS idx_home_sessions_process_run ON $TABLE_HOME_SESSIONS(process_run_id, session_seq)",
        "CREATE INDEX IF NOT EXISTS idx_launch_events_session_id ON $TABLE_LAUNCH_EVENTS(session_id)",
        "CREATE INDEX IF NOT EXISTS idx_launch_events_tap_wall ON $TABLE_LAUNCH_EVENTS(tap_wall_ms)",
        "CREATE INDEX IF NOT EXISTS idx_catalogue_history_seq_app ON $TABLE_CATALOGUE_HISTORY(catalogue_seq, app_id)",
        "CREATE INDEX IF NOT EXISTS idx_catalogue_history_effective_wall ON $TABLE_CATALOGUE_HISTORY(effective_wall_ms, catalogue_seq)"
    )

    val ALL_CREATE_TABLE_STATEMENTS: List<String> = listOf(
        CREATE_COLLECTOR_META_SQL.trimIndent(),
        CREATE_SESSION_GAPS_SQL.trimIndent(),
        CREATE_USAGE_EVENTS_SQL.trimIndent(),
        CREATE_HOME_SESSIONS_SQL.trimIndent(),
        CREATE_LAUNCH_EVENTS_SQL.trimIndent(),
        CREATE_CATALOGUE_HISTORY_SQL.trimIndent(),
        CREATE_IMPORT_LOG_SQL.trimIndent()
    )

    val ALL_CREATE_STATEMENTS: List<String> = ALL_CREATE_TABLE_STATEMENTS + INDEX_STATEMENTS

    fun formatSessionId(processRunId: String, sessionSeq: Long): String {
        require(processRunId.isNotBlank()) { "processRunId must not be blank" }
        require(sessionSeq >= 1L) { "sessionSeq must be >= 1: $sessionSeq" }
        return "$processRunId:$sessionSeq"
    }

    fun formatSelectionId(processRunId: String, selectionSeq: Long): String {
        require(processRunId.isNotBlank()) { "processRunId must not be blank" }
        require(selectionSeq >= 1L) { "selectionSeq must be >= 1: $selectionSeq" }
        return "$processRunId:$selectionSeq"
    }

    fun normalizeUserSerial(userSerial: Long?): Long? = userSerial?.takeIf { it >= 0L }

    fun validateTerminationReason(reason: String?) {
        if (reason != null) {
            require(reason in TERMINATION_REASONS) { "Invalid termination_reason: $reason" }
        }
    }

    fun validateLaunchOutcome(launchResult: String, failureCategory: String?) {
        require(launchResult in LAUNCH_RESULTS) { "Invalid launch_result: $launchResult" }
        when (launchResult) {
            "requested" -> require(failureCategory == null) {
                "failure_category must be null when launch_result=requested"
            }
            "failed" -> require(failureCategory != null && failureCategory in FAILURE_CATEGORIES) {
                "Invalid failure_category for failed launch: $failureCategory"
            }
        }
    }

    fun validateCatalogueRow(changeType: String, isLaunchable: Int?) {
        require(changeType in CATALOGUE_CHANGE_TYPES) { "Invalid change_type: $changeType" }
        when (changeType) {
            "GAP" -> require(isLaunchable == null) { "is_launchable must be null for GAP rows" }
            "REMOVED" -> require(isLaunchable == 0) { "is_launchable must be 0 for REMOVED rows" }
            else -> require(isLaunchable == 1) { "is_launchable must be 1 for $changeType rows" }
        }
    }

    fun validateImportStatus(status: String) {
        require(status in IMPORT_STATUSES) { "Invalid import status: $status" }
    }
}

internal data class SessionGapRow(
    val gapId: Long? = null,
    val processRunId: String,
    val sessionId: String? = null,
    val wallMs: Long,
    val elapsedRealtimeMs: Long,
    val instanceId: Int,
    val reason: String,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int? = null
)

internal data class UsageEventRow(
    val localEventId: Long? = null,
    val importBatchId: String,
    val originalOrderIndex: Int,
    val eventWallMs: Long,
    val eventElapsedRealtimeMs: Long? = null,
    val eventType: Int,
    val packageName: String,
    val className: String? = null,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val dedupKey: String
)

internal data class HomeSessionRow(
    val sessionId: String,
    val processRunId: String,
    val sessionSeq: Long,
    val entryWallMs: Long,
    val entryElapsedRealtimeMs: Long,
    val exitWallMs: Long? = null,
    val exitElapsedRealtimeMs: Long? = null,
    val terminationReason: String? = null,
    val gapFlag: String? = null,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int? = null,
    val prevAppId: String? = null,
    val prevAppPackage: String? = null,
    val prevAppClass: String? = null,
    val prevAppEventWallMs: Long? = null,
    val prevAppAgeMs: Long? = null,
    val contextStatus: String? = null,
    val exclusionPolicyVersion: String? = null,
    val catalogueSeq: Long? = null,
    val entryInstanceId: Int,
    val exitInstanceId: Int? = null
)

internal data class LaunchEventRow(
    val selectionId: String,
    val processRunId: String,
    val selectionSeq: Long,
    val sessionId: String? = null,
    val tapWallMs: Long,
    val tapElapsedRealtimeMs: Long,
    val resultWallMs: Long,
    val resultElapsedRealtimeMs: Long,
    val appId: String,
    val packageName: String,
    val className: String? = null,
    val userSerial: Long? = null,
    val launchResult: String,
    val failureCategory: String? = null,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int? = null
)

internal data class CatalogueHistoryRow(
    val historyId: Long? = null,
    val catalogueSeq: Long,
    val effectiveWallMs: Long,
    val effectiveElapsedRealtimeMs: Long,
    val changeType: String,
    val appId: String,
    val packageName: String,
    val className: String,
    val userSerial: Long? = null,
    val historicalLabel: String,
    val isLaunchable: Int? = null,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int? = null,
    val gapNote: String? = null
)

internal data class ImportLogRow(
    val importBatchId: String,
    val queryStartWallMs: Long,
    val queryEndWallMs: Long,
    val attemptWallMs: Long,
    val attemptElapsedRealtimeMs: Long,
    val timezoneId: String,
    val utcOffsetMs: Int,
    val bootCount: Int? = null,
    val status: String,
    val failureCategory: String? = null,
    val rawCount: Int,
    val insertedCount: Int,
    val deduplicatedCount: Int,
    val gapNotes: String? = null
)

internal data class UsageImportCounts(
    val rawCount: Int,
    val insertedCount: Int,
    val deduplicatedCount: Int
) {
    init {
        require(rawCount >= 0) { "rawCount must be non-negative: $rawCount" }
        require(insertedCount >= 0) { "insertedCount must be non-negative: $insertedCount" }
        require(deduplicatedCount >= 0) { "deduplicatedCount must be non-negative: $deduplicatedCount" }
        require(rawCount == insertedCount + deduplicatedCount) {
            "Usage import count invariant violated: raw=$rawCount != inserted=$insertedCount + deduplicated=$deduplicatedCount"
        }
    }
}

internal data class CollectorSummaryCounts(
    val usageEventsCount: Long,
    val homeSessionsCount: Long,
    val launchEventsCount: Long,
    val catalogueHistoryCount: Long,
    val importLogCount: Long,
    val sessionGapCount: Long,
    val lastCatalogueSeq: Long,
    val schemaVersion: Int,
    val exportFormatVersion: String,
    val exclusionPolicyVersion: String,
    val writeErrorCount: Long = 0L
)
