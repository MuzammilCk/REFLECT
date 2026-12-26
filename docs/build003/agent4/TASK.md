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

Run only after fresh independent review of the final corrected Build 003 candidate and explicit owner authorization. Keep all raw logs and exported CSVs local outside Git (`chmod 700` dir, `600` files). Avoid the non-functional physical power button; use the Realme software screen-lock shortcut and double-tap wake. Do **not** start Experiment 001 collection.

| ID | Status | Check and expected evidence |
|---|---|---|
| B03-01 | PENDING | **Usage access denied flow:** Leave Usage access OFF in `ACTION_USAGE_ACCESS_SETTINGS`; run on-demand import. Expect `import_log` row with `status = permissionDenied`, `raw_count = 0`, explicit `gap_notes`; a new Home entry while access is denied records `missingUsageAccess` even before any usable import. Use the local-only destination and read-back checks in B03-09 before granting access to check that row, since a later successful or partial import can reconcile it. With access granted and no usable import yet, expect `pendingImport`. No crash or fabricated previous app. |
| B03-02 | PENDING | **Usage access grant & on-demand import:** Manually grant Usage access via `ACTION_USAGE_ACCESS_SETTINGS` and trigger `"Import usage events"`. Expect `status = success` (or `partial` with note), `raw_count == inserted_count + deduplicated_count`, and `event_elapsed_realtime_ms` strictly `NULL` (empty CSV field) for every historical event. Confirm `partial`, `failed`, and `permissionDenied` batches do **not** advance the retry cursor (only `status = 'success'` advances it). |
| B03-03 | PENDING | **Overlapping deduplication & missing-interval gaps:** After B03-02 has actually inserted events from within the last hour, tap the explicit `"Re-import last 1h"` button for controlled overlapping deduplication verification and confirm `deduplicated_count > 0`, no duplicate `dedup_key`s, and `raw == inserted + deduplicated`. Confirm `partial`, `failed`, and `permissionDenied` batches do **not** advance the retry cursor (only `status = 'success'` advances it). A successful one-hour import also advances the cursor. An incremental import more than 24h after the last success caps the queried interval at 24h and records `unqueriedGap` (no false completeness claim), supplemented by JVM gap checks (there is no separate manual gap-injection trigger). |
| B03-04 | PENDING | **Initial catalogue capture (`INITIAL`):** Check the automatic scan from the first Home start on a clean installation. If an earlier GAP exists, report it and the actual first successful sequence. Confirm `catalogue_history` records `INITIAL` rows (`is_launchable = 1`, `catalogue_seq = 1` if no earlier GAP) in deterministic order and fresh ReflectHome diagnostics contain zero app lists, package names, class names, app labels, profile serials, or `component=`/`userSerial=` fields. |
| B03-05 | PENDING | **Catalogue install/update/remove deltas & no-op:** Using a harmless test app (or clearly marked safe alternative — never edit/remove personal daily apps), verify `ADDED`, `UPDATED` (label rename), `REMOVED` (`is_launchable = 0`), and unchanged no-op scan (no spurious `catalogue_seq` bump). If a profile read fails, verify `GAP` is recorded and zero apps are falsely marked `REMOVED`. |
| B03-06 | PENDING | **Duplicate-label & profile identity check:** Note whether secondary/cloned profiles or duplicate labels exist on this C12. Confirm distinct `app_id` (`package/class@u<serial>` or `@u_unknown`, never `UserHandle.toString()`/`hashCode()`), `profileSerialUnknown` when serial unavailable, and `missingLabel` fallback when label is blank. |
| B03-07 | PENDING | **Previous-app context, post-import reconciliation & verified exclusions:** Open `<target-A>`, return Home, and tap `"Import usage events"`. Confirm **post-import context reconciliation**: the earlier Home session row is updated with `<target-A>` (`prev_app_id`, `prev_app_package`, `prev_app_class`, and `prev_app_age_ms` — not left stuck at stale context or `pendingImport`; note `user_serial` is absent in `UsageEvents`). For a recorded backward step `clockJump:backwardMs=H>L` in a successful or partial import, entries with `L <= entry_wall_ms < H` must have `clockJump` and empty age after reconciliation, even on a deduplicating retry. Do not change device clocks to induce a jump. Confirm `com.reflect.launcher` and stock Home `com.oppo.launcher/.Launcher` are excluded and never substituted. |
| B03-08 | PENDING | **Lock/unlock persistence & OEM component capture:** Lock with Realme software shortcut and wake with double-tap into Home; confirm prior real app persists with updated `prev_app_age_ms` (or `NULL` with `clockJump` if negative). If exposed in local usage exports, identify actual Recents, SystemUI, and permission-dialog component IDs. Mark others unverified without guessing and note `unverifiedExclusions` / `EXCLUSION_POLICY_VERSION = "1"`. |
| B03-09 | PENDING | **Manual SAF CSV export (all 5 files), local-storage-only destination & read-back parity:** Manually export `usage_events.csv`, `home_sessions.csv`, `launch_events.csv`, `catalogue_history.csv`, and `import_log.csv` via SAF into a **local-storage-only** private directory outside Git (note: `EXTRA_LOCAL_ONLY` is only a picker hint to providers, **not** an enforcement guarantee — verify the chosen destination is local on-device storage, never cloud/sync). Confirm the exporter re-reads the actual written SAF bytes for RFC-4180 record-count and SHA-256 verification (the status ends in `verified=true` only after successful read-back). Confirm no network/upload activity and no raw files staged or committed. |
| B03-10 | PENDING | **CSV quoting, null discipline & read-back DB-vs-CSV parity:** Verify the five Schema v1 headers for §7, schema version `"1"` / export format version `"1"`, RFC-4180 quoting for commas/quotes/newlines/Unicode labels (preserved verbatim), empty unquoted fields for all `NULL`s (`event_elapsed_realtime_ms`, unknown `user_serial`, `GAP.is_launchable`, nullable `exit_*` and `session_id`), and exact DB-vs-CSV parity across all 5 files via actual written SAF file read-back (RFC-4180 record count + SHA-256 match, not intended buffer text or `wc -l`). Validate catalogue links using whole batches bounded by both entry clocks on the same known boot. Missing or incomparable evidence requires empty `catalogue_seq` and `catalogueTimeUncertain` in `gap_flag`. A later scan cannot backfill a session after wall-clock rollback. |
| B03-11 | PENDING | **Process-kill / fresh-PID durable ID uniqueness:** Record PID `P1` and `processRunId` `R1`; while Settings is foreground, run safe `am kill com.reflect.launcher`, return Home, and confirm `P2 != P1` and `R2 != R1`. Verify uniqueness across restarts within each of `session_id`, `selection_id` and `import_batch_id` (session and selection sequences use separate namespaces) and no fabricated `Exit` for `P1`. |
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

### Build 003 supervised C12 owner procedure (PENDING)

> **STOP — PREREQUISITES:** Run only **after** final Build 003 integration, all 8 standalone JVM suites and the host SQLite regression passing, fresh independent non-Codex review of the exact candidate commit and APK, and explicit owner authorization. Keep USB connected throughout. Never leave REFLECT as the everyday launcher. **Physical power button is broken:** use Realme's software screen-lock shortcut and double-tap wake; do **NOT** run reboot tests (`C12-20` stays skipped for safety). Collection clock remains **NOT STARTED**.

#### Step 1 · Verify authorized device and stock Home

Confirm USB debugging is enabled, the laptop is authorized, and `adb devices` lists exactly **one** device marked `device`.

```sh
adb devices
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Record privately outside Git (once Step 4 creates `$trace_dir/notes.txt`): model (expected `RMX2189`), Android version / API (`>= 30`), Realme UI version and RAM (Settings → About phone), current navigation mode, auto-rotate state, font/display size, and exact stock Home component (previously `com.oppo.launcher/.Launcher` — re-verify, do not assume). Do **not** record device serial numbers or screenshots. Stop if multiple devices appear, the device is not the authorized C12, or Home resolution is ambiguous.

#### Step 2 · Audit reviewed Build 003 APK and install while stock Home is active

Set `EXPECTED_SHA256` to the exact Build 003 APK hash reported by the fresh independent verifier before running this check (never guess):

```sh
APK="app/build/outputs/apk/debug/app-debug.apk"
BUILD_TOOLS="$HOME/.cache/reflect-build001/sdk/build-tools/34.0.0"

sha256sum "$APK"
"$BUILD_TOOLS/apksigner" verify --verbose "$APK"
"$BUILD_TOOLS/aapt2" dump permissions "$APK"
"$BUILD_TOOLS/aapt2" dump xmltree "$APK" --file AndroidManifest.xml
"$BUILD_TOOLS/aapt2" dump badging "$APK" | grep -E '^(package:|application:|application-label:)'
```

Verify **every** item before installing:
- `sha256sum` matches `EXPECTED_SHA256` verbatim.
- `apksigner verify --verbose` passes v2 signature verification.
- `aapt2 dump permissions` lists **only** `android.permission.PACKAGE_USAGE_STATS` — zero network, storage, accessibility, notification, or broad package-visibility (`QUERY_ALL_PACKAGES`) permissions.
- `aapt2 dump xmltree` shows `<queries>` outside `<application>` containing **only** `MAIN` + `LAUNCHER`, `allowBackup=false`, a single exported `singleTask` `HomeActivity` (`MAIN` + `HOME` + `DEFAULT`), and **zero** services, static broadcast receivers or providers.
- `aapt2 dump badging` confirms `com.reflect.launcher`, `versionCode='3'`, `versionName='003'`, and label `REFLECT Data Collector`.

Install/update only while **stock Home** is active:

```sh
adb install -r "$APK" &&
  adb shell dumpsys package com.reflect.launcher | grep -m2 -E 'versionCode=|versionName='
```

Stop immediately on signature mismatch, downgrade error, unexpected permission/component, or install failure. Never uninstall while REFLECT is default Home. An update can preserve data. If earlier Build 003 rows exist, flag the affected clean-start checks as inconclusive and preserve the existing data.

#### Step 3 · Prove external ADB recovery BEFORE switching Home

```sh
adb shell am start -a android.settings.HOME_SETTINGS
```

Confirm the Home picker opens visually and lists the verified stock Home component. If `HOME_SETTINGS` fails or opens the wrong screen, run the fallback and navigate to Default apps → Home app:

```sh
adb shell am start -a android.settings.SETTINGS
```

Record the working command and tap path in `notes.txt` when created in Step 4. Leave **stock Home** selected, press Home, and confirm stock Home both **visually** and via repeated resolver checks (Build 002 observed temporary Realme UI resolver lag after switching — do not treat a single stale read as ground truth, wait briefly and re-verify). Do **not** switch to REFLECT until external recovery is confirmed.

#### Step 4 · Create privacy-safe local capture directory outside Git

In a **second laptop terminal**, create a private temporary directory outside all Git repositories and cloud-sync folders:

```sh
umask 077
trace_dir=$(mktemp -d "$HOME/reflect-build003.XXXXXXXX") &&
  echo "trace_dir=$trace_dir" &&
  touch "$trace_dir/notes.txt" &&
  adb logcat -v threadtime -s ReflectHome:I > "$trace_dir/reflect-home-build003.log"
```

Keep `$trace_dir` (Logcat capture, `notes.txt`, and any copied SAF CSV exports) strictly local and never commit, force-add, push, upload, or share raw contents. Note the initial line count before switching Home so older buffered lines are never mixed with Build 003 actions.

#### Step 5 · Switch default Home to Build 003 and smoke-check

In terminal 1, run the proven recovery command (`HOME_SETTINGS` or `SETTINGS` fallback), select **REFLECT Data Collector**, press Home, and confirm resolution:

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Smoke-check before running scenarios:
1. Fixed alphabetical app list renders cleanly and scrolls smoothly; recovery controls stay reachable (including while loading).
2. Collector controls appear (Usage access Settings route, manual Import, `Re-import last 1h`, SAF CSV export, non-sensitive summary counts).
3. Back stays on Home with recovery reachable and does not crash or emit `appTap`/`launchResult`.
4. Check fresh Build 003 lines in `$trace_dir/reflect-home-build003.log` locally, repeating after the first explicit app-row tap in B03-07: confirm fresh `ReflectHome` lines appear with expected fields (`changingConfigurations` / `isFinishing` on `onStop`/`onDestroy`) and that **`event=appTap` in Logcat emits NO `component=`, `userSerial=`, package name, class name, app label, or profile serial** (full target identity lives only in local SQLite `launch_events` / SAF `launch_events.csv`). Confirm zero app lists, package names, class names, labels, or profile serials appear in the fresh ReflectHome diagnostics.

Stop immediately and execute Step 8 if Home is blank, frozen, crashing, recovery fails, or Logcat leaks app inventory.

#### Step 6 · Execute `B03-01`–`B03-12` (checklist above)

Use the `B03-01`–`B03-12` checklist earlier in this `TASK.md` (all currently `PENDING`). Record start/end wall time, scenario ID, nav mode, expected vs observed outcome, and any gap/anomaly in `$trace_dir/notes.txt` using generic labels (`<target-A>`, `<target-B>`, `Settings`) — never personal app names, screenshots, or notification text.

Key Build 003 C12 rules:
- **Software lock only (`B03-08`):** Use the Realme software screen-lock shortcut and double-tap wake. Do **not** press the broken physical power button or run reboot tests.
- **Harmless catalogue checks (`B03-05`):** Never edit or uninstall personal daily apps to trigger deltas.
- **OEM component IDs (`B03-08`):** Use only IDs evidenced in the local usage exports. Keep absent components unverified, noting `unverifiedExclusions` / `EXCLUSION_POLICY_VERSION = "1"`.
- **SAF CSV export & local read-back parity check (`B03-09`, `B03-10`):** Choose a **local-storage-only** SAF destination outside Git and cloud-sync folders (`EXTRA_LOCAL_ONLY` is a provider hint only, **not** an enforcement guarantee). Save all 5 CSVs (`usage_events.csv`, `home_sessions.csv`, `launch_events.csv`, `catalogue_history.csv`, `import_log.csv`) (`chmod 700` dir, `600` files). Expect `lastExport=ok files=5 rows=<count> verified=true` only after read-back of actual SAF bytes for RFC-4180 record counts and SHA-256. Compare against the export snapshot, since returning Home can add another session. If subfolder creation failed, file names have the common `reflect-export-<wallMs>-` prefix. For every export, including the early B03-01 check, apply this local-only rule. When double-checking locally, use a proper RFC-4180 parser such as Python's `csv.reader` and SHA-256 — never `wc -l`, because embedded newlines inside quoted fields span multiple lines.
- **Safe process-kill command (`B03-11` — run ONLY while Settings is foreground, NEVER while REFLECT is visible on screen):**

```sh
adb shell pidof com.reflect.launcher &&
  adb shell am kill com.reflect.launcher &&
  adb shell pidof com.reflect.launcher
```

Check the second `pidof` after `am kill` for empty output and exit `1`. Treat transport errors, an unchanged PID or unavailable evidence as inconclusive. Press Home to return to REFLECT, then confirm a new PID (`P2 != P1`) and distinct `processRunId` (`R2 != R1`):

```sh
adb shell pidof com.reflect.launcher
```

- After restart, make a fresh supervised selection, import and local export to compare IDs within each table. Do not count a requested kill as proof of restart.

- **Build 002 carryover (tracked for Build 004, NOT marked passed by Build 003):** Unexecuted Build 002 scenarios `C12-08`–`C12-19` and safety-skipped `C12-20` (reboot test skipped due to broken physical power button) remain open for Build 004.

#### Step 7 · Stop conditions

Stop immediately and run Step 8 if **any** occur:
- Crash loop, blank/frozen Home, or unresponsive recovery controls.
- Unexpected Home resolver component after switching.
- `appTap`/`launchResult` fires for collector buttons, recovery buttons, Back, scrolling, Recents, or notifications.
- Unexpected permission prompt (network, storage, accessibility, notifications) — only manual Usage access (`ACTION_USAGE_ACCESS_SETTINGS`) is expected when you explicitly open it.
- Any app list, package name, class name, app label, profile serial, or `component=`/`userSerial=` field appears in new ReflectHome Logcat lines (including on `event=appTap`, which must emit **no** `component=`, `userSerial=`, package/class name, label, or profile serial; full target identity lives only in local SQLite `launch_events` / SAF `launch_events.csv`).
- USB disconnect while REFLECT is Home (use Settings via shade or reconnect/reauthorize ADB to restore stock Home).

#### Step 8 · Restore stock Home, verify shutdown, and secure local files

1. Run the proven recovery command (`HOME_SETTINGS`, or `SETTINGS` fallback) and select the exact **stock Home** component recorded in Step 1.
2. Restore any temporarily changed system settings (auto-rotate, font/display size, nav mode).
3. Press Home and **visually** confirm the stock launcher appears.
4. Confirm resolver output matches Step 1 (repeat if Realme UI shows transient resolver lag):

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

5. **Only after both visual confirmation and resolver confirmation**, check whether REFLECT is still running:

```sh
adb shell pidof com.reflect.launcher
```

6. If `pidof` prints a PID, open **Settings → Apps → REFLECT Data Collector → Force stop** (only after items 3 and 4 succeed!). On ADB/connection error, mark shutdown **unconfirmed** and reconnect first.
7. Confirm the remote shell actually executed `pidof`, require `REMOTE_PIDOF_STATUS=1`, `ADB completed remote check`, empty PID output, no errors, and the exact stock Home component:

```sh
adb shell 'pidof com.reflect.launcher; rc=$?; echo "REMOTE_PIDOF_STATUS=$rc"; test "$rc" = 1' &&
  echo "ADB completed remote check" &&
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

8. In terminal 2, stop Logcat capture (`Ctrl+C`). Optionally revoke **Usage access** for **REFLECT Data Collector** after testing if not continuing supervised validation. Verify `$trace_dir` and exported CSVs remain strictly local outside Git (`chmod 700` dir, `600` files) and confirm no files are staged in the repo. Restore prior USB debugging settings if finished.

#### Non-sensitive owner reporting template (share summary ONLY)

Never attach or paste raw CSVs, raw Logcat, app inventories, personal package names/labels, screenshots, or device serials.

```text
REFLECT Build 003 — Supervised C12 Report (non-sensitive summary)
- Candidate commit / APK SHA-256: <commit> / <sha256>
- Device / OS / API / RAM / nav mode: RMX2189 / <android> / API <api> / <ram> / <gesture|3-button>
- Stock Home restored (visual + repeated resolver): YES | NO
- Shutdown confirmed (REMOTE_PIDOF_STATUS=1 + completion marker): YES | NO
- Manifest audit (PACKAGE_USAGE_STATS only + MAIN+LAUNCHER queries, allowBackup=false, 0 services/receivers/providers): PASS | FAIL
- Schema / export format / exclusion policy versions: 1 / 1 / 1
- Usage import batch counts (raw / inserted / deduplicated / gap present): <raw> / <ins> / <dedup> / <Y|N>
- Summary row counts (usage_events / home_sessions / launch_events / catalogue_history / import_log / session_gaps): <u / s / l / c / i / g>
- CSV export read-back DB-vs-CSV parity (all 5 files, actual SAF bytes, RFC-4180 + SHA-256, nulls empty): PASS | FAIL
- Logcat privacy check (0 app lists/packages/classes/labels/profile serials; no component=/userSerial= on appTap): PASS | FAIL
- Generic targets used: <target-A>, <target-B> (no personal names)
- B03-01..B03-12 statuses: <ID: PASS|FAIL|PARTIAL|PENDING|N/A per row>
- Unverified OEM component capture notes (kept generic if sensitive): <count/status>
- Process restart (P1 != P2, R1 != R2, 0 collisions): PASS | FAIL | INCONCLUSIVE
- Carryover Build 002 C12-08..C12-19 (open) and C12-20 (skipped — broken power button): CONFIRMED OPEN
- Usage access revoked post-test: YES | NO
- Raw captures/CSVs retained strictly local outside Git: YES
```

### Wave 2 Progress

- **Status:** ready for integration (Wave 2 complete; awaiting orchestrator integration and fresh independent verifier review).
- **Branch / worktree:** `reflect/build003/agent4-w2` at `/home/muzammilck/Projects/reflect-worktrees/build003-wave2-agent4`.
- **Baseline commit:** `11d903cc89c6e797ef5e6ffa2cb82af27fb65363` (verified branch, HEAD, and clean status before editing).
- **Implementation commit:** `54be5ce7744c3328047c3f43bcb3a1ffdc3f797c` (`app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` — committed separately before this documentation commit).
- **Files changed:**
  - `app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` (new, 765 lines; pure Kotlin — imports `java.io.StringWriter` and `java.util.concurrent.atomic.AtomicLong` only, zero Android imports). Exercises the real integrated Wave 1 pipeline across `HomeSession`, `SessionEvents`, `SelectionDispatcher`, `CatalogueLogic`, `UsageImportLogic`, `CollectorSchema`, and `CsvExporter`:
    1. Multi-session lifecycle (`stopped` tap visit, zero-selection visit, `F1` `staleInstance` with null `sessionKey` and omitted diagnostic IDs, `screenOffWithoutLockEvidence` + `lock` exit, `F4` `USER_PRESENT` after missed `SCREEN_ON`, `F2` `destroyedWithoutStop`, `F5` raw `onStop`/`onDestroy` flags, simulated process restart `run-A` vs `run-B` with distinct `session_id` / `selection_id` and open `exit_* == null` row).
    2. Failed launch (`targetNotFound`), orphan taps (`session_id = null`), unknown `user_serial = null` (`@u_unknown`), and thrown exception → `requestFailed` without leaking message text.
    3. Catalogue `INITIAL` → `ADDED` (Unicode) → `UPDATED` (rename) → `REMOVED` → partial-profile `GAP` (`profileReadFailed:10`, zero false `REMOVED` rows) + zero-future-leakage `reconstructAtSeq` / `reconstructAtWallMs` (including empty + `noCatalogueAtTime` before `INITIAL`).
    4. Single-batch `UsageImportLogic` import (`eventElapsedRealtimeMs == null`, same-ms distinct `dedupKey`s), overlapping re-import `dedupKey` equality + `withPersistenceCounts` invariant, `resolvePreviousAppContext` excluding `com.reflect.launcher` and `com.oppo.launcher/.Launcher` and persisting across lock/unlock, denied usage access (`missingUsageAccess`), and single-batch `clockJump` returning `prevAppAgeMs == null` (cross-batch `inStreamClockJump` deliberately excluded — owned by Wave 2 Agent 1).
    5. Full 5-file RFC-4180 CSV export (`usage_events.csv`, `home_sessions.csv`, `launch_events.csv`, `catalogue_history.csv`, `import_log.csv`) verifying exact §7 headers, CRLF, special chars (`Notes, "Pro"\nLite`), verbatim Unicode (`Γαμμα — कैलेंडर`), verbatim formula (`"=SUM(1,2)"`), empty unquoted `NULL` fields, `SHA-256` hex, `ExportSummary` v1 parity, tampered-count `ExportParityException`, and stream-vs-expected `ExportParityException`.
  - `docs/build003/agent4/TASK.md` (appended Build 003 supervised C12 owner procedure Steps 1–8 + non-sensitive reporting template + this Wave 2 Progress section; Wave 1 content preserved verbatim).
- **Commands and actual results:**
  - `git rev-parse --abbrev-ref HEAD && git rev-parse HEAD && git status --short --branch` → `reflect/build003/agent4-w2`, `11d903cc89c6e797ef5e6ffa2cb82af27fb65363`, clean (exit 0).
  - First compile attempt caught Kotlin non-contract smart-cast on `requireCheck` and `fixture.eventRows` typo (`fixture.usageEvents`); fixed immediately without touching any production file.
  - `export CACHE="$HOME/.cache/reflect-build001" && export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home" && ./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug` → `BUILD SUCCESSFUL in 36s`, `27 actionable tasks: 6 executed, 21 up-to-date` (exit 0; pre-existing `WARNING: platform-tools package is not installed.`). Did **not** run `:app:assembleDebug` so no existing APK was overwritten.
  - `app/build/reports/lint-results-debug.txt` → `0 errors, 12 warnings` (all 12 pre-existing in `AndroidManifest.xml` and `LauncherScreen.kt`; 0 errors and 0 warnings in `CollectorIntegrationChecks.kt`).
  - `STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1) && "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorIntegrationChecksKt` → `CollectorIntegrationChecks: PASS (5 checks)` (exit 0).
  - Import check on `CollectorIntegrationChecks.kt` → only `java.io.StringWriter` and `java.util.concurrent.atomic.AtomicLong` (zero Android imports).
  - `bash -n` on every fenced `sh` block in the new Build 003 owner procedure → all 12 fenced `sh` blocks passed (`rc=0` each; zero ADB commands executed).
  - `git diff --cached --name-only && git diff --cached --check && git commit` for `CollectorIntegrationChecks.kt` → `54be5ce7744c3328047c3f43bcb3a1ffdc3f797c` (1 file, 765 insertions, clean check).
- **Unrun checks / limits:**
  - `:app:testDebugUnitTest` executes 0 JUnit tests because JUnit is absent in the offline cache.
  - Cross-batch `inStreamClockJump` in `UsageImportLogic` is intentionally untested here (fixed and tested by parallel Wave 2 Agent 1 in `UsageImportChecks.kt`).
  - Android runtime behavior (`SQLiteOpenHelper`, `UsageStatsManager`, `LauncherApps.Callback`, SAF CSV export, and UI wiring) awaits Wave 2 Agent 1 integration and supervised C12 testing (`B03-01`–`B03-12` all `PENDING`).
  - Build 002 `C12-08`–`C12-19` and safety-skipped `C12-20` (broken physical power button) remain open for Build 004.
  - No device/ADB commands, network access, APK rebuild, production source/manifest/Gradle edits, merge, push, or experiment collection occurred.
- **Assumptions and handoff notes:**
  - Owner procedure references `versionCode='3'`, `versionName='003'`, label `REFLECT Data Collector`, and `PACKAGE_USAGE_STATS` only per `docs/STATE.md` Wave 2 contract; verify exact values against `agent1-w2` and the fresh independent verifier report before running Step 2.
  - Reminder in Step 6: use an RFC-4180 CSV parser (e.g. Python `csv.reader`) for row-count parity rather than `wc -l`, because embedded newlines inside quoted fields span multiple lines.
- **Blockers:** none for Wave 2 integration.

---

## Wave 3A Assignment · Correction Wave (`V06`/`V10` procedure, `V01`/`V04`/`V08` checklist & fixture integrity)

- Status at dispatch: **assigned (Wave 3A)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent4` on branch `reflect/build003/agent4-w3`.
- Prerequisite: Build 003 candidate `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` (`0e49dfc` state record; Codex verdict `BLOCKED`). Exact Wave 3A base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt`
  - `docs/build003/agent4/TASK.md` (update `B03-01`–`B03-12` + Steps 1–8 procedure sections cleanly to remove `V01`/`V04`/`V06`/`V08`/`V10` contradictions, and append Wave 3A Progress; preserve Wave 1 & Wave 2 historical progress sections verbatim)

### Required fixes

1. **`CollectorIntegrationChecks.kt` (reconcile evidence limitations flagged by Codex):**
   - Fix `CollectorIntegrationChecks.kt:589-609`: include the **actual** `clockJumpBatch.events` inside the exported `fixture.usageEvents` (instead of claiming `insertedCount = 2` in `import_log` while omitting those 2 rows from `usage_events.csv`!). Assert `importLogs.sumOf { it.insertedCount } == fixture.usageEvents.size` (or exact per-batch exported row-count parity matching `import_log`!).
   - Fix `CollectorIntegrationChecks.kt:729-744`: explicitly label synthetic context enrichment as pure-Kotlin resolver test (not claiming to prove `CollectorCoordinator` persistence wiring, which is covered in Wave 3B `CollectorCoordinatorChecks.kt`!).
   - Add a `V05` regression check passing **unfiltered** full-batch events (`[300, 150]`, `homeEntry = 200`) into `UsageImportLogic.resolvePreviousAppContext`, confirming `clockJump` + `prevAppAgeMs == null` (never filtering out future events before calling the resolver!).
   - Keep `CollectorIntegrationChecks.kt` compiling and passing against `ed6d0be` in Wave 3A (Wave 3B updates `verifyExportParity` read-back once Agent 2 merges!).
2. **`docs/build003/agent4/TASK.md` (`B03-01`–`B03-12` & Steps 1–8 procedure):**
   - **`V06`:** State explicitly in `Step 5` and `Step 7` that `event=appTap` in Logcat emits **no** `component=`, `userSerial=`, package name, class name, app label, or profile serial (full target identity lives only in local SQLite `launch_events` / SAF `launch_events.csv`).
   - **`V01`:** Update `B03-07` to verify post-import context reconciliation: open `<target-A>` → return Home → tap `"Import usage events"` → confirm the earlier Home session row is updated with `<target-A>` (not left stuck at stale context or `pendingImport`).
   - **`V04`:** Update `B03-02`/`B03-03` notes to confirm `partial` / `failed` / `permissionDenied` batches do **not** advance the retry cursor (only `status = 'success'` advances it).
   - **`V08`:** Update `B03-09`/`B03-10` to note exported SAF files are re-read, RFC-4180 record-counted, and SHA-256 verified against the actual written bytes (current UI token `verified=true`).
   - **`V10`:** Update `B03-03` to use the explicit `"Re-import last 1h"` button for controlled overlapping deduplication verification, and state honestly how unqueried gaps occur/are verified (single incremental import window capped at `24h` so >24h elapsed produces an honest `unqueriedGap`, supplemented by JVM gap checks — never claim an unreachable manual trigger!).
   - Retain explicit **local-storage-only SAF destination** instruction (note `EXTRA_LOCAL_ONLY` is a provider hint, not an enforcement guarantee).
   - Re-run `bash -n` on every fenced `sh` block (do not run ADB).

### Checks & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
"$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorIntegrationChecksKt
```

Do **not** run `:app:assembleDebug`. Zero device/ADB access, no merge/push. Commit `CollectorIntegrationChecks.kt` first, then `TASK.md` separately; mark at most **ready for integration**.

### Wave 3A Progress

- **Status:** ready for integration (Wave 3A complete; awaiting orchestrator integration and Wave 3B wiring).
- **Branch / worktree:** `reflect/build003/agent4-w3` at `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent4`.
- **Baseline commit:** `09611ca2e0e502177a3811692a471912b1a54b99` (verified branch, HEAD, and clean status before editing).
- **Implementation commit:** `bee94136c49e1335f81d7a858997a9f2801c93de` (`app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` — committed separately before this documentation commit).
- **Files changed:**
  - `app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` (imports unchanged: `java.io.StringWriter` and `java.util.concurrent.atomic.AtomicLong` only; compiles and passes against `ed6d0be` without touching production code):
    - Included actual `clockJumpBatch.events` (verified `size == 2`) in the exported `usage_events.csv` fixture (`b1.events + clockJumpBatch.events`), with `importLogs.sumOf { it.insertedCount } == eventRows.size` and per-batch parity assertions against `fixture.usageEvents`.
    - Explicitly documented the `enrichedSessions` block as pure-Kotlin resolver enrichment for CSV export fixture shaping (does **not** claim to test `CollectorCoordinator` persistence wiring, which Wave 3B covers in `CollectorCoordinatorChecks.kt`).
    - Added `checkUnfilteredV05ClockJumpAroundHomeEntry()` passing unfiltered `[300, 150]` around `homeEntryWallMs = 200` directly into `UsageImportLogic.resolvePreviousAppContext`, asserting `clockJump`, `prevAppAgeMs == null`, and `prevAppPackage == "com.example.before"`.
    - Noted that Wave 3B updates `verifyExportParity` read-back assertions after Agent 2 merges.
    - Updated `runCollectorIntegrationChecks()` return count from `5` to `6`.
  - `docs/build003/agent4/TASK.md` (updated `B03-02`–`B03-04`, `B03-07`, `B03-09`–`B03-10`, Steps 5–7, and the non-sensitive reporting template; appended this Wave 3A Progress section; Wave 1 & Wave 2 historical progress sections preserved verbatim):
    - **`V06`:** Step 5, Step 7, `B03-04`, and reporting template state explicitly that `event=appTap` in Logcat emits **no** `component=`, `userSerial=`, package/class name, app label, or profile serial (full target identity lives only in local SQLite `launch_events` / SAF `launch_events.csv`).
    - **`V01`:** `B03-07` verifies post-import context reconciliation (`<target-A>` → Home → `"Import usage events"` → earlier Home session row updated, not stuck at stale context or `pendingImport`).
    - **`V04`:** `B03-02` and `B03-03` confirm `partial`, `failed`, and `permissionDenied` batches do **not** advance the retry cursor (only `status = 'success'` advances it).
    - **`V08`:** `B03-09`, `B03-10`, Step 6 SAF note, and reporting template reflect actual written SAF file read-back RFC-4180 record-count + SHA-256 verification (current UI token `verified=true`).
    - **`V10`:** `B03-03` uses the explicit `"Re-import last 1h"` button for controlled overlapping deduplication verification and honestly describes the 24h incremental window cap / `unqueriedGap` behavior (supplemented by JVM gap checks, no unreachable manual gap trigger claimed).
    - Retained explicit **local-storage-only SAF destination** instruction (`EXTRA_LOCAL_ONLY` is a provider hint only, not an enforcement guarantee).
- **Commands and actual results:**
  - `git branch --show-current && git rev-parse HEAD && git status --short --branch` → `reflect/build003/agent4-w3`, `09611ca2e0e502177a3811692a471912b1a54b99`, clean (exit 0).
  - `export CACHE="$HOME/.cache/reflect-build001" && export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home" && ./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug` → `BUILD SUCCESSFUL in 2m 20s`, `27 actionable tasks: 27 executed` (exit 0; pre-existing `WARNING: platform-tools package is not installed.`). Did **not** run `:app:assembleDebug`.
  - `tail -n 10 app/build/reports/lint-results-debug.txt` → `0 errors, 12 warnings` (`0` occurrences of `CollectorIntegrationChecks` in the lint report).
  - `STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1) && "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CollectorIntegrationChecksKt` → `CollectorIntegrationChecks: PASS (6 checks)` (exit 0).
  - `grep '^import ' app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt` → only `java.io.StringWriter` and `java.util.concurrent.atomic.AtomicLong` (zero Android imports).
  - `bash -n` via Python over all fenced ```` ```sh ```` blocks in `docs/build003/agent4/TASK.md` → **15/15 OK** (`rc=0` each, covering all 12 blocks in Steps 1–8 plus the 3 check blocks at lines 69, 168, and 422; zero ADB commands executed).
  - `git add app/src/test/java/com/reflect/launcher/CollectorIntegrationChecks.kt && git diff --cached --name-only && git diff --cached --check && git commit` → `bee94136c49e1335f81d7a858997a9f2801c93de` (`1 file changed, 74 insertions(+), 7 deletions(-)`).
- **Unrun checks / limits:**
  - `:app:assembleDebug` was not run (per Wave 3A assignment).
  - `:app:testDebugUnitTest` executes `0` JUnit tests without JUnit in the offline cache.
  - Real `verifyExportParity` SAF read-back assertions and `CollectorCoordinator` persistence/reconciliation wiring tests (`V01`/`V04`/`V05`/`V07`/`V08`/`V09`/`V10`) await Wave 3A Agent 1–3 merges and Wave 3B (`CollectorCoordinatorChecks.kt`).
  - No device/ADB access, raw data, network access, production source/manifest/Gradle edits, merge, push, or experiment collection occurred. All `B03-01`–`B03-12` remain `PENDING`; Build 002 `C12-08`–`C12-19` and safety-skipped `C12-20` remain open for Build 004.
- **Blockers:** none for Wave 3A integration.
