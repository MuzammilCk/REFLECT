# Build 003 · Agent 1 · Session correctness (F1/F2/F4/F5), durable IDs and session events

## Assignment

- Status at dispatch: **assigned (Wave 1)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-agent1` on branch `reflect/build003/agent1`.
- Prerequisite: closed Build 002 commit `649d5791b622df12c2b24921abf6d02799beceaa`. Base commit is the direct child of `649d579` adding all four Build 003 Wave 1 contracts on `main` (exact SHA given in the dispatch prompt and `docs/STATE.md`). Match initial `HEAD` to that SHA, verify branch and clean status, and record it below before editing.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` (§§3, 4, 7, 8), `docs/context.md`, and this contract. Build 002 task records are reference history only.
- **Exact writable paths** (all other paths read-only):
  - `app/src/main/java/com/reflect/launcher/HomeSession.kt`
  - `app/src/main/java/com/reflect/launcher/ProbeLog.kt`
  - `app/src/main/java/com/reflect/launcher/SessionEvents.kt` (new)
  - `app/src/test/java/com/reflect/launcher/HomeSessionChecks.kt`
  - `docs/build003/agent1/TASK.md` (progress section only)

## Objective and required behavior

Fix Build 002 session/logging findings affecting persistent data correctness (`F1`, `F2`, `F4`, `F5`), introduce zero-I/O globally unique cross-process session identifiers, and emit structured pure-Kotlin session/gap events for Wave 2 persistence into SQLite (`home_sessions` and `session_gaps`). Keep `HomeActivity.kt`, `AppLaunch.kt`, `LauncherScreen.kt`, `Selection.kt`, `AndroidManifest.xml`, and `app/build.gradle.kts` untouched and compiling cleanly in Wave 1.

1. **Backwards compatibility:** Preserve `ProbeLog(activity: Activity)`, `register()`, `unregister()`, `record(event: String, value: Boolean? = null)`, `currentSessionId: Long?`, and all nine callbacks / three broadcast actions / existing raw `ReflectHome` fields. Do not parse Logcat. Keep `HomeSession.kt` and `SessionEvents.kt` 100% pure Kotlin (zero Android imports, JVM-testable).
2. **`F1` (`staleInstance`):** When `o.event != "onCreate"` and `instanceId != o.instanceId`, emit `sessionGap` reason `staleInstance` with **`sessionId = null` / omitted** (never attach the newer instance's active `visit`).
3. **`F2` (`onDestroy` without prior `onStop`):** When `onDestroy` arrives with `visit != null` and `changingConfigurations == false` (no preceding configuration-change `onStop`), close the visit with `homeExit` using fixed reason `destroyedWithoutStop`, clear `visit = null`, and mark `eligible = false` (do not leak an open ghost visit into the next `onCreate`). Keep the configuration-recreation path (`onStop(changingConfigurations = true)` followed by `onDestroy`) preserving `visit` and emitting `receiverDetached` gap without splitting the session. Add `isFinishing: Boolean = false` to `HomeSession.Observation` (defaulted for compatibility) and record it alongside `changingConfigurations`. Document this provisional rule clearly for Build 004 C12 trace review.
4. **`F4` (`USER_PRESENT` / missed `SCREEN_ON`):** Clear `screenOff = false` on `USER_PRESENT` when neither lock flag is `true` (keep `homeEntry` strictly gated on `resumed && focused && interactive == true && keyguardLocked == false && deviceLocked == false`). Keep `SCREEN_ON` returning `null` (never infer Home entry solely from the screen lighting up). Keep `SCREEN_OFF` without lock flags emitting `screenOffWithoutLockEvidence` without fabricating a lock exit.
5. **`F5` (raw configuration flags):** In `ProbeLog.kt`, pass `changingConfigurations = (event == "onStop" || event == "onDestroy") && activity.isChangingConfigurations` and `isFinishing = (event == "onStop" || event == "onDestroy") && activity.isFinishing` to `HomeSession.Observation`, and append `changingConfigurations=<true|false> isFinishing=<true|false>` to raw `onStop` and `onDestroy` `ReflectHome` Logcat lines.
6. **Durable cross-process IDs (`SessionEvents.kt`):**
   - Generate one `processRunId: String` per process start (`UUID.randomUUID().toString()` via injectable provider in pure Kotlin so tests are deterministic; no disk I/O on the UI thread).
   - Expose read-only `ProbeLog.processRunId: String` (process-wide companion val) and `ProbeLog.currentSessionKey: String?` (`"$processRunId:$sessionSeq"` when eligible, else `null`) for Wave 2 sharing across `home_sessions`, `launch_events`, `import_log`, and `session_gaps`.
   - Keep `sessionSeq: Long` starting at `1L` within each process run. Never claim cross-process continuity even if `sessionSeq` resets to `1`.
   - Capture `timezoneId: String` (`TimeZone.getDefault().id`), `utcOffsetMs: Int` (`TimeZone.getDefault().getOffset(wallMs)`), and nullable `bootCount: Int?` (`Settings.Global.BOOT_COUNT` via safe `try/catch` in `ProbeLog`, never required, never throwing).
7. **Structured boundary events (`SessionEvents.kt` + optional listener on `ProbeLog`):**
   - Add pure-Kotlin sealed interface `SessionBoundaryEvent`: `Entry(...)`, `Exit(...)`, `Gap(...)` carrying exact Schema v1 fields below, plus optional constructor/property listener `var onBoundaryEvent: ((SessionBoundaryEvent) -> Unit)? = null` (null by default; invoked synchronously with zero disk I/O — Wave 2 hands off to background SQLite writer).
   - Keep `HomeSession.observe(o): String?` working (or delegate from `observeEvent(o): SessionObservationResult`) so existing diagnostics continue emitting `ReflectHome` `homeEntry`, `homeExit`, `sessionGap` lines using `sessionKey` / `sessionId` clearly.

## Shared Build 003 Schema v1 contract (session slice)

Exact `home_sessions` / `home_sessions.csv` fields populated by Agent 1 (context & catalogue columns default `null` in Wave 1 and are enriched in Wave 2):

`session_id` (`TEXT`, `"$processRunId:$sessionSeq"`), `process_run_id` (`TEXT`), `session_seq` (`INTEGER`), `entry_wall_ms` (`INTEGER`), `entry_elapsed_realtime_ms` (`INTEGER`), `exit_wall_ms` (`INTEGER?`), `exit_elapsed_realtime_ms` (`INTEGER?`), `termination_reason` (`TEXT?`: `lock` | `stopped` | `destroyedWithoutStop` | `processGap`), `gap_flag` (`TEXT?`: comma-joined fixed codes), `timezone_id` (`TEXT`), `utc_offset_ms` (`INTEGER`), `boot_count` (`INTEGER?`), `entry_instance_id` (`INTEGER`), `exit_instance_id` (`INTEGER?`).

Fixed gap codes: `processStart`, `staleInstance`, `receiverDetached`, `receiverRegistrationFailed`, `receiverUnregistrationFailed`, `screenOffWithoutLockEvidence`, `unknownState`.

Visits without selections must emit both `Entry` and `Exit` (never suppressed). Never emit `Exit` for a previous process.

## Checks and acceptance criteria

- Update and expand `app/src/test/java/com/reflect/launcher/HomeSessionChecks.kt` (dependency-free pure-Kotlin `main()`):
  - All prior Build 002 transition checks (updated only where `F1`/`F2`/`F4` behavior deliberately changed, recording exact changes).
  - `F1`: `staleInstance` emits `sessionId = null` / no `sessionId=` token even while a newer visit is active.
  - `F2`: non-config `onDestroy` without prior `onStop` emits `homeExit` with `reason=destroyedWithoutStop`, clears `visit`, and next `onCreate` starts clean with no ghost visit; config `onStop(changing=true)` → `onDestroy` → `onCreate` preserves `visit`.
  - `F4`: `SCREEN_OFF` without lock → missed `SCREEN_ON` → `USER_PRESENT` (unlocked, still non-interactive emits no entry) → `onResume`/`onWindowFocusChanged(true)` with `interactive=true` opens/resumes entry cleanly (never stuck on `screenOff`). `SCREEN_ON` alone still emits no entry.
  - `F5`: `changingConfigurations` and `isFinishing` propagate cleanly into `Observation` and raw line formatting helper.
  - Durable IDs: two simulated process runs produce distinct `processRunId` and distinct `sessionKey` even when both start at `sessionSeq=1`; wall-clock jump does not collide or crash; `timezoneId`, `utcOffsetMs`, and nullable `bootCount` preserved; no-selection visit emits both `Entry` and `Exit`.
- Note: `:app:testDebugUnitTest` has **no JUnit runner** in this offline cache and executes `0` tests. Compile with Gradle AND run `HomeSessionChecksKt` directly via cached JDK 17:
  ```sh
  export CACHE="$HOME/.cache/reflect-build001"
  export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
  ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
  STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
  "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.HomeSessionChecksKt
  ```
- Inspect lint output for zero new errors or warnings in touched files. Verify API 30/35 receiver compatibility by inspection.

## Limits and handoff

Build 003 Wave 1 only. No device/ADB access, raw data, personal logs, network, new dependencies, permissions, background work/services/polling, storage/SQLite code (Agent 2 owns that), usage access (Agent 3), catalogue tracking (Agent 4), Activity/manifest/Gradle edits, or experiment collection. No production code in docs.

Before committing, stage only assigned paths; inspect `git diff --cached --name-only`, `git diff --cached`, and `git diff --cached --check` (including privacy). Commit implementation + checks first; then separately commit progress below with baseline SHA, implementation commit ID (never self-referential), exact commands and actual outcomes, unrun checks, provisional assumptions, blockers, and final `git status --short --branch`. Mark at most **ready for integration**. Leave worktree intact; no merging, pushing, or stage changes.

## Progress

Status: **ready for integration** (Wave 1).

### Baseline and implementation commit

- Baseline HEAD verified before editing: `547fd68a708bc507f0e15a0419713e1d09c53b51` on branch `reflect/build003/agent1` (clean status).
- Implementation + checks commit: `302367df9b8cbefddde325a3b946550633115898`.

### Changes

- `HomeSession.kt`: added `isFinishing`, `timezoneId`, `utcOffsetMs`, nullable `bootCount` to `Observation` with compatibility defaults; `processRunId` constructor (pure Kotlin); `sessionKey` / `currentSessionKey`; `observeEvent` returning `SessionObservationResult` while `observe` still returns the diagnostic string. F1: `staleInstance` gap omits `sessionId`/`sessionKey` and attaches no session. F2: non-config `onDestroy` with an open visit exits with `destroyedWithoutStop` and clears the visit; config `onDestroy(changingConfigurations=true)` keeps the visit and emits `receiverDetached`. F4: `USER_PRESENT` clears `screenOff` only with explicit `keyguardLocked=false && deviceLocked=false`; entry gating unchanged; `SCREEN_ON` still never enters. Gap flags accumulate per visit for `home_sessions.gap_flag`.
- `SessionEvents.kt` (new, pure Kotlin): `generateProcessRunId` with injectable provider; fixed gap-code and termination-reason constants; `SessionObservationResult`; sealed `SessionBoundaryEvent` (`Entry`, `Exit`, `Gap`) with Schema v1 fields; `formatRawEventLine` raw-line helper.
- `ProbeLog.kt`: exposed companion `processRunId`, `currentSessionKey`, optional `onBoundaryEvent` listener (sync, exception-safe, no I/O); F5 passes `changingConfigurations`/`isFinishing` for `onStop`/`onDestroy` and appends them to raw `ReflectHome` lines; captures timezone ID, UTC offset at `wallMs`, and safe nullable `Settings.Global.BOOT_COUNT`. Existing API (`ProbeLog(activity)`, `register()`, `unregister()`, `record()`, `currentSessionId`) preserved.
- `HomeSessionChecks.kt`: updated existing transition checks for the new `sessionKey` diagnostic token and `changing=true` on the configuration-change destroy; added F1/F2/F4/F5 checks and durable-ID, wall-clock jump, timezone/offset/nullable bootCount and no-selection Entry+Exit checks.
- `HomeActivity.kt`, `AppLaunch.kt`, `LauncherScreen.kt`, `Selection.kt`, manifest, Gradle, and all other paths untouched.

### Commands and actual results

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
# BUILD SUCCESSFUL (45 actionable tasks; exit 0)
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
"$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.HomeSessionChecksKt
# HomeSessionChecks: PASS (exit 0)
```

- Lint: no findings in touched files; existing unrelated manifest warning remains.
- `:app:testDebugUnitTest` not run as a test source; no JUnit runner in the offline cache (0 JUnit tests).
- Pure-Kotlin check: no `import android` lines in `HomeSession.kt` or `SessionEvents.kt`.
- Stage/commit checks: `git diff --cached --name-only` showed only the four assigned paths; `git diff --cached --check` clean; privacy scan found no sensitive data.

### Unrun checks

- No physical C12 / ADB / Logcat verification; `Settings.Global.BOOT_COUNT`, real `isChangingConfigurations`/`isFinishing` values, and receiver API 30/35 behavior are only checked by inspection and compilation.
- No device or emulator validation of `USER_PRESENT`/`SCREEN_OFF` ordering.

### Provisional assumptions (for Build 004 C12 trace review)

- `destroyedWithoutStop` is provisional: any non-configuration `onDestroy` with an open visit closes it; verify real C12 traces before freezing.
- `USER_PRESENT` clears `screenOff` only on explicit `keyguardLocked=false && deviceLocked=false`.
- `SCREEN_ON` never creates or resumes a Home entry on its own.
- Session sequence starts at 1 per process run; cross-process continuity is never claimed; `processRunId` comes from a random UUID per process start (no disk I/O).

### Blockers and handoff notes

- No blockers. Wave 2 wiring (Activity, AppLaunch, persistence handoff) remains outside this task.
- Handoff: worktree left intact; no merge, push, or stage changes. Final `git status --short --branch` after the progress commit recorded in the handoff response.

---

## Wave 2 Assignment · Collector wiring, UI controls, manifest & targeted fixes

- Status at dispatch: **assigned (Wave 2)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave2-agent1` on branch `reflect/build003/agent1-w2`.
- Prerequisite: integrated Wave 1 commit on `main` (`7f2f29c` — all 4 Wave 1 branches merged, 6/6 JVM suites passed). Exact Wave 2 base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/main/java/com/reflect/launcher/UsageImportLogic.kt`
  - `app/src/test/java/com/reflect/launcher/UsageImportChecks.kt`
  - `app/src/main/java/com/reflect/launcher/CatalogueTracker.kt`
  - `app/src/main/java/com/reflect/launcher/AppLaunch.kt`
  - `app/src/main/java/com/reflect/launcher/CollectorCoordinator.kt` (new)
  - `app/src/main/java/com/reflect/launcher/HomeActivity.kt`
  - `app/src/main/java/com/reflect/launcher/LauncherScreen.kt`
  - `app/src/main/AndroidManifest.xml`
  - `app/build.gradle.kts`
  - `docs/build003/agent1/TASK.md` (Wave 2 Progress section only)

### Required behavior

1. **Fix Wave 1 cross-batch clock-jump false positive (`UsageImportLogic.kt:468-485`):** Group the `inStreamClockJump` check **by `importBatchId`** so overlapping import batches (or `batchOrder == null` rows read back from SQLite) never trigger a false `clockJump`. Keep genuine within-batch backward jumps detected. Add an overlapping-batch regression check in `UsageImportChecks.kt`.
2. **Harden `CatalogueTracker.kt`:** Guard `info.componentName` in `try/catch(RuntimeException)` (line 279) and serialize `loadBaselineHistory()` + `appendCatalogueBatch()` via the coordinator/writer so rapid callbacks can never collide on `catalogue_seq`.
3. **Update `AppLaunch.kt`:** Accept `processRunId: String = ProbeLog.processRunId` and optional `onLaunchPersisted: ((LaunchEventRow) -> Unit)? = null`. Emit Schema v1 `LaunchEventRow` with `selection_id = "$processRunId:$selectionSeq"`, `session_id = sessionKey` (nullable — preserve orphan taps!), `app_id = "$pkg/$cls@u$userSerial"` (or `"@u_unknown"`), `user_serial` (`null` if unknown), `launch_result` (`requested` | `failed`; `requested` ≠ render), `failure_category`, `timezone_id`, `utc_offset_ms`, `boot_count` (nullable). Never log labels/inventory/exception text; keep `result=requested` diagnostic wording unchanged.
4. **Create `CollectorCoordinator.kt` (process/application-scoped holder):**
   - Own `CollectorStore(appContext)` and `CatalogueTracker(appContext, ...)` at process scope (never retain an `Activity`, never block `Activity.onDestroy()` with `awaitTermination`).
   - Connect `ProbeLog.onBoundaryEvent`: enqueue `Entry` (`home_sessions` with `prev_app_*`/`context_status`/`exclusion_policy_version` and current `catalogue_seq` resolved off the UI thread!), `Exit` (updating `exit_*`, `termination_reason`, `gap_flag`, `exit_instance_id`), and `Gap` (`session_gaps` + in-session `gap_flag`). **Zero disk I/O on the UI thread!**
   - Handle `bootCount` `Int? ↔ Long?` conversion cleanly for `UsageImportLogic`.
   - Provide background-thread `importUsageNow(onDone)` using `UsageImporter.importRange` (bounded window, e.g., from last successful `query_end_wall_ms` or recent 24h on first import, passing `previousQueryEndWallMs` to record gaps!) + `CollectorStore.insertUsageImportBatch` (recording actual SQLite `raw`/`inserted`/`deduplicated` counts).
   - Provide background-thread `exportAllCsvToTree(treeUri, onDone)` creating a timestamped subfolder (e.g., `reflect-export-<wallMs>`, or fallback prefixed filenames) via `DocumentsContract` + UTF-8 `OutputStreamWriter` wrapped in `CollectorStore.exportAllCsv` (no storage permission!).
   - Provide non-sensitive `CollectorSummaryCounts` snapshot + last import/export status text (counts, schema/export version, error count, permission state — zero app names/events/inventory in Logcat!).
   - Zero background polling, `WorkManager`, `JobScheduler`, `AlarmManager`, network calls, or automatic uploads.
5. **Wire `HomeActivity.kt`:** Connect `CollectorCoordinator`, `ProbeLog.onBoundaryEvent`, `AppLaunch` (passing `probe.currentSessionKey` too — keeping `probe.currentSessionId` intact for existing raw logs!), `CatalogueTracker.start()`/`stop()` scoped to Activity/process lifecycle, and SAF `ACTION_OPEN_DOCUMENT_TREE` via `startActivityForResult` / `onActivityResult` (no AndroidX dependency!). Keep all 9 callbacks, dynamic receiver, `singleTask` Home, Back consumption, and recovery intact.
6. **Minimal collector controls in `LauncherScreen.kt`:** Keep the alphabetical app list 100% pure (zero search, ranking, highlighting, or recommendations). Add below recovery controls and above the list: `"Usage access settings"` (opens `UsageImporter.createUsageAccessSettingsIntent()` with `ACTION_SETTINGS` fallback), `"Import usage events"`, `"Export CSVs"`, and one non-sensitive status line (permission status, table counts, `lastCatalogueSeq`, `writeErrorCount`, last import/export result). Update line 432 (`L2`) wording to state accurately that `<queries>` declares `MAIN`+`LAUNCHER` discovery without `QUERY_ALL_PACKAGES`, and only optional user-granted Usage access is declared for the Build 003 importer.
7. **Manifest & version:**
   - `app/src/main/AndroidManifest.xml`: add ONLY `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" />` (add `xmlns:tools` + `tools:ignore="ProtectedPermissions"` only if lint flags error), change `android:label` to `"REFLECT Data Collector"`, keep `<queries>` (`MAIN`+`LAUNCHER` only outside `<application>`), `allowBackup="false"`, `enableOnBackInvokedCallback="false"`, `exported="true"`, `launchMode="singleTask"`, zero other permissions/services/static receivers, and include a final newline (`L3`).
   - `app/build.gradle.kts`: bump ONLY `versionCode = 3` and `versionName = "003"`. Zero new external dependencies.

### Checks, privacy & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
CPBASE="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB"
for entry in HomeSessionChecksKt LauncherScreenChecksKt SelectionChecksKt CollectorStorageChecksKt UsageImportChecksKt CatalogueChecksKt; do
  "$JAVA_HOME/bin/java" -cp "$CPBASE" "com.reflect.launcher.$entry"
done
APK="app/build/outputs/apk/debug/app-debug.apk"
sha256sum "$APK"
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --verbose "$APK"
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump permissions "$APK"
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump badging "$APK" | grep -E '^(package:|application:|application-label:)'
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump xmltree "$APK" --file AndroidManifest.xml
```

Verify zero lint errors, zero new unapproved permissions, zero services/static receivers, zero Logcat inventory dumps, and note `:app:testDebugUnitTest` executes 0 JUnit tests. Commit implementation + checks first; separately commit Wave 2 Progress below (preserving Wave 1 progress). Mark at most **ready for integration**. No device/ADB access, no merge/push, leave worktree intact.

### Wave 2 Progress

Status: **ready for integration** (Wave 2).

#### Baseline and implementation commit

- Baseline HEAD verified before editing: `11d903cc89c6e797ef5e6ffa2cb82af27fb65363` on branch `reflect/build003/agent1-w2` (clean status).
- Implementation + checks commit: `b11ddc43f8b857f36ab4c14245d7ceb15ddc07ec` (9 files: `UsageImportLogic.kt`, `UsageImportChecks.kt`, `CatalogueTracker.kt`, `AppLaunch.kt`, `CollectorCoordinator.kt` (new), `HomeActivity.kt`, `LauncherScreen.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`).

#### Changes

- `UsageImportLogic.kt`: `inStreamClockJump` is now checked separately per `importBatchId` (ordered by batch order then original order within each batch). Overlapping batches or SQLite rows with `batchOrder == null` no longer combine into a false clock jump. Genuine within-batch backward jumps are still detected.
- `UsageImportChecks.kt`: added `checkOverlappingBatchClockJumpScope` covering two overlapping `batchOrder = null` batches (resolves as `resolved`, not `clockJump`) and a within-batch backward jump (still `clockJump`).
- `CatalogueTracker.kt`: guarded `info.componentName` with `try/catch(RuntimeException)`; added optional `storageSerializer` used by the coordinator so baseline load, diff and batch append run serialized through the store writer.
- `AppLaunch.kt`: added `processRunId` (default `ProbeLog.processRunId`) and `onLaunchPersisted`; `select` accepts optional `sessionKey`. Emits Schema v1 `LaunchEventRow` (`selection_id = "$processRunId:$selectionSeq"`, nullable `session_id` for orphan taps, `app_id = "$pkg/$cls@u$serial|@u_unknown"`, `launch_result` requested/failed, `failure_category`, `timezone_id`, `utc_offset_ms`, nullable `boot_count`). Diagnostic `result=requested` wording unchanged; no labels/inventory/exception text logged.
- `CollectorCoordinator.kt` (new): process/application-scoped singleton holding `applicationContext`, `CollectorStore` and `CatalogueTracker`, with one background daemon executor (`reflect-collector`). Boundary callbacks from `ProbeLog` only enqueue tasks. Entry task flushes/reads summary, resolves previous-app context off the UI thread (usage access, import availability, catalogue sequence) and inserts `home_sessions`; Exit updates exit fields/termination reason/gap flags; Gap inserts `session_gaps`. Launch events persist off the UI thread. Catalogue scan results append through the store with baseline/append serialized via `storageSerializer` (`synchronized` + `store.flush`). On-demand `importUsageNow` uses `UsageImporter.importRange` (last successful `query_end_wall_ms` or 24h first window, `previousQueryEndWallMs` passed) and `CollectorStore.insertUsageImportBatch` recording actual SQLite raw/inserted/deduplicated counts, converting `Int? -> Long? -> Int?` safely. On-demand `exportAllCsvToTree` creates a timestamped `reflect-export-<wallMs>` SAF subfolder (fallback prefixed filenames) via `DocumentsContract` + UTF-8 `OutputStreamWriter` and `CollectorStore.exportAllCsv`. Non-sensitive status snapshot/format text only (counts, versions, permission state, last import/export result); zero polling/services/scheduling/network/Logcat dumps; no Activity retention.
- `HomeActivity.kt`: wires coordinator, `ProbeLog.onBoundaryEvent`, `AppLaunch` (passing `currentSessionId` and `currentSessionKey`), catalogue start/stop in `onStart`/`onStop`, SAF `ACTION_OPEN_DOCUMENT_TREE` via `startActivityForResult`/`onActivityResult`, and the three collector actions with status refresh. All nine callbacks, dynamic receiver, `singleTask` Home, Back consumption and recovery preserved. `onDestroy` does not close the processor await termination.
- `LauncherScreen.kt`: added `"Usage access settings"`, `"Import usage events"`, `"Export CSVs"` and one non-sensitive status line below recovery controls and above the list; alphabetical list logic unchanged. Updated the L2 wording to state `<queries>` declares `MAIN`+`LAUNCHER` without `QUERY_ALL_PACKAGES` and only optional user-granted Usage access is declared.
- `AndroidManifest.xml`: added only `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" />` (with `xmlns:tools` + `tools:ignore="ProtectedPermissions"` because lint flagged `ProtectedPermissions` as an error; no other permission attributes), label `REFLECT Data Collector`, kept `<queries>` outside `<application>`, `allowBackup="false"`, `enableOnBackInvokedCallback="false"`, exported `singleTask` Home, zero services/static receivers, final newline restored (L3).
- `app/build.gradle.kts`: bumped only `versionCode = 3` and `versionName = "003"`; zero new dependencies.

#### Commands and actual results

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
# First run: lintDebug FAILED (1 error: ProtectedPermissions on PACKAGE_USAGE_STATS); fixed with tools:ignore.
# Final run: BUILD SUCCESSFUL (45 actionable tasks; exit 0)
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
CPBASE="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB"
for entry in HomeSessionChecksKt LauncherScreenChecksKt SelectionChecksKt CollectorStorageChecksKt UsageImportChecksKt CatalogueChecksKt; do
  "$JAVA_HOME/bin/java" -cp "$CPBASE" "com.reflect.launcher.$entry"
done
# HomeSessionChecks: PASS (exit 0)
# LauncherScreenChecks: PASS (exit 0)
# SelectionChecks: PASS (10 checks, exit 0)
# CollectorStorageChecks: PASS (7 checks, exit 0)
# UsageImportChecks: PASS (exit 0)
# CatalogueChecks: PASS (7 checks, exit 0)
APK="app/build/outputs/apk/debug/app-debug.apk"
sha256sum "$APK"
# 74fd1bb2438bef7249743638f8a2477335f77e8505abc60abb1dd50013c1fcd0  app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --verbose "$APK"
# Verifies; v2 true; v1/v3/v3.1/v4 false; 1 signer
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump permissions "$APK"
# uses-permission: name='android.permission.PACKAGE_USAGE_STATS' (only)
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump badging "$APK" | grep -E '^(package:|application:|application-label:)'
# package: com.reflect.launcher versionCode=3 versionName=003 minSdk 30 targetSdk 35
# application: label='REFLECT Data Collector'
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump xmltree "$APK" --file AndroidManifest.xml
# one uses-permission PACKAGE_USAGE_STATS; queries MAIN+LAUNCHER outside application;
# allowBackup=false; one exported singleTask HomeActivity with enableOnBackInvokedCallback=false;
# zero services, static receivers or providers.
```

- Lint: 0 errors, 12 warnings (3 manifest warnings in pre-existing categories `UnusedAttribute`/`DataExtractionRules`/`MissingApplicationIcon`; 9 `SetTextI18n` warnings on existing English UI literals in `LauncherScreen.kt`; no new warning categories).
- `:app:testDebugUnitTest` executes 0 JUnit tests (no JUnit dependency in the offline cache); standalone JVM suites are the executed test evidence above.
- Stage/commit checks: `git diff --cached --name-only` showed only the 9 implementation/check paths above; `git diff --cached --check` clean; privacy scan found no raw traces, device identifiers, personal data or paths.

#### Unrun checks

- No physical C12 / ADB / Logcat verification. Usage access grant flow, `UsageStatsManager.queryEvents` retention window, SAF tree picker/document creation, catalogue callback timing on Realme UI, and real `onStart`/`onStop`/`onDestroy` persistence ordering are unverified on device.
- `CollectorCoordinator` and the Android wiring (`HomeActivity`, `AppLaunch`, `CatalogueTracker` Android calls, SAF export) are compile-checked only; no standalone JVM/Android runtime tests exist for these Android classes (same gap as F7).
- `:app:testDebugUnitTest` ran 0 JUnit tests.

#### Assumptions and provisional decisions

- Entry context resolution treats `import_log` having any row as import-available; if no rows exist the context is `pendingImport` (off-UI-thread read via `querySummaryCounts`). Failed-only imports still mark import-available; permission state then yields `missingUsageAccess`.
- First import uses a 24h window ending now; later imports start at the last `success`/`partial` `query_end_wall_ms`. A backward wall-clock jump passes the invalid range through to `UsageImporter` and records it as a failed import rather than clamping.
- In-session gap flags are persisted on `home_sessions.gap_flag` at Exit from the accumulated `Exit.gapFlags`; `session_gaps` receives each Gap row (with `session_id = sessionKey` when attached, null for `staleInstance`).
- Catalogue synchronization serializes baseline read + diff + append with `synchronized(catalogueLock)` and `CollectorStore.flush()` before/after; this assumes the store's single writer is the only other DB writer. Imports write synchronously on the coordinator executor (off UI thread) and could contend with a queued catalogue write at the SQLite layer only.
- SAF export falls back to prefixed filenames in the chosen tree document if subfolder creation returns null/throws.

#### Blockers and handoff notes

- No blockers. All writable paths are within the assigned scope; `HomeSession.kt`, `ProbeLog.kt`, `SessionEvents.kt`, `Selection.kt`, `UsageImporter.kt`, `CollectorStore.kt`, `CatalogueTracker.kt` dependencies and tests other than `UsageImportChecks.kt` were left untouched.
- Handoff: worktree left intact; no merge, push or stage changes. Final `git status --short --branch` after this progress commit recorded in the handoff response.

---

## Wave 3A Assignment · Correction Wave (`V06`, `V09` UI-thread IPC, `HomeActivity` teardown/SAF)

- Status at dispatch: **assigned (Wave 3A)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent1` on branch `reflect/build003/agent1-w3`.
- Prerequisite: Build 003 candidate `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` (`0e49dfc` state record; Codex verdict `BLOCKED`). Exact Wave 3A base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/main/java/com/reflect/launcher/Selection.kt`
  - `app/src/main/java/com/reflect/launcher/AppLaunch.kt`
  - `app/src/main/java/com/reflect/launcher/ProbeLog.kt`
  - `app/src/main/java/com/reflect/launcher/HomeActivity.kt`
  - `app/src/test/java/com/reflect/launcher/SelectionChecks.kt`
  - `app/src/test/java/com/reflect/launcher/HomeSessionChecks.kt`
  - `docs/build003/agent1/TASK.md` (Wave 3A Progress section only; preserve Wave 1 & Wave 2)

### Required fixes

1. **`V06` (High — Logcat privacy violation):** In `Selection.kt:33-42`, remove `component=...` and `userSerial=...` from `SelectionRecord.formatLogLine()` for `event=appTap` so **zero** package names, class names, app labels, or profile serials are ever emitted to Logcat (`ReflectHome`). Keep `componentRef` and `userSerial` strictly in memory on `SelectionRecord` so `AppLaunch.buildLaunchEventRow()` still persists full `app_id`, `package_name`, `class_name`, and `user_serial` into SQLite `launch_events` (exported locally only). You may log non-identifying booleans (`hasTarget=true|false`) if helpful, never any string identifier. Keep `result=requested` ≠ render wording intact.
2. **`V09` (Medium — synchronous UI-thread provider/IPC queries):**
   - In `ProbeLog.kt:85, 136-140`, remove synchronous `Settings.Global.getInt(..., BOOT_COUNT)` from `record()`; accept optional `bootCountProvider: () -> Int? = { null }` (Wave 3B supplies background-cached value).
   - In `AppLaunch.kt:55, 146-157, 190-199`, remove synchronous `Settings.Global.getInt` and `UserManager.getSerialNumberForUser` from `select()` / `buildLaunchEventRow()`; accept optional `bootCountProvider: () -> Int? = { null }` and `userSerialProvider: (UserHandle) -> Long? = { null }` (Wave 3B supplies background-cached values; unknown serial stays `null` / `@u_unknown`, never guessed `0`!). Preserve existing constructor defaults and `select(component, user, sessionId, sessionKey)` signature so Wave 3A compiles cleanly against untouched `CollectorCoordinator.kt` / `LauncherScreen.kt`.
3. **Additional findings in `HomeActivity.kt`:**
   - Lines `67-69`: call `probe.unregister()` **before** setting `probe.onBoundaryEvent = null` so any `receiverUnregistrationFailed` gap reaches persistence.
   - Lines `131-138`: add `putExtra(Intent.EXTRA_LOCAL_ONLY, true)` to the `ACTION_OPEN_DOCUMENT_TREE` intent as a local-storage hint (providers may still ignore hints; owner procedure retains local-only instruction).
4. **Regression checks (production-path):**
   - `SelectionChecks.kt`: update existing assertions AND add explicit `V06` regression check verifying `formatLogLine()` contains NO `component=`, NO `userSerial=`, NO package/class substring, and NO numeric serial, while in-memory `SelectionRecord` retains sanitized `componentRef` and normalized `userSerial` for SQLite persistence. Keep all exception-suppression, rapid-tap, orphan-null-session, and failure-category checks intact.
   - `HomeSessionChecks.kt`: add explicit check verifying `receiverUnregistrationFailed` emits a `SessionBoundaryEvent.Gap` while listener is attached and `bootCount = null` is accepted cleanly without inventing `0`.

### Checks & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
CPBASE="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB"
for entry in HomeSessionChecksKt SelectionChecksKt; do
  "$JAVA_HOME/bin/java" -cp "$CPBASE" "com.reflect.launcher.$entry"
done
```

Do **not** run `:app:assembleDebug` (preserve candidate APK on disk until Wave 3B integrates). Zero new dependencies, zero device/ADB access, zero Logcat package/serial leaks, no merge/push. Commit implementation + checks first, then Wave 3A Progress separately; mark at most **ready for integration**.

### Wave 3A Progress

Status: **ready for integration** (Wave 3A).

#### Baseline and implementation commit

- Baseline HEAD verified before editing: `09611ca2e0e502177a3811692a471912b1a54b99` on branch `reflect/build003/agent1-w3` (clean status).
- Implementation + checks commit: `72e889b2df776a829df964d781c9e9c46db6b3f5` (6 files: `Selection.kt`, `AppLaunch.kt`, `ProbeLog.kt`, `HomeActivity.kt`, `SelectionChecks.kt`, `HomeSessionChecks.kt`).

#### Changes

- `Selection.kt`: **V06** — removed `component=` and `userSerial=` from `SelectionRecord.formatLogLine()` for `event=appTap`, emitting only non-identifying `hasTarget=<true|false>` while keeping sanitized `componentRef` and normalized `userSerial` strictly in memory for local SQLite `launch_events` persistence; updated `sanitizeLogToken` to return `SelectionRecord.UNKNOWN` for blank strings so whitespace-only targets normalize consistently (`hasTarget=false`); `result=requested` wording unchanged.
- `ProbeLog.kt`: **V09** — removed synchronous `Settings.Global.getInt(..., BOOT_COUNT)` (and unused `android.provider.Settings` import); added optional `bootCountProvider: () -> Int? = { null }` wrapped in safe `try/catch(Exception)` preserving existing `ProbeLog(activity)` and `ProbeLog(activity, onBoundaryEvent)` constructor compatibility.
- `AppLaunch.kt`: **V09** — removed synchronous `Settings.Global.getInt` and `UserManager.getSerialNumberForUser` (and unused `UserManager`/`Settings` imports and unused `activity` local in `buildLaunchEventRow`); added optional `bootCountProvider: () -> Int? = { null }` and `userSerialProvider: (UserHandle) -> Long? = { null }` preserving existing constructor defaults and `select(component, user, sessionId, sessionKey)` signature; unknown/negative serial remains `null` (`@u_unknown`).
- `HomeActivity.kt`: called `probe.unregister()` before `probe.onBoundaryEvent = null` in `onDestroy()` so any `receiverUnregistrationFailed` gap reaches the listener; added `putExtra(Intent.EXTRA_LOCAL_ONLY, true)` on `ACTION_OPEN_DOCUMENT_TREE` as a local-storage hint (providers may still ignore hints).
- `SelectionChecks.kt`: updated `orderPairAndTargetPreserved`, `userSerialFormatting`, and `logTokenSanitizationAndMissingResultFallback` for the non-identifying `appTap` Logcat line while checking retained in-memory `componentRef`/`userSerial`; added `v06NoIdentifiersInAppTapLogLine` asserting zero `component=`, `userSerial=`, package, class, or serial substrings in both `appTap` and `launchResult` lines plus blank/empty/negative normalization; kept all other checks intact (11 checks total).
- `HomeSessionChecks.kt`: added explicit check for default `Observation.bootCount == null` and `receiverUnregistrationFailed` emitting `SessionBoundaryEvent.Gap` (both active-visit attached and idle null-session) with `bootCount == null`, preserving `receiverUnregistrationFailed` in `Exit.gapFlags`.

#### Commands and actual results

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
# First run: BUILD SUCCESSFUL in 1m 54s (27 executed); HomeSessionChecks: PASS;
#   SelectionChecks failed [v06NoIdentifiersInAppTapLogLine] because sanitizeLogToken("   ") produced "___".
#   Fixed sanitizeLogToken to treat blank strings as UNKNOWN.
# Final run: BUILD SUCCESSFUL in 2m 41s (9 executed, 18 up-to-date; pre-existing platform-tools cache warning)
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
CPBASE="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB"
for entry in HomeSessionChecksKt SelectionChecksKt; do
  "$JAVA_HOME/bin/java" -cp "$CPBASE" "com.reflect.launcher.$entry"
done
# HomeSessionChecks: PASS (exit 0)
# SelectionChecks: PASS (11 checks, exit 0)
```

- Lint (`app/build/reports/lint-results-debug.txt`): `0 errors, 12 warnings` (3 pre-existing manifest warnings + 9 pre-existing `SetTextI18n` warnings in `LauncherScreen.kt`; 0 warnings in touched files).
- Static checks: `git grep` confirmed zero remaining `Settings.Global.getInt`/`getSerialNumberForUser`/`UserManager` in `ProbeLog.kt` and `AppLaunch.kt`, and zero `component=`/`userSerial=` in `Selection.kt`.
- `:app:assembleDebug` was **not** run (candidate APK preserved on disk per instructions).
- Stage/commit checks on `72e889b2df776a829df964d781c9e9c46db6b3f5`: `git diff --cached --name-only` showed only the 6 assigned code/test files; `git diff --cached --check` clean; privacy scan clean (synthetic `com.example.*` / `com.private.sample` fixtures only).

#### Unrun checks

- No `:app:assembleDebug` rebuild (deferred to Wave 3B integration).
- No Android runtime/Robolectric tests for `ProbeLog`, `AppLaunch`, or `HomeActivity` wiring; `ProbeLog`/`AppLaunch` provider injection and `HomeActivity` teardown ordering/`EXTRA_LOCAL_ONLY` are compile-checked and inspected only.
- No device/ADB/Logcat testing; Wave 3B must pass background-cached `bootCountProvider` and `userSerialProvider` into `ProbeLog` and `AppLaunch`.
- `:app:testDebugUnitTest` executes 0 JUnit tests (no JUnit runner in offline cache).

#### Blockers and handoff notes

- No blockers. Wave 1 and Wave 2 sections above preserved verbatim. All changes stayed within the 7 writable paths; `CollectorCoordinator.kt`, `LauncherScreen.kt`, manifest, Gradle, and other tests untouched.
- Handoff: worktree left intact; no merge, push, or collection. Final `git status --short --branch` after this progress commit reported in the handoff response.

---

## Wave 3B Assignment · Final Correction Wiring (`V01`, `V04`, `V05`, `V07`, `V08`, `V09`, `V10`) + Production-Path Regression Checks

- Status at dispatch: **assigned (Wave 3B)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave3b-agent1` on branch `reflect/build003/agent1-w3b`.
- Prerequisite: integrated Wave 3A commit on `main` (`6a38b1604851c5aefc3578c4de35049e52d7fd19`, 6/6 JVM suites passed, 0 lint errors / 13 warnings). Exact Wave 3B base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/main/java/com/reflect/launcher/CollectorStore.kt` (ONLY widen `querySessionsForContextReconciliation` for the `V01` stale-`resolved` edge case below!)
  - `app/src/main/java/com/reflect/launcher/CollectorCoordinatorLogic.kt` (new, pure Kotlin — zero Android imports)
  - `app/src/main/java/com/reflect/launcher/CollectorCoordinator.kt`
  - `app/src/main/java/com/reflect/launcher/HomeActivity.kt`
  - `app/src/main/java/com/reflect/launcher/LauncherScreen.kt`
  - `app/src/test/java/com/reflect/launcher/CollectorCoordinatorChecks.kt` (new, pure Kotlin)
  - `app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt`
  - `docs/build003/agent1/TASK.md` (Wave 3B Progress section only; preserve Wave 1, 2, 3A)

### Required fixes

1. **`V01` stale-`resolved` edge case (`CollectorStore.kt` + `CollectorCoordinatorLogic.kt` + `CollectorCoordinator.kt`):**
   - `CollectorStore.querySessionsForContextReconciliation()` currently skips `context_status = 'resolved'`, which would miss **`Import A → open B → return Home (resolves stale A as 'resolved'!) → Import B`**!
   - Add `querySessionsForContextReconciliation(fromEntryWallMs: Long? = null)` (or `querySessionsReconcilableFrom(minEntryWallMs: Long)`) returning sessions where `context_status IS NULL OR context_status IN ('pendingImport', 'missingUsageAccess', 'noPriorRealApp')` **OR** `(fromEntryWallMs != null AND entry_wall_ms >= fromEntryWallMs)`.
   - After every `success` or `partial` import in `CollectorCoordinator`, call `reconcileSessionsAfterImport(importStartWallMs, usageAccessGranted, importAvailable)` using `store.queryAllUsageEventsForContext()` (`V05`!) and `store.queryCatalogueHistoryAll()` (`V07`!), updating changed sessions transactionally via `store.updateSessionContext(...)` (merging `"unverifiedExclusions"` into `gap_flag` whenever `context.hasUnverifiedExclusions == true`!).
2. **`CollectorCoordinatorLogic.kt` (new, pure Kotlin, zero Android imports):**
   - `enum class ImportMode { INCREMENTAL, OVERLAP_1H }`
   - `computeNextImportWindow(lastCompletedEndWallMs: Long?, nowWallMs: Long, mode: ImportMode, maxWindowMs: Long = 24h, overlapMs: Long = 1h)`:
     - `INCREMENTAL`: `start = if (lastCompletedEndWallMs != null) maxOf(lastCompletedEndWallMs, nowWallMs - maxWindowMs) else nowWallMs - maxWindowMs`; `previousQueryEndWallMs = lastCompletedEndWallMs`. (`partial`, `failed`, `permissionDenied` NEVER advance watermark — `V04`!; >24h elapsed produces honest `unqueriedGap` — `V10`!)
     - `OVERLAP_1H`: `start = nowWallMs - overlapMs`; `previousQueryEndWallMs = lastCompletedEndWallMs` (explicit manual overlap re-import for `B03-03` dedup verification — `V10`!).
   - `shouldReconcileSession(session, minEntryWallMs)`: true when `contextStatus == null`, `contextStatus in {pendingImport, missingUsageAccess, noPriorRealApp}`, OR `(minEntryWallMs != null && session.entryWallMs >= minEntryWallMs)`.
   - `resolveSessionContextAndCatalogue(entryWallMs, allEvents, usageAccessGranted, importAvailable, policy, catalogueHistory)`: calls `UsageImportLogic.resolvePreviousAppContext` (unfiltered `allEvents` — `V05`!) AND `CatalogueLogic.reconstructAtWallMsWithStatus(catalogueHistory, entryWallMs).targetSeq` (entry-bounded, never future batch — `V02`/`V07`!), and computes `gapFlagToMerge = if (ctx.hasUnverifiedExclusions) "unverifiedExclusions" else null`!
   - `computeSessionContextUpdate(existing, resolved)`: returns `null` if all context/catalogue/gap fields are already identical, else the exact update payload (keeping `clockJump` honest!).
3. **`CollectorCoordinator.kt` wiring:**
   - **`V04`:** Use `store.queryLastCompletedImportEnd()` (`status = 'success'` ONLY; never `'partial'`, `'failed'`, `'permissionDenied'`).
   - **`importAvailable`:** Use `store.hasSuccessfulOrPartialImport()` (excludes `'failed'` and `'permissionDenied'`).
   - **`V05`:** Use `store.queryAllUsageEventsForContext()` (no `WHERE event_wall_ms <= ?` strip!).
   - **`V07`:** Compute `catalogue_seq` on `persistEntry` (and reconciliation) using `CatalogueLogic.reconstructAtWallMsWithStatus(store.queryCatalogueHistoryAll(), entry.wallMs).targetSeq` (never `summary.lastCatalogueSeq`!).
   - **`V08`:** Switch `performTreeExport` to `store.exportAllCsvVerified(writerProvider, readBackProvider)`, tracking each created `documentUri` in a local map keyed by `fileName` so `readBackProvider(fileName)` opens `resolver.openInputStream(createdUri)` after the `Writer` closes! Report `"ok files=... rows=... verified=true"` only when `ExportSummary.parityVerified == true` (fail loudly as `"failed"` on `ExportParityException`).
   - **`V09`:** Maintain background-populated `@Volatile var cachedBootCount: Int? = null` (refreshed on `reflect-collector` executor) and `ConcurrentHashMap<UserHandle, Long>` `userSerialCache` (populated on background thread during `refreshStatus()` / `startCatalogue()` / `CatalogueTracker` scan — add optional `onProfileSerialResolved: ((UserHandle, Long?) -> Unit)?` or read `userManager.getSerialNumberForUser` inside a background helper on `reflect-collector` so zero `Settings`/`UserManager` IPC runs on the UI thread!). Expose `cachedBootCount(): Int?` and `cachedUserSerial(user: UserHandle): Long?`. Pass `bootCountProvider = { cachedBootCount() }` to `CatalogueTracker` too!
   - **`V10`:** Add `importUsageOverlap1h(onDone)` delegating to a shared `performImport(ImportMode.OVERLAP_1H, onDone)` (reusing `performImport(ImportMode.INCREMENTAL, onDone)` for `importUsageNow`).
   - Preserve zero background polling, zero services, zero network, zero Logcat inventory/package/serial dumps, and no permanent `Activity` retention.
4. **`HomeActivity.kt` & `LauncherScreen.kt`:**
   - `HomeActivity.kt`: pass `bootCountProvider = { coordinator.cachedBootCount() }` to `ProbeLog` and `AppLaunch`, `userSerialProvider = { user -> coordinator.cachedUserSerial(user) }` to `AppLaunch`, and wire `onImportUsageOverlap1h = { importUsageOverlap1h() }`. Keep `probe.unregister()` before `probe.onBoundaryEvent = null`, `EXTRA_LOCAL_ONLY`, Back consumption, recovery, and all 9 callbacks intact.
   - `LauncherScreen.kt`: add minimal `"Re-import last 1h"` button right after `"Import usage events"` (keep alphabetical list 100% pure).
5. **Production-path regression checks:**
   - **`CollectorCoordinatorChecks.kt` (new, pure Kotlin `main()`):**
     - `V01`: reproduce and verify `Import A → open B → return Home (stale 'resolved' A!) → Import B → reconciled to B`, plus `pendingImport → resolved` and `missingUsageAccess → resolved`!
     - `V04`: `partial` batch end `200` after `success` end `100` → next `INCREMENTAL` starts at `100` (not `200`!); `failed`/`permissionDenied` never advance watermark.
     - `V05`: unfiltered `[300, 150]` around `homeEntry = 200` via `resolveSessionContextAndCatalogue` returns `clockJump` + `prevAppAgeMs == null`.
     - `V07` + `V02`: entry at `wallMs = 200` with catalogue `(1, 100, A), (2, 300, B), (3, 150, C)` gets `targetSeq = 3` (not latest async seq `4` at `500`), zero leakage of `B`.
     - `V10`: `OVERLAP_1H` starts at `now - 1h` with `previousQueryEndWallMs = lastSuccessEnd`; >24h elapsed `INCREMENTAL` caps window at `24h` (`start > lastSuccessEnd`, producing honest `unqueriedGap`).
     - `hasUnverifiedExclusions == true` produces `gapFlagToMerge = "unverifiedExclusions"`.
   - **`CollectorIntegrationChecks.kt`:** update `checkFullFiveFileCsvExportParityAndTamperDetection` to verify **all 5** exported buffers through `CsvExporter.verifyWrittenStream` (real `ByteArrayInputStream(body.toByteArray(Charsets.UTF_8))` read-back!) before calling `CsvExporter.verifyExportParity`, AND add full-pipeline regression checks for **`V02`** (out-of-order batch excluded at `atWallMs`), **`V03`** (`skippedEntryCount > 0` emits `GAP`, zero false `REMOVED`), and **`V08`** (discarded read-back stream rejected with `ExportParityException`)!

### Checks, APK inspection & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
CPBASE="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB"
for entry in HomeSessionChecksKt LauncherScreenChecksKt SelectionChecksKt CollectorStorageChecksKt UsageImportChecksKt CatalogueChecksKt CollectorCoordinatorChecksKt CollectorIntegrationChecksKt; do
  "$JAVA_HOME/bin/java" -cp "$CPBASE" "com.reflect.launcher.$entry"
done
APK="app/build/outputs/apk/debug/app-debug.apk"
sha256sum "$APK"
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --verbose "$APK"
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump permissions "$APK"
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump badging "$APK" | grep -E '^(package:|application:|application-label:)'
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump xmltree "$APK" --file AndroidManifest.xml
```

Verify **all 8** standalone JVM suites PASS, `0` lint errors, zero unapproved permissions/services/static receivers/network/polling, zero `component=`/`userSerial=` in Logcat lines, and note `:app:testDebugUnitTest` executes `0` JUnit tests. Commit implementation + checks first, then Wave 3B Progress separately; mark at most **ready for integration**. No device/ADB access, no merge/push, leave worktree intact.

### Wave 3B Progress

Status: **ready for integration** (Wave 3B).

#### Baseline and implementation commit

- Baseline HEAD verified before editing: `2eede43749b309a7c0b5d04efa795042c0b46099` on branch `reflect/build003/agent1-w3b` (clean status).
- Implementation + checks commit: `4977af00b2c7c936dbf10a0e73c872878a8dea62` (7 files: `CollectorStore.kt`, `CollectorCoordinatorLogic.kt` (new), `CollectorCoordinator.kt`, `HomeActivity.kt`, `LauncherScreen.kt`, `CollectorCoordinatorChecks.kt` (new), `CollectorIntegrationChecks.kt`).

#### Changes

- `CollectorStore.kt`: **V01** — widened `querySessionsForContextReconciliation(fromEntryWallMs: Long? = null)` to include `entry_wall_ms >= ?` when provided so stale `'resolved'` rows covered by a newly imported window are reconciled (e.g. `Import A -> open B -> return Home -> Import B`). Preserved zero-arg compatibility; no other changes in `CollectorStore.kt`.
- `CollectorCoordinatorLogic.kt` (new, pure Kotlin — zero Android imports): added `ImportMode` (`INCREMENTAL` capped at 24h from `lastCompletedEndWallMs`, `OVERLAP_1H` from `now - 1h` retaining `previousQueryEndWallMs`), `computeNextImportWindow`, `shouldReconcileSession`, `resolveSessionContextAndCatalogue` (unfiltered `allEvents` + entry-bounded `CatalogueLogic.reconstructAtWallMsWithStatus.targetSeq` + `gapFlagToMerge = "unverifiedExclusions"` when `hasUnverifiedExclusions == true`), `computeSessionContextUpdate` (including honest `clockJump` updates, gap-only merge, and idempotent `null` return), and shared row-to-record mappers.
- `CollectorCoordinator.kt`:
  - **V01**: runs `reconcileSessionsAfterImport(window.startWallMs)` after every `success` or `partial` import using `store.querySessionsForContextReconciliation(fromEntryWallMs = window.startWallMs)` and `store.updateSessionContext(...)`, merging `"unverifiedExclusions"` into `gap_flag` (and writing it at `persistEntry` too). Aborts reconciliation on DB read exceptions rather than overwriting valid rows.
  - **V04**: switched watermark query to `store.queryLastCompletedImportEnd()` (`status = 'success'` only); switched `importAvailable` to `store.hasSuccessfulOrPartialImport()`.
  - **V05**: switched context queries to `store.queryAllUsageEventsForContext()` (no `WHERE event_wall_ms <= ?` strip).
  - **V07**: resolved `catalogue_seq` via entry-bounded `CatalogueLogic.reconstructAtWallMsWithStatus` on both `persistEntry` and reconciliation (never `summary.lastCatalogueSeq`).
  - **V08**: switched `performTreeExport` to `store.exportAllCsvVerified(writerProvider, readBackProvider)` using a `createdUris` map and `resolver.openInputStream(documentUri)` after the `Writer` closes; reports `"ok files=... rows=... verified=true"` only when `summary.parityVerified == true` (fails loudly as `"failed"` on `ExportParityException` or any other exception).
  - **V09**: added background-populated `@Volatile cachedBootCountValue` and `ConcurrentHashMap<UserHandle, Long> userSerialCache` warmed on `reflect-collector` executor (init, `startCatalogue`, `buildSnapshot`, and import), exposed `cachedBootCount()` and `cachedUserSerial(user)`, and passed `bootCountProvider = { cachedBootCount() }` to `CatalogueTracker`.
  - **V10**: added `importUsageOverlap1h(onDone)` sharing `performImport(mode, onDone)` with `importUsageNow(onDone)`.
- `HomeActivity.kt`: passed cached `bootCountProvider` to `ProbeLog` and `AppLaunch`, passed cached `userSerialProvider` to `AppLaunch`, and wired `onImportUsageOverlap1h = { importUsageOverlap1h() }`. Preserved `probe.unregister()` before `probe.onBoundaryEvent = null`, `EXTRA_LOCAL_ONLY`, Back consumption, recovery controls, and all 9 callbacks.
- `LauncherScreen.kt`: added `"Re-import last 1h"` button immediately after `"Import usage events"` (with defaulted `onImportUsageOverlap1h = {}`). Alphabetical app list remains untouched and pure.
- `CollectorCoordinatorChecks.kt` (new, pure Kotlin `main()`): 6 checks covering **V01** (stale `'resolved'` A -> B, `pendingImport`/`missingUsageAccess`/`noPriorRealApp`/`null`, idempotency, gap-only merge), **V04** (`partial`/`failed`/`permissionDenied` do not advance watermark, first-import 24h window, backward clock jump), **V05** (unfiltered `[300, 150]` around `homeEntry = 200` -> `clockJump` + `prevAppAgeMs == null`), **V07+V02** (entry at `200` gets `targetSeq = 3`, no leakage of `B`/`D`, stale `4 -> 3` update), **V10** (`OVERLAP_1H` window and >24h `INCREMENTAL` cap producing honest `unqueriedGap`), and `hasUnverifiedExclusions -> gapFlagToMerge`.
- `CollectorIntegrationChecks.kt`: verified all 5 exported CSV buffers via `CsvExporter.verifyWrittenStream` with real UTF-8 `ByteArrayInputStream` read-back before `CsvExporter.verifyExportParity`; added full-pipeline **V02** (`outOfOrderFutureBatchExcluded`), **V03** (`skippedEntryCount > 0` emits `GAP`, zero false `REMOVED` even with `forceSnapshot = true`), and **V08** (unverified results, discarded empty read-back stream, and fabricated all-zero SHA-256 digest all throw `ExportParityException`) checks (9 checks total).

#### Commands and actual results

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
# BUILD SUCCESSFUL in 2m 14s (45 actionable tasks: 45 executed; pre-existing platform-tools cache warning)

STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
CPBASE="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB"
for entry in HomeSessionChecksKt LauncherScreenChecksKt SelectionChecksKt CollectorStorageChecksKt UsageImportChecksKt CatalogueChecksKt CollectorCoordinatorChecksKt CollectorIntegrationChecksKt; do
  "$JAVA_HOME/bin/java" -cp "$CPBASE" "com.reflect.launcher.$entry"
done
# HomeSessionChecks: PASS
# LauncherScreenChecks: PASS
# SelectionChecks: PASS (11 checks)
# CollectorStorageChecks: PASS (8 checks)
# UsageImportChecks: PASS
# CatalogueChecks: PASS (9 checks)
# CollectorCoordinatorChecks: PASS (6 checks)
# CollectorIntegrationChecks: PASS (9 checks)

APK="app/build/outputs/apk/debug/app-debug.apk"
sha256sum "$APK"
# e0e170ba4da087d8cc7d2e0f4df6e5fa670e0091ed750174e2e347ca43432244  app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --verbose "$APK"
# Verifies; v2 true; v1/v3/v3.1/v4 false; Number of signers: 1
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump permissions "$APK"
# package: com.reflect.launcher
# uses-permission: name='android.permission.PACKAGE_USAGE_STATS' (only)
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump badging "$APK" | grep -E '^(package:|application:|application-label:)'
# package: name='com.reflect.launcher' versionCode='3' versionName='003' platformBuildVersionName='15' platformBuildVersionCode='35' compileSdkVersion='35' compileSdkVersionCodename='15'
# application: label='REFLECT Data Collector' icon=''
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump xmltree "$APK" --file AndroidManifest.xml
# minSdkVersion=30, targetSdkVersion=35, PACKAGE_USAGE_STATS only, <queries> MAIN+LAUNCHER outside <application>,
# allowBackup=false, single exported singleTask HomeActivity with enableOnBackInvokedCallback=false,
# zero services, static receivers, or providers.
```

- Lint (`app/build/reports/lint-results-debug.txt`): `0 errors, 12 warnings` (3 pre-existing manifest warnings + 9 pre-existing `SetTextI18n` warnings in `LauncherScreen.kt`; 0 new warnings in touched files).
- `:app:testDebugUnitTest` executes `0` JUnit tests (no JUnit dependency in the offline cache); the 8 standalone JVM suites above are the executed test evidence.
- Static checks: zero `import android` in `CollectorCoordinatorLogic.kt`, `CollectorCoordinatorChecks.kt`, and `CollectorIntegrationChecks.kt`; zero `Settings.Global`/`UserManager`/`getSerialNumberForUser` in `ProbeLog.kt` and `AppLaunch.kt`; zero `component=`/`userSerial=` in `Selection.kt`; zero `WorkManager`/`JobScheduler`/`AlarmManager`/network/Logcat dumps in `CollectorCoordinatorLogic.kt`, `CollectorCoordinator.kt`, `HomeActivity.kt`, and `LauncherScreen.kt`.
- Stage/commit checks on `4977af00b2c7c936dbf10a0e73c872878a8dea62`: `git diff --cached --name-only` showed only the 7 assigned code/test files; `git diff --cached --check` clean; privacy scan clean.

#### Unrun checks

- No physical C12 / ADB / Logcat verification; `UsageStatsManager` import/re-import, SAF read-back verification (`openInputStream` after `Writer.close()`), background cache timing, and `CollectorStore` SQLite execution remain unverified on device/emulator.
- No Android runtime/Robolectric tests exist for `CollectorCoordinator`, `CollectorStore`, `HomeActivity`, `LauncherScreen`, `ProbeLog`, `AppLaunch`, or `CatalogueTracker`.
- `:app:testDebugUnitTest` executes `0` JUnit tests.

#### Blockers and handoff notes

- No blockers. Waves 1, 2, and 3A sections above preserved verbatim. Zero manifest/Gradle/dependency edits, zero device/ADB access, zero merge/push, zero collection.
- Note: `cachedBootCount()` and `cachedUserSerial()` warm asynchronously on `reflect-collector`; an event firing immediately on cold start before the first cache refresh records `null` rather than blocking the UI thread or guessing `0`.
- Handoff: worktree left intact; final `git status --short --branch` after this progress commit reported in the handoff response.
