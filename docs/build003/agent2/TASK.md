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

- Status: **ready for integration** (Build 003 Wave 1).
- Branch: `reflect/build003/agent2`
- Baseline commit (verified clean initial `HEAD`): `547fd68a708bc507f0e15a0419713e1d09c53b51`
- Implementation + checks commit: `23466f417f8c7482d846ce692ab9706000202c0f`
- Added files:
  - `app/src/main/java/com/reflect/launcher/CollectorSchema.kt` (Schema v1 DDL, 7 tables, 10 indexes, exact 5 CSV headers/order, token validation helpers, row data classes, `UsageImportCounts` invariant, `CollectorSummaryCounts`; zero Android imports)
  - `app/src/main/java/com/reflect/launcher/CollectorStore.kt` (`SQLiteOpenHelper` holding `context.applicationContext` only, single-writer daemon `ExecutorService` named `reflect-collector-db`, non-blocking `enqueue*` API, transactional `insertUsageImportBatch` with `INSERT OR IGNORE` dedup on `dedup_key`, `appendCatalogueBatch`, query helpers, snapshot `exportAllCsv` executed on the writer executor after draining prior writes, conservative `onUpgrade`/`onDowngrade` refusing to drop data)
  - `app/src/main/java/com/reflect/launcher/CsvExporter.kt` (RFC-4180 UTF-8 no-BOM CRLF exporter, null -> empty unquoted field, non-null `""` -> `""`, quoting for `,`/`"`/`\r`/`\n`/leading-or-trailing whitespace, verbatim Unicode & formula-like strings, streaming SHA-256 + row-count parity verification throwing `ExportParityException` on mismatch; zero Android imports)
  - `app/src/test/java/com/reflect/launcher/CollectorStorageChecks.kt` (dependency-free pure-Kotlin `main()` verifying constants, exact headers, DDL tables/PK/UNIQUE/column order/no FK on `launch_events.session_id`, RFC-4180 escaping & round-trip, null discipline across all 5 exports, parity failure detection & invariants, UTF-8 SHA-256 digest, ID/serial helpers)
- Commands run and actual results:
  - Initial run of `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug` exited 1 (`Unresolved reference 'getStringOrNull'` in `CollectorStore.kt`). Added missing private `Cursor.getStringOrNull(index: Int): String?` extension helper.
  - Final Gradle run (using `CACHE="$HOME/.cache/reflect-build001"`, `JAVA_HOME="$CACHE/jdk"`, `ANDROID_HOME="$CACHE/sdk"`, `GRADLE_USER_HOME="$CACHE/gradle-home"`):
    ```sh
    ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
    ```
    Result: `BUILD SUCCESSFUL in 2m 18s` (45 actionable tasks: 18 executed, 27 up-to-date). Pre-existing Gradle notice: `WARNING: platform-tools package is not installed.`
  - Lint report `app/build/reports/lint-results-debug.txt`: `0 errors, 12 warnings` (all 12 pre-existing in `AndroidManifest.xml` and `LauncherScreen.kt`; 0 errors and 0 warnings in the 4 new files).
  - Pure-Kotlin JVM checks:
    ```sh
    STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
    "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorStorageChecksKt
    ```
    Result: `CollectorStorageChecks: PASS (7 checks)`.
  - Verified zero `import android.*` lines in `CollectorSchema.kt`, `CsvExporter.kt`, and `CollectorStorageChecks.kt` (`NO_ANDROID_IMPORTS`).
  - Staged diff checks: `git diff --cached --name-only` listed only the 4 assigned new files; `git diff --cached --check` exited 0; privacy/limits scan found no network, storage permission, background scheduler, external dependency, Logcat dump, or personal data additions.
- Unrun checks:
  - `:app:testDebugUnitTest` was not relied on because JUnit is absent from the offline cache (executes 0 JUnit tests).
  - `SQLiteOpenHelper` Android runtime behavior (real SQLite DDL execution, `INSERT OR IGNORE` deduplication, transaction rollback, `onUpgrade`/`onDowngrade` handling, daemon writer queueing/flushing, cursor nullability, and SAF `Writer` export) awaits Wave 2 / C12 execution — not verified by pure-Kotlin JVM checks alone.
  - No device/ADB, emulator, or collection actions were executed.
- Design notes & assumptions:
  - Schema v1 remains provisional until owner & Build 004 freeze before Experiment 001 collection.
  - `CsvExporter` outputs UTF-8 without BOM and CRLF (`\r\n`) per RFC 4180; SQL `NULL` serializes as empty unquoted field while non-null `""` serializes as `""` (preserving distinction in raw text while parsing as empty string in CSV readers); raw research values including formula-like prefixes (`=`, `+`, `-`, `@`) are preserved verbatim without mutation.
  - `CollectorStore.insertUsageImportBatch` enforces `eventElapsedRealtimeMs == null` on historical `UsageEvents` (never fabricating monotonic time) and records actual SQLite-observed `raw_count`/`inserted_count`/`deduplicated_count` in `import_log` (using `insertOrThrow` on `import_batch_id` PK so audit rows are not silently overwritten).
  - `home_sessions` allows `context_status`, `exclusion_policy_version`, and `catalogue_seq` to be `NULL` for unenriched Wave 1 session inserts; `launch_events.session_id` has an index and no FK constraint so orphan taps are always preserved.
  - Default SQLite rollback journal mode is kept (avoiding stray `-wal`/`-shm` files on single-writer access).
- Blockers: none for Wave 1 integration. Existing Build 002 files, manifest, Gradle files, and other workers' records remain untouched.

---

## Wave 3A Assignment · Correction Wave (`V08` real read-back CSV verification + `V01`/`V04`/`V05`/`V07`/`V09` store APIs)

- Status at dispatch: **assigned (Wave 3A)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent2` on branch `reflect/build003/agent2-w3`.
- Prerequisite: Build 003 candidate `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` (`0e49dfc` state record; Codex verdict `BLOCKED`). Exact Wave 3A base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/main/java/com/reflect/launcher/CsvExporter.kt`
  - `app/src/main/java/com/reflect/launcher/CollectorStore.kt`
  - `app/src/test/java/com/reflect/launcher/CollectorStorageChecks.kt`
  - `docs/build003/agent2/TASK.md` (Wave 3A Progress section only; preserve Wave 1 progress)

### Required fixes

1. **`V08` (Medium / high data-reliability priority — actual exported file integrity):**
   - Extend `ExportFileResult` with `readBackVerified: Boolean = false`, `actualRowCount: Long? = null`, and `actualSha256Hex: String? = null` (do **not** weaken existing fields).
   - Add `CsvExporter.parseRfc4180RecordCount(utf8Stream: InputStream)` (pure-Kotlin streaming RFC-4180 parser handling quoted commas, doubled quotes, and embedded `\r`/`\n` accurately — never naive line count!) and `CsvExporter.verifyWrittenStream(expected: ExportFileResult, readStream: () -> InputStream): ExportFileResult` which re-reads the **actual written destination bytes**, computes their true SHA-256 and header-excluded RFC-4180 record count, throws `ExportParityException` on missing/empty/truncated stream, header mismatch, record-count mismatch, or SHA-256 mismatch, and returns a copy with `readBackVerified = true`, `actualRowCount`, `actualSha256Hex`.
   - Harden `CsvExporter.verifyExportParity(files, expectedCounts, expectedFileNames)` to **require** `file.readBackVerified == true`, `file.actualRowCount == expected`, AND `file.actualSha256Hex == file.sha256Hex` (rejecting discarded streams and fabricated 64-zero digests with `ExportParityException`!).
   - In `CollectorStore.kt`, add `exportAllCsvVerified(writerProvider: (String) -> Writer, readBackProvider: (String) -> InputStream): ExportSummary` running write + flush/close + read-back verification inside the snapshot executor flow. Keep existing `exportAllCsv(writerProvider)` signature compiling for Wave 3A (document it as unverified / superseded by `exportAllCsvVerified`, or fail if called without read-back — wait: keep compiling only; Wave 3B switches `CollectorCoordinator.kt` to `exportAllCsvVerified`!).
2. **`V09` (Medium — single-writer executor for all writes):** Route `insertUsageImportBatch` (when called off `writerExecutor`) through `writerExecutor` via a synchronous `submitSync` helper so **100%** of SQLite writes execute on `reflect-collector-db`. Keep direct execution safe when already on `writerThreadId`.
3. **`V05` (High — preserve clock-jump evidence in production queries):** Add `queryAllUsageEventsForContext(): List<UsageEventRow>` returning all imported rows (**no** `WHERE event_wall_ms <= ?` filter — keeps `[300, 150]` around `homeEntry = 200` intact so `UsageImportLogic` detects `clockJump` while still ignoring future events when choosing `prev_app_*`!). Keep old `queryUsageEventsForContext` compiling until Wave 3B switches over.
4. **`V04` (High — safe retry watermark):** Add:
   - `queryLastCompletedImportEnd(): Long?` (`WHERE status = 'success' AND query_end_wall_ms > 0` — strictly excludes `'partial'`, `'failed'`, `'permissionDenied'`!).
   - `hasSuccessfulOrPartialImport(): Boolean` (`WHERE status IN ('success', 'partial')` — strictly excludes `'failed'` and `'permissionDenied'`!).
5. **`V01` & `V07` (High/Medium — context reconciliation & entry-bounded catalogue linkage):** Add:
   - `querySessionsForContextReconciliation(): List<HomeSessionRow>` (sessions where `context_status IS NULL OR context_status IN ('pendingImport', 'missingUsageAccess', 'noPriorRealApp')` ordered chronologically).
   - `updateSessionContext(sessionId, prevAppId, prevAppPackage, prevAppClass, prevAppEventWallMs, prevAppAgeMs, contextStatus, exclusionPolicyVersion, gapFlagToMerge, catalogueSeq)` running transactionally on `writerExecutor`, merging `gapFlagToMerge` (deduped comma-joined) without dropping existing session gap codes and updating `catalogue_seq` only when supplied/bounded.
   - `queryCatalogueHistoryAll(): List<CatalogueHistoryRow>` (ordered `catalogue_seq ASC, history_id ASC`) so Wave 3B passes full history into `CatalogueLogic.reconstructAtWallMsWithStatus(..., entry.wallMs)` (never `lastCatalogueSeq`!).
6. **Regression checks (`CollectorStorageChecks.kt`):**
   - Reproduce/reject discarded output stream (`ByteArrayInputStream(ByteArray(0))` → `ExportParityException`).
   - Reproduce/reject fabricated 64-zero digest (`"0".repeat(64)` → `ExportParityException`).
   - Verify corrupted single byte in read-back stream throws `ExportParityException`.
   - Verify valid UTF-8 RFC-4180 CSV with embedded `\r\n`, commas, quotes, Unicode, and `NULL`s passes `verifyWrittenStream` + `verifyExportParity` with exact record count and SHA-256.
   - Verify `CollectorStore` DDL/header invariants remain intact.

### Checks & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
"$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorStorageChecksKt
```

Note: `CollectorIntegrationChecksKt` will be updated in Wave 3B to call `verifyWrittenStream` — do not modify it in Wave 3A. Do **not** run `:app:assembleDebug` (preserve candidate APK until Wave 3B). Zero new dependencies, zero device/ADB access, no merge/push. Commit implementation + checks first, then Wave 3A Progress separately; mark at most **ready for integration**.

### Wave 3A Progress

- Status: **ready for integration** (Build 003 Correction Wave 3A).
- Branch: `reflect/build003/agent2-w3`
- Baseline commit (verified clean initial `HEAD`): `09611ca2e0e502177a3811692a471912b1a54b99`
- Implementation + checks commit: `ff9b866d34c566d19cd6f28cb1b265af77809aa2`
- Modified files:
  - `app/src/main/java/com/reflect/launcher/CsvExporter.kt` (`V08`: extended `ExportFileResult` with `readBackVerified = false`, `actualRowCount: Long? = null`, `actualSha256Hex: String? = null`; added pure-Kotlin streaming `parseRfc4180RecordCount(InputStream)` returning total RFC-4180 record count and `verifyWrittenStream(expected, readStream)` + 3-arg overload with `expectedColumns` computing byte-exact SHA-256 and header-excluded data record count in one pass with strict UTF-8 decoding, rejecting empty/truncated/invalid-UTF-8/header-mismatch/column-count-mismatch/count-mismatch/hash-mismatch/all-zero-digest and non-leaking stream-open errors; hardened `verifyExportParity` to require `readBackVerified == true`, non-null matching `actualRowCount`, and non-null non-zero matching `actualSha256Hex`; zero Android imports)
  - `app/src/main/java/com/reflect/launcher/CollectorStore.kt` (`V08`: added `exportAllCsvVerified(writerProvider, readBackProvider)` running write + close + `CsvExporter.verifyWrittenStream` + `CsvExporter.verifyExportParity` inside the single-writer snapshot transaction via `submitSync`; kept `exportAllCsv(writerProvider)` compiling for Wave 3A, delegating to unverified snapshot path that fails loudly in `verifyExportParity`. `V09`: added `submitSync` helper and routed `insertUsageImportBatch`, `updateSessionContext`, `exportAllCsv`, and `exportAllCsvVerified` through `writerExecutor` when off `writerThreadId` with safe direct execution when already on `writerThreadId`. `V05`: added `queryAllUsageEventsForContext()` with no `WHERE event_wall_ms <= ?` filter ordered `import_batch_id ASC, original_order_index ASC, local_event_id ASC`; kept legacy `queryUsageEventsForContext(upToWallMs)` compiling. `V04`: added `queryLastCompletedImportEnd()` (`status = 'success' AND query_end_wall_ms > 0`) and `hasSuccessfulOrPartialImport()` (`status IN ('success', 'partial') LIMIT 1`). `V01` & `V07`: added `querySessionsForContextReconciliation()`, transactional writer-thread `updateSessionContext(...)` preserving existing gap flags via `mergeGapFlags` and updating `catalogue_seq` only when non-null (`>= 1L`), and `queryCatalogueHistoryAll()` ordered `catalogue_seq ASC, history_id ASC`)
  - `app/src/test/java/com/reflect/launcher/CollectorStorageChecks.kt` (updated `checkNullDisciplineAcrossAllExports` and `checkParityFailureDetectionAndInvariants` to pass read-back verified results and reject unverified/missing/mismatched actual fields; added `checkV08ReadBackVerificationAndRfc4180StreamingParser` covering valid RFC-4180 CSV with embedded CRLF/LF/CR/commas/doubled quotes/Unicode/emoji/NULLs vs quoted `""`, header-only 0-row stream, empty discarded stream, fabricated 64-zero digest in both `verifyWrittenStream` and `verifyExportParity`, single-byte data corruption, invalid UTF-8 byte, truncated stream missing trailing CRLF, header mismatch, count mismatch, non-leaking stream open `IOException`, and malformed RFC-4180 streams; zero Android imports)
- Commands run and actual results (using `CACHE="$HOME/.cache/reflect-build001"`, `JAVA_HOME="$CACHE/jdk"`, `ANDROID_HOME="$CACHE/sdk"`, `GRADLE_USER_HOME="$CACHE/gradle-home"`):
  - Pure-Kotlin import check (`grep -n '^import android\.' CsvExporter.kt CollectorStorageChecks.kt CollectorSchema.kt`): `NO_ANDROID_IMPORTS`.
  - First run of `./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug` exited 1 (`:app:compileDebugKotlin` succeeded; `:app:compileDebugUnitTestKotlin` failed because trailing lambda bound to default 3rd parameter `expectedColumns` on `verifyWrittenStream`). Fixed by replacing the defaulted 3-arg method with a 2-arg `verifyWrittenStream(expected, readStream)` delegating to a 3-arg `verifyWrittenStream(expected, expectedColumns, readStream)`.
  - Second run:
    ```sh
    ./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
    ```
    Result: `BUILD SUCCESSFUL in 1m 40s` (27 actionable tasks: 11 executed, 16 up-to-date). Pre-existing Gradle notice: `WARNING: platform-tools package is not installed.`
  - Lint report `app/build/reports/lint-results-debug.txt`: `0 errors, 12 warnings` (all 12 pre-existing in `AndroidManifest.xml` and `LauncherScreen.kt`; 0 errors and 0 warnings in modified files).
  - Pure-Kotlin JVM checks:
    ```sh
    STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
    "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorStorageChecksKt
    ```
    Result: `CollectorStorageChecks: PASS (8 checks)`.
  - Implementation staged diff checks: `git diff --cached --name-only` listed only the 3 assigned source/test files; `git diff --cached --check` exited 0.
- Unrun checks:
  - `:app:assembleDebug` intentionally NOT run (preserves candidate APK until Wave 3B).
  - `CollectorIntegrationChecksKt` intentionally NOT modified or run (Wave 3B updates it to call `verifyWrittenStream`; running it before Wave 3B would fail the hardened `verifyExportParity`).
  - `SQLiteOpenHelper` Android runtime behavior for new store queries/transactions (`insertUsageImportBatch` via `submitSync`, `queryAllUsageEventsForContext`, `queryLastCompletedImportEnd`, `hasSuccessfulOrPartialImport`, `querySessionsForContextReconciliation`, `updateSessionContext`, `queryCatalogueHistoryAll`, `exportAllCsvVerified` over SAF streams) awaits Wave 3B wiring and physical C12 validation.
  - Zero device/ADB, emulator, network, or collection actions executed.
- Notes for Wave 3B:
  - `CollectorStore.exportAllCsv(writerProvider)` stays compiling for Wave 3A only and now throws `ExportParityException` at runtime because no read-back stream is supplied; Wave 3B must switch `CollectorCoordinator.kt` to `exportAllCsvVerified(writerProvider, readBackProvider)`.
  - `CsvExporter.parseRfc4180RecordCount(utf8Stream)` returns the **total** RFC-4180 record count (including header row if present; `0L` for empty stream); `verifyWrittenStream` sets `actualRowCount = totalRecords - 1L` (header-excluded data row count).
  - `CsvExporter.verifyWrittenStream` closes the stream returned by `readStream`; `parseRfc4180RecordCount` leaves caller stream lifecycle to the caller.
- Blockers: none for Wave 3A integration. No manifest, Gradle, dependency, or other-worker file changes.
