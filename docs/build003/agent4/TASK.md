# Build 003 · Agent 4 · Historical catalogue tracker, candidate reconstruction and validation checklist

## Assignment

- Status at dispatch: **assigned (Wave 1)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-agent4` on branch `reflect/build003/agent4`.
- Prerequisite: closed Build 002 commit `649d5791b622df12c2b24921abf6d02799beceaa`. Base commit is the direct child of `649d579` adding all four Build 003 Wave 1 contracts on `main` (exact SHA given in the dispatch prompt and `docs/STATE.md`). Match initial `HEAD` to that SHA, verify branch and clean status, and record it below before editing.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` (§§3, 4, 5, 7, 8), `docs/context.md`, and this contract. Build 002 task records are reference history only.
- **Exact writable paths** (all other paths read-only):
  - `app/src/main/java/com/reflect/launcher/CatalogueLogic.kt` (new)
  - `app/src/main/java/com/reflect/launcher/CatalogueTracker.kt` (new)
  - `app/src/test/java/com/reflect/launcher/CatalogueChecks.kt` (new)
  - `docs/build003/agent4/TASK.md` (Build 003 test checklist + progress section)

## Objective and required behavior

Implement the historical launchable-app catalogue tracker (delta/snapshot logic + `LauncherApps.Callback` Android adapter) and deterministic point-in-time historical candidate-set reconstructor (`spec.md` §§3, 4, 5, 7), plus a concise Build 003 owner validation checklist inside this `TASK.md`. Keep `CatalogueLogic.kt` 100% pure Kotlin (zero Android imports, JVM-testable). Leave `LauncherScreen.kt`, `HomeActivity.kt`, `AndroidManifest.xml`, and all existing Build 002 files untouched and compiling cleanly in Wave 1.

## Shared Build 003 Schema v1 contract (catalogue slice)

1. **App identity (`CatalogueLogic.kt` — display & durable local identity):**
   - `user_serial`: non-negative `Long` from `UserManager.getSerialNumberForUser(user)`, or `null` if unavailable/negative (**never** store `UserHandle.toString()` or `hashCode()` as durable identity!).
   - `app_id`: `"$packageName/$className@u$userSerial"` when `userSerial != null && userSerial >= 0L`, else `"$packageName/$className@u_unknown"`.
   - When `userSerial == null`, emit `gap_note = "profileSerialUnknown"` (do not invent serial `0`).
   - When `label` is null/blank, use `packageName` as `historical_label` and emit `gap_note = "missingLabel"`.
2. **`catalogue_history` row shape** (matches Agent 2 `CollectorSchema.kt` verbatim):
   `catalogue_seq` (`INTEGER`), `effective_wall_ms` (`INTEGER`), `effective_elapsed_realtime_ms` (`INTEGER`), `change_type` (`INITIAL` | `SNAPSHOT` | `ADDED` | `UPDATED` | `REMOVED` | `GAP`), `app_id` (`TEXT`), `package_name` (`TEXT`), `class_name` (`TEXT`), `user_serial` (`INTEGER?`), `historical_label` (`TEXT`), `is_launchable` (`INTEGER?`: `1` for `INITIAL`/`SNAPSHOT`/`ADDED`/`UPDATED`, `0` for `REMOVED`, `null` for `GAP`), `timezone_id` (`TEXT`), `utc_offset_ms` (`INTEGER`), `boot_count` (`INTEGER?`), `gap_note` (`TEXT?`).
3. **Diffing & partial-failure safety (`CatalogueLogic.kt`):**
   - First committed scan produces `INITIAL` rows (all under one `catalogue_seq`, e.g. `1`).
   - Subsequent scans compare current launchable entries against previous known state **only for profiles successfully enumerated in the current scan**:
     - New entry → `ADDED` (`is_launchable = 1`).
     - Existing entry with changed `historical_label` → `UPDATED` (`is_launchable = 1`).
     - Previously launchable entry missing from a **successfully enumerated** profile → `REMOVED` (`is_launchable = 0`).
     - Unchanged entry → no redundant row emitted (or optional explicit `SNAPSHOT` mode when requested after gap/recovery!).
   - **CRITICAL safety invariant:** If `getProfiles()` fails or returns empty, or `getActivityList(null, profile)` fails for profile `P`, emit a `GAP` row (`is_launchable = null`, `gap_note = "profileReadFailed:<serialOrUnknown>"` or `"profilesUnavailable"`, `app_id = "__gap__"`, `package_name = ""`, `class_name = ""`, `historical_label = ""`) and **NEVER mark previously known entries from unreadable profile `P` as `REMOVED`!**
   - Empty diffs produce zero new history rows (do not bump `catalogue_seq` unnecessarily when nothing changed and no gap occurred).
   - Output deterministic ordering (`case-insensitive historical_label`, then `package_name`, `class_name`, `user_serial` ascending with nulls last) consistent with `spec.md` §5 and Build 002 `LauncherScreen.kt`.
4. **Point-in-time historical candidate-set reconstructor (`CatalogueLogic.kt`):**
   - `reconstructAtSeq(history: List<CatalogueEntryRecord>, targetSeq: Long): List<CandidateApp>`
   - `reconstructAtWallMs(history: List<CatalogueEntryRecord>, atWallMs: Long): List<CandidateApp>` (uses latest committed `catalogue_seq` with `effective_wall_ms <= atWallMs`; returns empty list + explicit status if no catalogue existed at or before `atWallMs` — never leaks a future `INITIAL` snapshot backward in time!).
   - Handles `INITIAL`, `SNAPSHOT` (resets state only for profiles covered cleanly, preserving entries outside unreadable gaps when flagged), `ADDED`, `UPDATED` (restores the exact historical label effective at `targetSeq`), `REMOVED` (removes from candidate set), and `GAP` (records gap flag without erasing entries).
   - Zero future leakage: entries from `catalogue_seq > targetSeq` (or `effective_wall_ms > atWallMs`) must never appear or overwrite historical labels!
5. **`CatalogueTracker.kt` (Android adapter):**
   - Holds `context.applicationContext` only (never retains an `Activity`).
   - Lifecycle-scoped `start()` / `stop()` registering `LauncherApps.Callback` (`onPackageAdded`, `onPackageRemoved`, `onPackageChanged`, `onPackagesAvailable`, `onPackagesUnavailable`) ONLY while the host component is active; zero background service, polling, or `AlarmManager`.
   - Callback invocations coalesce into a single bounded daemon-thread scan (no unbounded queues, no UI-thread enumeration).
   - Emits `CatalogueScanResult` via an optional listener callback (Wave 2 persists via Agent 2's `CollectorStore`). Handles null `LauncherApps`, profile errors, unreadable entries, missing labels, and nullable `bootCount` cleanly.
   - **Privacy rule:** Never log app lists, package names, or labels to Logcat!

## Deliverable 2 · Build 003 owner validation checklist (in this `TASK.md`)

Append a concise Build 003 supervised C12 checklist (`B03-01`–`B03-12`, all marked `PENDING`) covering:
- Usage access grant/deny flow (manual via `ACTION_USAGE_ACCESS_SETTINGS`), on-demand import, overlapping-window deduplication (`raw == inserted + deduplicated`), missing-interval gap visibility.
- Initial catalogue capture, app install/update/remove delta verification (using harmless test action or clearly marked safe alternative — never destructive personal-app edits), duplicate-label/profile identity checks.
- Previous-app context checks (real app → Home, lock/unlock persistence, REFLECT/stock Home excluded, unverified Recents/SystemUI/permission-dialog component capture notes — remind owner to capture actual OEM component IDs from local C12 evidence without guessing!).
- Manual SAF CSV export of all 5 files (`usage_events.csv`, `home_sessions.csv`, `launch_events.csv`, `catalogue_history.csv`, `import_log.csv`), special-character/quoting check, DB-vs-CSV row-count parity, privacy-safe local storage outside Git.
- Process-kill / fresh-PID durable ID uniqueness (`processRunId` changes; no collision across restarts), manifest permission check (`PACKAGE_USAGE_STATS` + targeted `MAIN`+`LAUNCHER` `<queries>` only; zero network/storage/accessibility/notification permissions, zero services), stock Home restoration + Step 8 shutdown.
- Explicit carryover reference noting Build 002's unexecuted `C12-08`–`C12-19` and safety-skipped `C12-20` (broken physical power button — avoid reboot tests!) remain tracked for Build 004.

## Checks and acceptance criteria

- `app/src/test/java/com/reflect/launcher/CatalogueChecks.kt` (dependency-free pure-Kotlin `main()`):
  - `INITIAL`, `ADDED`, `UPDATED` (label rename), `REMOVED`, unchanged no-op scan (no spurious seq bump).
  - Duplicate labels across packages, components, and profiles (`userSerial` distinct); missing/blank label fallback + `missingLabel` gap; unknown `userSerial` + `profileSerialUnknown` gap (never inventing serial `0`).
  - Partial-profile failure emits `GAP` and does **not** emit bogus `REMOVED` rows for that profile's previously known apps, while still diffing readable profiles accurately.
  - Point-in-time reconstruction by `catalogue_seq` and by `atWallMs`: zero future leakage (app added later excluded; removed app still present earlier; renamed app shows earlier historical label; `atWallMs` before `INITIAL` returns empty without peeking forward).
  - Determinism across reversed/permuted input orderings.
- Compile with offline Gradle and execute `CatalogueChecksKt` via cached JDK 17 (remember `:app:testDebugUnitTest` executes `0` JUnit tests without JUnit!):
  ```sh
  export CACHE="$HOME/.cache/reflect-build001"
  export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
  ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
  STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
  "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CatalogueChecksKt
  ```
- Note explicitly that `LauncherApps.Callback` runtime behavior on Realme UI and secondary-profile visibility remain pending Wave 2 / C12 checks.

## Limits and handoff

Build 003 Wave 1 only. Zero new dependencies. No device/ADB access, raw data, personal logs, network, permissions, background services/polling, SQLite code (Agent 2), usage-import code (Agent 3), session/probe edits (Agent 1), UI/Activity/manifest/Gradle edits, or experiment collection. Never log app inventory to Logcat. No production code in docs.

Before committing, stage only assigned paths; inspect `git diff --cached --name-only`, `git diff --cached`, and `git diff --cached --check` (including privacy). Commit implementation + checks first; then separately commit checklist + progress below with baseline SHA, implementation commit ID (never self-referential), exact commands and actual outcomes, unrun checks, assumptions, blockers, and final `git status --short --branch`. Mark at most **ready for integration**. Leave worktree intact; no merging, pushing, or stage changes.

## Build 003 supervised C12 validation checklist (`B03-01`–`B03-12`)

Run only after Wave 2 wiring, independent verification, and owner authorization. Keep all raw logs and exported CSVs local outside Git (`chmod 700` dir, `600` files). Avoid the non-functional physical power button; use the Realme software screen-lock shortcut and double-tap wake. Do **not** start Experiment 001 collection.

| ID | Status | Check and expected evidence |
|---|---|---|
| B03-01 | PENDING | **Usage access denied flow:** Leave Usage access OFF in `ACTION_USAGE_ACCESS_SETTINGS`; run on-demand import. Expect `import_log` row with `status = permissionDenied`, `raw_count = 0`, explicit `gap_notes`; context resolves `missingUsageAccess`; no crash or fabricated previous app. |
| B03-02 | PENDING | **Usage access grant & on-demand import:** Manually grant Usage access via `ACTION_USAGE_ACCESS_SETTINGS` and trigger import. Expect `status = success` (or `partial` with note), `raw_count == inserted_count + deduplicated_count`, and `event_elapsed_realtime_ms` strictly `NULL` (empty CSV field) for every historical event. |
| B03-03 | PENDING | **Overlapping deduplication & missing-interval gaps:** Re-import an overlapping window and confirm `deduplicated_count > 0`, no duplicate `dedup_key`s, and `raw == inserted + deduplicated`. After an unqueried interval, import again and confirm explicit gap note (no false completeness claim). |
| B03-04 | PENDING | **Initial catalogue capture (`INITIAL`):** Run the first catalogue scan on C12. Confirm `catalogue_history` records `INITIAL` rows (`is_launchable = 1`, `catalogue_seq = 1`) in deterministic order and Logcat contains zero app lists, package names, or labels. |
| B03-05 | PENDING | **Catalogue install/update/remove deltas & no-op:** Using a harmless test app (or clearly marked safe alternative — never edit/remove personal daily apps), verify `ADDED`, `UPDATED` (label rename), `REMOVED` (`is_launchable = 0`), and unchanged no-op scan (no spurious `catalogue_seq` bump). If a profile read fails, verify `GAP` is recorded and zero apps are falsely marked `REMOVED`. |
| B03-06 | PENDING | **Duplicate-label & profile identity check:** Note whether secondary/cloned profiles or duplicate labels exist on this C12. Confirm distinct `app_id` (`package/class@u<serial>` or `@u_unknown`, never `UserHandle.toString()`/`hashCode()`), `profileSerialUnknown` when serial unavailable, and `missingLabel` fallback when label is blank. |
| B03-07 | PENDING | **Previous-app context & verified exclusions:** Open a benign app, return Home, and import. Confirm `prev_app_id`, `prev_app_package`, `prev_app_class`, and `prev_app_age_ms` resolve that app (note `user_serial` is absent in `UsageEvents`). Confirm `com.reflect.launcher` and stock Home `com.oppo.launcher/.Launcher` are excluded and never substituted. |
| B03-08 | PENDING | **Lock/unlock persistence & OEM component capture:** Lock with Realme software shortcut and wake with double-tap into Home; confirm prior real app persists with updated `prev_app_age_ms` (or `NULL` with `clockJump` if negative). Capture **actual** Recents, SystemUI, and permission-dialog component IDs from local C12 evidence without guessing; note `unverifiedExclusions` / `EXCLUSION_POLICY_VERSION = "1"`. |
| B03-09 | PENDING | **Manual SAF CSV export (all 5 files) & privacy:** Manually export `usage_events.csv`, `home_sessions.csv`, `launch_events.csv`, `catalogue_history.csv`, and `import_log.csv` via SAF into a private local directory outside Git. Confirm no network/upload activity and no raw files staged or committed. |
| B03-10 | PENDING | **CSV quoting, null discipline & DB-vs-CSV parity:** Verify exact §7 headers, schema version `"1"` / export format version `"1"`, RFC-4180 quoting for commas/quotes/newlines/Unicode labels (preserved verbatim), empty unquoted fields for all `NULL`s (`event_elapsed_realtime_ms`, unknown `user_serial`, `GAP.is_launchable`, nullable `exit_*` and `session_id`), and exact DB-vs-CSV row-count parity across all 5 files. |
| B03-11 | PENDING | **Process-kill / fresh-PID durable ID uniqueness:** Record PID `P1` and `processRunId` `R1`; while Settings is foreground, run safe `am kill com.reflect.launcher`, return Home, and confirm `P2 != P1` and `R2 != R1`. Verify no ID collision across `session_id`/`selection_id`/`import_batch_id` and no fabricated `Exit` for `P1`. |
| B03-12 | PENDING | **Manifest audit & Step 8 shutdown:** Inspect the built APK (`aapt2 dump permissions`, `xmltree`, `badging`) confirming only `PACKAGE_USAGE_STATS` and targeted `MAIN`+`LAUNCHER` `<queries>` (zero network, storage, accessibility, or notification permissions; zero services/static receivers). Restore `com.oppo.launcher/.Launcher` via `HOME_SETTINGS`, confirm visually + repeated resolver checks, verify remote `pidof` exit `1` / empty output with completion marker, and stop any local capture. |

- **Carryover from Build 002 (tracked for Build 004):** Unexecuted Build 002 checks `C12-08`–`C12-19` (rapid double-tap, launch failure, zero-selection visit, repeated Home/focus flicker, software lock/unlock, rotation `instanceId`/`isChangingConfigurations`, Recents from Home/other app, notification shade/launch, direct switch, `am kill`, 3-button nav mode) and **safety-skipped `C12-20`** (reboot test skipped due to broken physical power button — avoid reboot tests!) remain open for Build 004 and are not marked passed here.

## Progress

- **Status:** ready for integration (Wave 1 complete; awaiting orchestrator integration and Wave 2 wiring).
- **Branch / worktree:** `reflect/build003/agent4` at `/home/muzammilck/Projects/reflect-worktrees/build003-agent4`.
- **Baseline commit:** `547fd68a708bc507f0e15a0419713e1d09c53b51` (verified branch, HEAD, and clean status before editing).
- **Implementation commit:** `4493f0632ff8dd55021d12ce496dcf423979d840` (contains the three Kotlin files below; this `TASK.md` checklist and progress update are committed separately).
- **Files changed:**
  - `app/src/main/java/com/reflect/launcher/CatalogueLogic.kt` (new; 100% pure Kotlin, imports `java.util.Locale` only — zero Android imports). Implements `app_id` normalization (`package/class@u<serial>` or `@u_unknown`, never `UserHandle.toString()`/`hashCode()`), `missingLabel` / `profileSerialUnknown` gap notes, `INITIAL`/`SNAPSHOT`/`ADDED`/`UPDATED`/`REMOVED`/`GAP` diffing, partial-profile & unavailable-profile `GAP` safety (never marks unreadable profiles `REMOVED`), deterministic ordering, and zero-future-leakage `reconstructAtSeq` / `reconstructAtWallMs` (plus `*WithStatus` helpers).
  - `app/src/main/java/com/reflect/launcher/CatalogueTracker.kt` (new). Holds `context.applicationContext` only, lifecycle-scoped `start(scanImmediately)` / `stop()` around `LauncherApps.Callback`, coalesced single daemon-thread scan (`reflect-catalogue`), nullable `bootCount` and `userSerial` handling, optional `historyProvider` / `nextSeqProvider` / `onScanResult` hooks for Wave 2 `CollectorStore`, and zero Logcat output.
  - `app/src/test/java/com/reflect/launcher/CatalogueChecks.kt` (new). Dependency-free pure-Kotlin `main()` check runner covering `app_id`/serial normalization, `INITIAL`/`ADDED`/`UPDATED`/`REMOVED`/re-add/no-op, duplicate labels across packages/components/profiles, missing/blank label & unknown serial gaps, partial/unavailable/empty-profile `GAP` safety, zero-future-leakage `reconstructAtSeq` & `reconstructAtWallMs`, `SNAPSHOT` preserving unreadable profiles, and permutation determinism.
  - `docs/build003/agent4/TASK.md` (this checklist `B03-01`–`B03-12` and Progress section).
- **Commands and actual results:**
  - `git rev-parse --abbrev-ref HEAD && git rev-parse HEAD && git status --short --branch` → `reflect/build003/agent4`, `547fd68a708bc507f0e15a0419713e1d09c53b51`, clean (exit 0).
  - `export CACHE="$HOME/.cache/reflect-build001" && export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home" && ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug` → `BUILD SUCCESSFUL in 2m 9s`, `45 actionable tasks: 45 executed` (exit 0). Gradle emitted `WARNING: platform-tools package is not installed.` (pre-existing cache note).
  - `app/build/reports/lint-results-debug.txt` → `0 errors, 12 warnings` (all 12 pre-existing in `AndroidManifest.xml` and `LauncherScreen.kt`; 0 errors and 0 warnings in `CatalogueLogic.kt`, `CatalogueTracker.kt`, and `CatalogueChecks.kt`).
  - `STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1) && "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CatalogueChecksKt` → `CatalogueChecks: PASS (7 checks)` (exit 0).
  - Import/privacy grep on `CatalogueLogic.kt` and `CatalogueTracker.kt` → only `import java.util.Locale` in `CatalogueLogic.kt`; zero `Log.*`, `println`, `Activity`, or `UserHandle.toString()`/`hashCode()` references (exit 0).
  - `git diff --cached --name-only && git diff --cached --check && git commit` for implementation → `4493f0632ff8dd55021d12ce496dcf423979d840` (3 files, 1519 insertions, clean check).
- **Unrun checks / limits:**
  - `:app:testDebugUnitTest` was not run as a test suite because JUnit is absent in the offline cache (would execute 0 JUnit tests).
  - `LauncherApps.Callback` runtime delivery on Realme UI (Android 11 / API 30), secondary/cloned profile visibility on the C12, and Wave 2 persistence integration into `CollectorStore` remain pending Wave 2 / C12 testing.
  - All `B03-01`–`B03-12` owner checks are `PENDING`; Build 002 `C12-08`–`C12-19` and safety-skipped `C12-20` remain carryover items for Build 004.
  - No device/ADB commands, network access, manifest/Gradle/UI/SQLite/usage/session edits, or experiment collection occurred.
- **Assumptions and handoff notes:**
  - `CatalogueEntryRecord` matches Agent 2 `CollectorSchema.kt` `catalogue_history` columns (excluding SQLite autoincrement `history_id`).
  - `CatalogueTracker.start(scanImmediately = false)` defaults to registering without forcing an unsolicited scan so Wave 2 controls exact initial-scan timing against `CollectorStore`.
  - When `diffCatalogue` encounters a profile absent from a later scan (neither succeeded nor reported failed), it conservatively preserves that profile's prior entries rather than emitting false `REMOVED` rows; only a cleanly enumerated profile (`readSucceeded == true`) may emit `REMOVED`.
  - `reconstructAtWallMs` chooses the latest `catalogue_seq` whose batch `maxOf { effectiveWallMs } <= atWallMs` so no future batch row ever leaks backward.
- **Blockers:** none for Wave 1 integration.

---

## Wave 2 Assignment · Cross-module integration checks & Build 003 owner procedure

- Status at dispatch: **assigned (Wave 2)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave2-agent4` on branch `reflect/build003/agent4-w2`.
- Prerequisite: integrated Wave 1 commit on `main` (`7f2f29c` — all 4 Wave 1 branches merged, 6/6 JVM suites passed). Exact Wave 2 base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` (new)
  - `docs/build003/agent4/TASK.md` (append Wave 2 owner supervised procedure + Wave 2 Progress section; preserve Wave 1 content verbatim)

### Required deliverables

1. **`app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` (pure Kotlin, zero Android imports, dependency-free `main()`):**
   Exercise the real integrated Wave 1 pure-Kotlin pipeline end-to-end across `HomeSession` + `SessionEvents` + `SelectionDispatcher` + `CatalogueLogic` + `UsageImportLogic` + `CollectorSchema` + `CsvExporter`:
   - Multi-session visit lifecycle: explicit tap visit, zero-selection visit, lock exit, `destroyedWithoutStop` exit (`F2`), `staleInstance` gap with null `sessionKey` (`F1`), `USER_PRESENT` after missed `SCREEN_ON` (`F4`), and simulated process restart producing distinct `processRunId` / `session_id` / `selection_id` with zero collisions.
   - Failed launch (`targetNotFound`) + orphan tap (`session_id = null`) preserved in `LaunchEventRow` and exported cleanly.
   - Catalogue `INITIAL` → `ADDED` → `UPDATED` (label rename) → `REMOVED` → partial-profile `GAP` (verifying no false `REMOVED`) → `reconstructAtSeq` & `reconstructAtWallMs` at earlier session `catalogue_seq` / `entry_wall_ms` with zero future leakage.
   - `UsageImportLogic` single-batch import + overlapping re-import `dedupKey` equality + `eventElapsedRealtimeMs == null` + previous-app context excluding `com.reflect.launcher` & `com.oppo.launcher/.Launcher`, preserving last real app across lock/unlock, and single-batch clock-jump returning `prevAppAgeMs == null`. (Do **not** test cross-batch `inStreamClockJump` here — Wave 2 Agent 1 fixes that bug on a parallel branch and tests it in `UsageImportChecks.kt`.)
   - Full 5-file RFC-4180 CSV export via `CsvExporter` (`usage_events.csv`, `home_sessions.csv`, `launch_events.csv`, `catalogue_history.csv`, `import_log.csv`) covering commas, double quotes, embedded newlines, Unicode labels (verbatim), `NULL` → empty unquoted fields, exact §7 header order, schema version `1` / export format version `"1"`, SHA-256 hex, and `verifyExportParity` row-count verification (plus failing check on tampered count).
2. **Build 003 supervised C12 owner procedure (append in this `TASK.md`):**
   - Exact owner-only commands (Steps 1–8 mirroring Build 002's safety discipline, syntax-checked with `bash -n` without running ADB!):
     - Step 1: verify single authorized RMX2189, Android/API, RAM, nav mode, and current stock Home (`com.oppo.launcher/.Launcher`).
     - Step 2: verify reviewed Build 003 APK SHA-256, `apksigner` v2, `aapt2 dump permissions` (**only** `PACKAGE_USAGE_STATS` — zero network/storage/accessibility/notification/broad visibility permissions), `xmltree` (`MAIN`+`LAUNCHER` `<queries>` only outside `<application>`, single exported `singleTask` `HomeActivity`, zero services/static receivers), `badging` (`com.reflect.launcher`, `versionCode=3`, `versionName=003`, label `"REFLECT Data Collector"`), then `adb install -r` while stock Home is active.
     - Step 3: prove external ADB recovery (`HOME_SETTINGS` + `SETTINGS` fallback) BEFORE switching Home. Note Realme UI resolver lag seen in Build 002!
     - Step 4: privacy-safe local capture dir (`umask 077`, `mktemp -d "$HOME/reflect-build003.XXXXXXXX"`) outside Git for Logcat + SAF CSV export inspection.
     - Step 5: switch Home, smoke-check alphabetical list + collector controls + zero app inventory in Logcat.
     - Step 6: link `B03-01`–`B03-12` (using Realme software screen-lock shortcut + double-tap wake; **NO reboot tests** because physical power button is broken; capture actual OEM Recents/SystemUI/permission-dialog component IDs locally without guessing; keep Build 002 `C12-08`–`C12-19` & safety-skipped `C12-20` explicitly tracked for Build 004).
     - Step 7–8: stop conditions, restore stock Home visually + repeated resolver checks, check `REMOTE_PIDOF_STATUS=1` + `ADB completed remote check` (Settings Force stop only if PID still live after stock Home confirmed), stop Logcat capture, revoke Usage access if desired after testing, and keep CSVs/logs strictly local outside Git!
   - Non-sensitive reporting template (counts, parity booleans, schema version, hashes, generic `<target-A/B>` labels only — zero raw CSVs/logs/app names/serials!).

### Checks, privacy & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
"$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorIntegrationChecksKt
```

Syntax-check every fenced shell block in the new procedure with `bash -n` (do not execute ADB!). Note `:app:testDebugUnitTest` executes `0` JUnit tests. Commit `CollectorIntegrationChecks.kt` first; separately commit the procedure + Wave 2 Progress below. Mark at most **ready for integration**. No device/ADB access, no APK overwrite (`compileDebugKotlin`, not `assembleDebug`), no merge/push, leave worktree intact.

### Wave 2 Progress

Status: assigned (Wave 2 — awaiting owner dispatch).
