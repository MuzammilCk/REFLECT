# Build 003 · Agent 2 · Durable local SQLite storage and RFC-4180 CSV exporter

## Assignment

- Status at dispatch: **assigned (Wave 1)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-agent2` on branch `reflect/build003/agent2`.
- Prerequisite: closed Build 002 commit `649d5791b622df12c2b24921abf6d02799beceaa`. Base commit is the direct child of `649d579` adding all four Build 003 Wave 1 contracts on `main` (exact SHA given in the dispatch prompt and `docs/STATE.md`). Match initial `HEAD` to that SHA, verify branch and clean status, and record it below before editing.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` (§§3, 4, 5, 7, 8), `docs/context.md`, and this contract. Build 002 task records are reference history only.
- **Exact writable paths** (all other paths read-only):
  - `app/src/main/java/com/reflect/launcher/CollectorSchema.kt` (new)
  - `app/src/main/java/com/reflect/launcher/CollectorStore.kt` (new)
  - `app/src/main/java/com/reflect/launcher/CsvExporter.kt` (new)
  - `app/src/test/java/com/reflect/launcher/CollectorStorageChecks.kt` (new)
  - `docs/build003/agent2/TASK.md` (progress section only)

## Objective and required behavior

Implement REFLECT's durable, zero-dependency local SQLite storage (`SQLiteOpenHelper`, database `reflect_collector.db`, `SCHEMA_VERSION = 1`) and RFC-4180 UTF-8 CSV exporter covering all five `spec.md` §7 logical exports plus internal metadata and orphan session gaps. Keep `CollectorSchema.kt` and `CsvExporter.kt` 100% pure Kotlin (zero Android imports, JVM-testable). Leave all existing Build 002 files untouched and compiling cleanly.

## Shared Build 003 Schema v1 contract (single source of truth in `CollectorSchema.kt`)

Constants: `SCHEMA_VERSION = 1`, `EXPORT_FORMAT_VERSION = "1"`, `EXCLUSION_POLICY_VERSION = "1"`. Note: physical schema remains provisional until owner & Build 004 freeze before Experiment 001 collection.

1. **`collector_meta`** (internal SQLite table, not a CSV): `key TEXT PRIMARY KEY`, `value TEXT NOT NULL` (`schema_version`, `export_format_version`, `exclusion_policy_version`, `created_wall_ms`, `last_catalogue_seq`).
2. **`session_gaps`** (internal SQLite table, not a CSV — ensures orphan gaps outside an active session are never dropped): `gap_id INTEGER PRIMARY KEY AUTOINCREMENT`, `process_run_id TEXT NOT NULL`, `session_id TEXT`, `wall_ms INTEGER NOT NULL`, `elapsed_realtime_ms INTEGER NOT NULL`, `instance_id INTEGER NOT NULL`, `reason TEXT NOT NULL`, `timezone_id TEXT NOT NULL`, `utc_offset_ms INTEGER NOT NULL`, `boot_count INTEGER`.
3. **`usage_events` / `usage_events.csv`** — exact header/column order:
   `local_event_id,import_batch_id,original_order_index,event_wall_ms,event_elapsed_realtime_ms,event_type,package_name,class_name,timezone_id,utc_offset_ms,dedup_key`
   - `local_event_id INTEGER PRIMARY KEY AUTOINCREMENT`
   - `event_elapsed_realtime_ms INTEGER` — **nullable; MUST remain NULL (empty CSV field) for historical `UsageEvents`; never fabricate!**
   - `dedup_key TEXT NOT NULL UNIQUE` (`INSERT OR IGNORE` idempotent deduplication; return exact `insertedCount` and `deduplicatedCount` where `raw == inserted + deduplicated`).
4. **`home_sessions` / `home_sessions.csv`** — exact header/column order:
   `session_id,process_run_id,session_seq,entry_wall_ms,entry_elapsed_realtime_ms,exit_wall_ms,exit_elapsed_realtime_ms,termination_reason,gap_flag,timezone_id,utc_offset_ms,boot_count,prev_app_id,prev_app_package,prev_app_class,prev_app_event_wall_ms,prev_app_age_ms,context_status,exclusion_policy_version,catalogue_seq,entry_instance_id,exit_instance_id`
   - `session_id TEXT PRIMARY KEY` (`"$processRunId:$sessionSeq"`).
   - `exit_*`, `termination_reason`, `gap_flag`, `boot_count`, `prev_app_*`, `catalogue_seq`, `exit_instance_id` are nullable (empty CSV field when NULL). Never fabricate exit or previous app.
   - `termination_reason` allowed tokens when non-null: `lock` | `stopped` | `destroyedWithoutStop` | `processGap`.
   - Visits without selections must be stored and exported.
5. **`launch_events` / `launch_events.csv`** — exact header/column order:
   `selection_id,process_run_id,selection_seq,session_id,tap_wall_ms,tap_elapsed_realtime_ms,result_wall_ms,result_elapsed_realtime_ms,app_id,package_name,class_name,user_serial,launch_result,failure_category,timezone_id,utc_offset_ms,boot_count`
   - `selection_id TEXT PRIMARY KEY` (`"$processRunId:$selectionSeq"`).
   - `session_id TEXT` nullable — **no strict FK rejection**, indexed for joins, so an orphan tap with `session_id = NULL` is always preserved as evidence of intent!
   - `user_serial INTEGER` nullable (`NULL` if unknown).
   - `launch_result TEXT NOT NULL` (`requested` | `failed`); `failure_category TEXT` nullable (`NULL` when `requested`; `targetNotFound` | `accessDenied` | `invalidTarget` | `serviceUnavailable` | `requestFailed` when `failed`).
6. **`catalogue_history` / `catalogue_history.csv`** — exact header/column order:
   `history_id,catalogue_seq,effective_wall_ms,effective_elapsed_realtime_ms,change_type,app_id,package_name,class_name,user_serial,historical_label,is_launchable,timezone_id,utc_offset_ms,boot_count,gap_note`
   - `history_id INTEGER PRIMARY KEY AUTOINCREMENT`; `catalogue_seq INTEGER NOT NULL` (one monotonic sequence per committed batch, indexed with `app_id`).
   - `change_type TEXT NOT NULL` (`INITIAL` | `SNAPSHOT` | `ADDED` | `UPDATED` | `REMOVED` | `GAP`).
   - `is_launchable INTEGER` (`1`, `0`, or `NULL` for `GAP`).
7. **`import_log` / `import_log.csv`** — exact header/column order:
   `import_batch_id,query_start_wall_ms,query_end_wall_ms,attempt_wall_ms,attempt_elapsed_realtime_ms,timezone_id,utc_offset_ms,boot_count,status,failure_category,raw_count,inserted_count,deduplicated_count,gap_notes`
   - `import_batch_id TEXT PRIMARY KEY`.
   - `status TEXT NOT NULL` (`success` | `partial` | `failed` | `permissionDenied`).

## Implementation requirements

- **`CollectorStore.kt`:**
  - Extends `SQLiteOpenHelper(context.applicationContext, DB_NAME, null, SCHEMA_VERSION)` — holds application context only (never an `Activity` reference).
  - Single-writer daemon `ExecutorService` (`reflect-collector-db`) for non-blocking enqueue methods (`enqueueSessionEntry`, `enqueueSessionExit`, `enqueueSessionGap`, `enqueueLaunchEvent`, `enqueueCatalogueBatch`, `enqueueUsageImport`) so **zero slow disk I/O runs on the UI thread**.
  - Also expose synchronous/worker-thread methods used by explicit manual import/export callers: `insertUsageImportBatch(...)`, `appendCatalogueBatch(...)`, `querySummaryCounts(): CollectorSummaryCounts` (table counts + `lastCatalogueSeq` + `sessionGapCount` + `schemaVersion` + `exportFormatVersion`), `queryLatestHomeSessionAtOrBefore(...)`, `queryUsageEventsForContext(upToWallMs)`, `queryCatalogueHistoryUpTo(catalogueSeq)`, `exportAllCsv(writerProvider: (String) -> Writer): ExportSummary`, and `flush(timeoutMs)` / `close()`.
  - Perform batch writes inside `beginTransaction()` / `setTransactionSuccessful()` / `endTransaction()`.
  - Perform `exportAllCsv` inside a single read-consistent snapshot (draining queued writes first when called off UI thread) so exported row counts match `summaryCounts()` atomically. Emit NO automatic uploads, network calls, or Logcat dumps of personal rows/labels/packages.
  - Handle `onUpgrade` / `onDowngrade` conservatively (never silently drop user data in future versions — throw explicit unsupported-version error or preserve safely while at v1).
- **`CsvExporter.kt`:**
  - Strict RFC-4180 UTF-8 CSV writer using `\r\n` (or documented consistent `\n`; prefer `\r\n` per RFC 4180) and quoting any field containing `,`, `"`, `\r`, `\n`; double internal `"`.
  - Null values serialize as empty unquoted field (never `"null"`, never `"0"` for missing monotonic time or unknown serial).
  - Preserve exact Unicode characters and raw app labels/package strings verbatim (no silent stripping/formula-prefix mutation that would corrupt historical identity; document raw-research-export handling note).
  - Return `ExportFileResult(fileName, rowCount, sha256Hex, schemaVersion, exportFormatVersion)` per CSV and `ExportSummary` comparing DB query counts vs written row counts (fail loudly on any mismatch!).

## Checks and acceptance criteria

- `app/src/test/java/com/reflect/launcher/CollectorStorageChecks.kt` (dependency-free pure-Kotlin `main()`):
  - Schema DDL includes every table, primary key, unique `dedup_key`, and column name matching the exact CSV headers in the contract above (order-sensitive).
  - RFC-4180 escaping: commas, double quotes, embedded `\n` and `\r\n`, leading/trailing spaces, Unicode labels, empty string vs `null`, negative/max `Long`, formula-like string preserved verbatim.
  - Null discipline: `event_elapsed_realtime_ms` on `UsageEventRow`, nullable `exit_*`, nullable `session_id` on `LaunchEventRow`, nullable `user_serial`, nullable `boot_count`, nullable `is_launchable` on `GAP` all serialize empty.
  - Dedup key & batch count invariant (`raw == inserted + deduplicated`) and CSV written-row count + SHA-256 verification (including intentional mismatch detection).
  - All 5 CSV headers match §7 contract verbatim; schema version `1` and export format version `"1"` stamped cleanly.
- Compile with offline Gradle and execute `CollectorStorageChecksKt` via cached JDK 17 (remember `:app:testDebugUnitTest` executes `0` JUnit tests without JUnit!):
  ```sh
  export CACHE="$HOME/.cache/reflect-build001"
  export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
  ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
  STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
  "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorStorageChecksKt
  ```
- Note explicitly in handoff that `SQLiteOpenHelper` Android runtime behavior awaits Wave 2 / C12 execution (not verified by JVM checks alone).

## Limits and handoff

Build 003 Wave 1 only. Zero new external dependencies (no Room, DataStore, OpenCSV, JUnit downloads). No device/ADB access, raw data, personal logs, network, permissions, background polling/WorkManager/services, storage permissions (Wave 2 uses SAF), Activity/manifest/Gradle edits, or experiment collection. No production code in docs.

Before committing, stage only assigned paths; inspect `git diff --cached --name-only`, `git diff --cached`, and `git diff --cached --check` (including privacy). Commit implementation + checks first; then separately commit progress below with baseline SHA, implementation commit ID (never self-referential), exact commands and actual outcomes, unrun checks, assumptions, blockers, and final `git status --short --branch`. Mark at most **ready for integration**. Leave worktree intact; no merging, pushing, or stage changes.

## Progress

Status: assigned (Wave 1 — awaiting owner dispatch).
