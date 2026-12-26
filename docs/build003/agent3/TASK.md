# Build 003 · Agent 3 · Usage access, `UsageEvents` importer and previous-app context

## Assignment

- Status at dispatch: **assigned (Wave 1)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-agent3` on branch `reflect/build003/agent3`.
- Prerequisite: closed Build 002 commit `649d5791b622df12c2b24921abf6d02799beceaa`. Base commit is the direct child of `649d579` adding all four Build 003 Wave 1 contracts on `main` (exact SHA given in the dispatch prompt and `docs/STATE.md`). Match initial `HEAD` to that SHA, verify branch and clean status, and record it below before editing.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` (§§2.1, 3, 4, 5, 7, 8), `docs/context.md`, and this contract. Build 002 task records are reference history only.
- **Exact writable paths** (all other paths read-only):
  - `app/src/main/java/com/reflect/launcher/UsageImportLogic.kt` (new)
  - `app/src/main/java/com/reflect/launcher/UsageImporter.kt` (new)
  - `app/src/test/java/com/reflect/launcher/UsageImportChecks.kt` (new)
  - `docs/build003/agent3/TASK.md` (progress section only)

## Objective and required behavior

Implement on-demand `UsageEvents` import (plus usage-access detection and Settings route helper) and the `spec.md` §4 previous-app context resolver. Keep `UsageImportLogic.kt` 100% pure Kotlin (zero Android imports, JVM-testable). Zero background polling, `WorkManager`, `JobScheduler`, `AlarmManager`, or persistent services. Do **not** edit `AndroidManifest.xml` in Wave 1 — document the exact Wave 2 permission line (`<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" />`) in your handoff. Leave all existing Build 002 files untouched and compiling cleanly.

## Shared Build 003 Schema v1 contract (usage & context slice)

1. **`usage_events` row shape** (matches Agent 2 `CollectorSchema.kt` verbatim):
   `import_batch_id` (`TEXT`), `original_order_index` (`INTEGER`, 0-based order returned by `queryEvents` in that batch), `event_wall_ms` (`INTEGER`), `event_elapsed_realtime_ms` (`INTEGER?` — **ALWAYS `null` for historical `UsageEvents`; never fabricate!**), `event_type` (`INTEGER`), `package_name` (`TEXT`), `class_name` (`TEXT?`), `timezone_id` (`TEXT` — observed at import time; document limitation that `UsageEvents` stores UTC epoch ms only!), `utc_offset_ms` (`INTEGER`), `dedup_key` (`TEXT`).
2. **Deduplication key (overlapping-interval safe):**
   - Do **not** include `import_batch_id` or `original_order_index` in `dedup_key` (because re-querying an overlapping window resets batch order index to `0`).
   - Track `sameTupleOrdinal` (`0, 1, 2, ...`) for identical `(eventWallMs, eventType, packageName, className ?: "")` tuples occurring within the same query batch so two genuinely distinct same-ms identical events are preserved while overlapping re-imports deduplicate idempotently:
     `dedupKey = "$eventWallMs|$eventType|$packageName|${className.orEmpty()}|$sameTupleOrdinal"`
   - Document boundary caveat if a partial overlap splits two identical same-ms events across window edge (rare; disclose honestly in `gap_notes` when `queryStart == previousEnd` boundary events occur).
3. **`import_log` row shape:**
   `import_batch_id` (`"imp:$processRunId:$batchSeq"`), `query_start_wall_ms`, `query_end_wall_ms`, `attempt_wall_ms`, `attempt_elapsed_realtime_ms`, `timezone_id`, `utc_offset_ms`, `boot_count` (`INTEGER?`), `status` (`success` | `partial` | `failed` | `permissionDenied`), `failure_category` (`TEXT?`), `raw_count`, `inserted_count`, `deduplicated_count`, `gap_notes`.
4. **Gap detection (pure Kotlin):**
   - Usage access denied → `status = permissionDenied`, `raw_count = 0`, explicit `gap_notes`.
   - Unqueried gap between previous successful `query_end_wall_ms` and new `query_start_wall_ms` → record explicit gap note (do not claim completeness).
   - Wall-clock jump backward (`endMs < startMs`, or `event_wall_ms` decreasing relative to `original_order_index`) → record `clockJump` gap note; never clamp or rewrite original timestamps.
   - `DEVICE_SHUTDOWN` (`26`) / `DEVICE_STARTUP` (`27`) observed in batch → record reboot boundary note.
   - Note that `timezone_id` / `utc_offset_ms` reflect import-time observation, not historical event timezone.
5. **Previous-app context resolver (`UsageImportLogic.kt`):**
   - Input: ordered list of imported `UsageEventRecord`s, `homeEntryWallMs: Long`, `usageAccessGranted: Boolean`, `exclusionPolicy: ExclusionPolicy`, `importAvailable: Boolean`.
   - Output `PreviousAppContext`: `prevAppId` (`TEXT?`, `"$pkg/${cls ?: ""}"` or exact format matching policy — note `UsageEvents` does not carry profile `UserHandle`/serial, so document that limitation explicitly as `userSerial = null` / package-component context only!), `prevAppPackage` (`TEXT?`), `prevAppClass` (`TEXT?`), `prevAppEventWallMs` (`INTEGER?`), `prevAppAgeMs` (`INTEGER?`), `contextStatus` (`resolved` | `missingUsageAccess` | `noPriorRealApp` | `clockJump` | `pendingImport` | `unverifiedExclusions`), `exclusionPolicyVersion` (`"1"`).
   - Consider foreground-activity entry events only: `ACTIVITY_RESUMED` (`1`, same integer constant as legacy `MOVE_TO_FOREGROUND`). Do **not** infer from pause/stop/service/shortcut events.
   - Scan events with `eventWallMs <= homeEntryWallMs`, preferring greatest `eventWallMs`, breaking ties by greatest `(batchOrder, originalOrderIndex)` if supplied.
   - **Strict verified exclusion policy (`EXCLUSION_POLICY_VERSION = "1"`):**
     - Default verified exclusions contain **only** evidence-backed IDs from Build 001/002:
       - Package-wide: `com.reflect.launcher` (REFLECT)
       - Exact component: `com.oppo.launcher/.Launcher` (verified stock Home on RMX2189)
     - **Do NOT hardcode guessed OEM Recents, SystemUI, or permission-dialog component names!** Expose configurable `excludedPackages: Set<String>` and `excludedComponents: Set<String>` plus `unverifiedExclusionTargets: List<String>` (`["stockRecents", "systemUI", "permissionDialogs"]`) so Build 004 / owner can supply verified C12 IDs without rewriting logic.
     - Whenever a selected candidate is not in the verified exclusions, still return it as `prevApp*` (never substitute Home or invent a blank app!) — if `exclusionPolicy.unverifiedExclusionTargets.isNotEmpty()`, expose a boolean flag `hasUnverifiedExclusions = true` (or note in `contextStatus` / metadata while preserving the resolved candidate fields cleanly so Wave 2/Lab can audit whether any unverified system component slipped in!).
   - Persist last genuine real app across lock/unlock (`KEYGUARD_SHOWN=17`, `KEYGUARD_HIDDEN=18`, `SCREEN_INTERACTIVE=15`, `SCREEN_NON_INTERACTIVE=16` do **not** clear the previous real app!).
   - `prevAppAgeMs = homeEntryWallMs - prevAppEventWallMs`. If negative (clock jump), set `prevAppAgeMs = null` and `contextStatus = "clockJump"` (never clamp to `0`).
   - If `!importAvailable` → `pendingImport`; if `!usageAccessGranted` → `missingUsageAccess`; if no eligible real app precedes `homeEntryWallMs` → `noPriorRealApp`.
6. **`UsageImporter.kt` (Android adapter):**
   - `hasUsageAccess(context: Context): Boolean` using `AppOpsManager.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)` (handling `MODE_DEFAULT` safely via `checkCallingOrSelfPermission` without crashing or requesting dialogs).
   - `createUsageAccessSettingsIntent(): Intent` returning `Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)` (with safe caller fallback documentation).
   - `importRange(context, processRunId, batchSeq, startWallMs, endWallMs, previousQueryEndWallMs?, bootCount?): UsageImportResult` — MUST be called off the UI thread; wraps `UsageStatsManager.queryEvents(startWallMs, endWallMs)`, iterates `UsageEvents.Event` cleanly, catches `SecurityException` and `RuntimeException` without logging raw exception text, private package names, or event contents to Logcat!
   - Do not retain any `Activity` reference.

## Checks and acceptance criteria

- `app/src/test/java/com/reflect/launcher/UsageImportChecks.kt` (dependency-free pure-Kotlin `main()`):
  - Overlapping re-imports produce identical `dedup_key`s and preserve two distinct same-ms identical events (`sameTupleOrdinal` 0 and 1).
  - Timestamp ties preserve original order index; non-monotonic/backward wall-clock jumps emit `clockJump` gap without modifying timestamps.
  - `event_elapsed_realtime_ms` is strictly `null` for all imported historical events.
  - Denied usage access yields `permissionDenied` / `missingUsageAccess` (never throws, never invents a previous app).
  - Unqueried interval gap and `DEVICE_SHUTDOWN`/`DEVICE_STARTUP` reboot notes detected.
  - Context resolver skips `com.reflect.launcher` and `com.oppo.launcher/.Launcher`, preserves prior real app across lock/unlock/screen events, ignores non-`ACTIVITY_RESUMED` events, computes `prevAppAgeMs` accurately, sets `prevAppAgeMs = null` on negative delta (`clockJump`), returns `noPriorRealApp` when only excluded apps exist (never substitutes Home), accepts injected verified Recents/SystemUI/permission-dialog exclusions, and never guesses unverified components!
- Compile with offline Gradle and execute `UsageImportChecksKt` via cached JDK 17 (remember `:app:testDebugUnitTest` executes `0` JUnit tests without JUnit!):
  ```sh
  export CACHE="$HOME/.cache/reflect-build001"
  export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
  ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
  STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
  "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.UsageImportChecksKt
  ```
- Note explicitly that `UsageStatsManager` / `AppOpsManager` behavior on Realme UI (including vendor retention window and exact Recents/SystemUI/permission-dialog component IDs) awaits Build 003/004 C12 testing.

## Limits and handoff

Build 003 Wave 1 only. Zero new dependencies. No device/ADB access, raw data, personal logs, network, `AndroidManifest.xml` edits, background polling/WorkManager/AlarmManager/services, SQLite code (Agent 2), catalogue code (Agent 4), Activity/UI/Gradle edits, or experiment collection. Never log package inventories or usage events to Logcat. No production code in docs.

Before committing, stage only assigned paths; inspect `git diff --cached --name-only`, `git diff --cached`, and `git diff --cached --check` (including privacy). Commit implementation + checks first; then separately commit progress below with baseline SHA, implementation commit ID (never self-referential), exact commands and actual outcomes, unrun checks, provisional assumptions (including exact Wave 2 manifest permission line), blockers, and final `git status --short --branch`. Mark at most **ready for integration**. Leave worktree intact; no merging, pushing, or stage changes.

## Progress

- Status: **ready for integration** (Wave 1).
- Branch: `reflect/build003/agent3`
- Baseline SHA: `547fd68a708bc507f0e15a0419713e1d09c53b51`
- Implementation + checks commit: `4576202ee5ed5d8ee37427cba8d1a6a83a3497cc`
- Added files (strictly within writable scope; zero edits to existing Build 002 files, manifest, Gradle, UI, or sibling contracts):
  - `app/src/main/java/com/reflect/launcher/UsageImportLogic.kt` (564 lines, pure Kotlin, zero Android imports): Schema v1 row shapes (`RawUsageEvent`, `UsageEventRecord` enforcing strictly `null` `eventElapsedRealtimeMs`, `ImportLogRecord` with `withPersistenceCounts`, `UsageImportResult`, `ExclusionPolicy`, `PreviousAppContext`); overlapping-window-safe `dedupKey` (`"$eventWallMs|$eventType|$packageName|${className.orEmpty()}|$sameTupleOrdinal"`); gap/clock-jump/reboot/boundary-overlap/timezone-basis notes; and `ACTIVITY_RESUMED` (1) previous-app context resolver preserving prior real app across lock/unlock/screen events, excluding only verified Build 001/002 IDs by default (`com.reflect.launcher`, `com.oppo.launcher/.Launcher`, matching both `.Launcher` and `com.oppo.launcher.Launcher` forms) with configurable injection for unverified targets (`["stockRecents", "systemUI", "permissionDialogs"]`), never substituting Home, and never leaking future events.
  - `app/src/main/java/com/reflect/launcher/UsageImporter.kt` (236 lines, Android adapter): `hasUsageAccess` via `AppOpsManager.unsafeCheckOpNoThrow` (handling `MODE_DEFAULT` via `checkCallingOrSelfPermission`), `createUsageAccessSettingsIntent` (`Settings.ACTION_USAGE_ACCESS_SETTINGS` with caller fallback documentation), and off-UI-thread `importRange` wrapping `UsageStatsManager.queryEvents` with `applicationContext` only, no retained `Activity`, no background polling/services, and zero Logcat logging of packages, events, or raw exception messages.
  - `app/src/test/java/com/reflect/launcher/UsageImportChecks.kt` (383 lines, dependency-free pure-Kotlin `main()`): covers overlapping dedup keys, same-ms ordinals, boundary split caveat, `withPersistenceCounts` invariant, strict `null` `eventElapsedRealtimeMs` enforcement, order-tie preservation, unqueried gaps, non-monotonic/backward clock jumps, `DEVICE_SHUTDOWN`/`DEVICE_STARTUP` reboot notes, denied/pending access, verified exclusions (short + full class forms), lock/unlock persistence, future-event isolation, `noPriorRealApp`, negative-delta/in-stream/explicit `clockJump`, and configurable injection of verified Recents/SystemUI/permission-dialog exclusions.

### Commands and actual results

- Offline Gradle build, unit-test compile, and lint (after initial test run caught and fixed a double-dot typo in `matchesComponentExclusion` at `UsageImportLogic.kt:206`):
  ```sh
  export CACHE="$HOME/.cache/reflect-build001"
  export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
  ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
  ```
  Outcome: `BUILD SUCCESSFUL in 2m 20s` (45 actionable tasks: 12 executed, 33 up-to-date). Gradle printed `WARNING: platform-tools package is not installed.` (pre-existing SDK cache condition). `app/build/reports/lint-results-debug.txt`: `0 errors, 12 warnings` (all pre-existing in `AndroidManifest.xml` and `LauncherScreen.kt`; zero warnings in new Wave 1 files).
- Standalone pure-Kotlin checks on JDK 17 (note `:app:testDebugUnitTest` executes 0 JUnit tests because JUnit is absent):
  ```sh
  STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
  "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.UsageImportChecksKt
  ```
  Outcome: first run exited `1` at `UsageImportChecks.kt:224` (double-dot bug in `matchesComponentExclusion`); fixed in `UsageImportLogic.kt:206` and re-ran full Gradle build + checks; second run exited `0` with `UsageImportChecks: PASS`.
- Static checks: `grep -n '^import ' app/src/main/java/com/reflect/launcher/UsageImportLogic.kt` returned none; `grep` for `android.util.Log`, `Log.`, `println`, `WorkManager`, `JobScheduler`, `AlarmManager`, and `Service` across both production files returned only the KDoc note in `UsageImporter.kt:28`.

### Unrun checks

- Android runtime execution of `UsageImporter` (`UsageStatsManager.queryEvents`, `AppOpsManager.unsafeCheckOpNoThrow`, `ACTION_USAGE_ACCESS_SETTINGS` resolution) on API 30 / Realme UI (no ADB/device/emulator access in Wave 1).
- Gradle `:app:testDebugUnitTest` (not run; repository has no JUnit dependency so it executes 0 tests).
- SQLite persistence round-trip with Agent 2 `CollectorStore` and Wave 2 UI/executor wiring.
- Build 003/004 C12 verification of Realme UI `UsageEvents` retention window and exact Recents, SystemUI, and permission-dialog component IDs.

### Wave 2 handoff notes & provisional assumptions

- **Exact Wave 2 manifest permission line** (not edited in Wave 1):
  `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" />`
- Wave 2 must call `UsageImporter.importRange(...)` off the UI thread (it enforces `Looper.myLooper() != Looper.getMainLooper()` when a main looper is present), persist rows via `CollectorStore`, and update `importLog` with actual SQLite counts via `ImportLogRecord.withPersistenceCounts(insertedCount, deduplicatedCount)` (Wave 1 leaves `insertedCount = 0`, `deduplicatedCount = 0` on unpersisted results rather than fabricating persistence evidence).
- When `ExclusionPolicy.unverifiedExclusionTargets` is non-empty and an eligible candidate is found, `resolvePreviousAppContext` returns `contextStatus = "resolved"` with `hasUnverifiedExclusions = true` (preserving all `prevApp*` fields cleanly while flagging auditability).
- An event with `eventWallMs > homeEntryWallMs` that precedes (by `(batchOrder, originalOrderIndex)`) an event with `eventWallMs <= homeEntryWallMs` flags `clockJump` (`prevAppAgeMs = null`); strictly later-ordered future events are ignored without triggering `clockJump` to prevent future leakage.
- `timezoneId` / `utcOffsetMs` represent import-time observation only (`UsageEvents` stores UTC epoch ms), and `userSerial` is always `null` (`UsageEvents` does not carry `UserHandle` / profile serial).
- Blockers: none for Wave 1 integration. Pending Wave 2 wiring and Build 003/004 C12 device validation before collection.

---

## Wave 3A Assignment · Correction Wave (`V02` future leakage, `V03` skipped-entry false `REMOVED`, `V07` scan timestamp)

- Status at dispatch: **assigned (Wave 3A)**. Manual owner dispatch.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent3` on branch `reflect/build003/agent3-w3`.
- Prerequisite: Build 003 candidate `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` (`0e49dfc` state record; Codex verdict `BLOCKED`). Exact Wave 3A base SHA is given in the dispatch prompt and `docs/STATE.md`. Verify branch, `HEAD`, and clean status before editing.
- **Exact writable paths** (all others read-only):
  - `app/src/main/java/com/reflect/launcher/CatalogueLogic.kt`
  - `app/src/main/java/com/reflect/launcher/CatalogueTracker.kt`
  - `app/src/test/java/com/reflect/launcher/CatalogueChecks.kt`
  - `docs/build003/agent3/TASK.md` (Wave 3A Progress section only; preserve Wave 1 progress)

### Required fixes

1. **`V02` (High — future catalogue leakage on out-of-order wall times):** In `CatalogueLogic.kt:293, 392-411`, `reconstructAtWallMsWithStatus(history, atWallMs)` currently finds `latestSeqAtOrBefore` and replays **all** earlier sequences, leaking batch `(2, 300, B)` when querying `atWallMs = 200` on `(1, 100, A), (2, 300, B), (3, 150, C)`.
   - Fix: group `history` by `catalogueSeq` and keep **only** batches whose `maxOf { it.effectiveWallMs } <= atWallMs`. Replay **only** those eligible batches in ascending `catalogueSeq` order (do NOT call `reconstructAtSeqWithStatus(history, latestSeqAtOrBefore)`!).
   - With `(1, 100, A), (2, 300, B), (3, 150, C)` at `atWallMs = 200`: batch 2 is excluded, returning `candidates = [A, C]` (zero future leakage!). If any batch with `catalogueSeq < targetSeq` had `effectiveWallMs > atWallMs`, set `status = STATUS_OK_WITH_GAPS` and append fixed gap note `"outOfOrderFutureBatchExcluded"` (without revealing the excluded app's name/package/label!).
   - Also keep `reconstructAtSeqWithStatus` unchanged for exact sequence lookups.
2. **`V03` (High — skipped unreadable `componentName` causing false `REMOVED`):**
   - Add `val skippedEntryCount: Int = 0` to `ProfileScanOutcome` (default `0` for compatibility).
   - In `CatalogueLogic.diffCatalogue`: when `profile.skippedEntryCount > 0`, treat that profile as **incomplete** (add to `failedSerials` / remove from `succeededSerials` — **never** emit `REMOVED` for missing apps from that profile!) and emit a `GAP` row (`app_id = "__gap__"`, `is_launchable = null`, `gap_note = "entriesUnreadable:${profile.skippedEntryCount}:${serialOrUnknown}"`), setting `hasGap = true`. Keep reading valid entries from other cleanly read profiles accurately (and optionally retain readable entries? Wait: for the partial profile itself, valid `ADDED`/`UPDATED` entries observed can still be emitted safely as long as **no** `REMOVED` is emitted for that profile — keep it conservative and explicit!).
   - In `CatalogueTracker.kt:290-318`: count `skippedEntries++` whenever `info.componentName` is `null` or throws `RuntimeException`, and pass `skippedEntryCount = skippedEntries` into `ProfileScanOutcome`.
3. **`V07` (Medium — scan timestamps preceded enumeration):** In `CatalogueTracker.kt:220-226, 272-330`, capture `effectiveWallMs`, `effectiveElapsedRealtimeMs`, `timezoneId`, `utcOffsetMs` (and `bootCount` via optional `bootCountProvider: (() -> Int?)? = null`, defaulting to existing safe read only if null — Wave 3B supplies cached background value!) **after** profile/activity enumeration completes so the snapshot timestamp reflects the completed observation rather than predating slow enumeration. Keep `storageSerializer` and zero Logcat inventory logging intact.
4. **Regression checks (`CatalogueChecks.kt`):**
   - Exact **`V02`** repro: `(1, 100, A), (2, 300, B), (3, 150, C)` at `atWallMs = 200` → returns `[A, C]` (NO `B`), `status == okWithGaps`, gap note `outOfOrderFutureBatchExcluded`, zero leak of `B`'s identity. Also verify normal monotonic sequences still return `status == ok`.
   - Exact **`V03`** repro: existing `A` + empty profile with `readSucceeded = true, skippedEntryCount = 1` → `hasGap == true`, `GAP` row `entriesUnreadable:1:0`, zero `REMOVED(A)` rows! Also verify `ADDED` from a second cleanly-read profile still emits while the partial profile emits zero `REMOVED`s.
   - Verify `V03` interaction with `forceSnapshot = true` (must NOT delete `A` from the profile that had `skippedEntryCount > 0`!).
   - Keep all existing checks passing.

### Checks & handoff

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
"$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CatalogueChecksKt
```

Do **not** run `:app:assembleDebug` (preserve candidate APK until Wave 3B). Zero new dependencies, zero device/ADB access, zero Logcat inventory dumps, no merge/push. Commit implementation + checks first, then Wave 3A Progress separately; mark at most **ready for integration**.

### Wave 3A Progress

- Status: **ready for integration** (Wave 3A).
- Branch: `reflect/build003/agent3-w3`
- Baseline SHA: `09611ca2e0e502177a3811692a471912b1a54b99`
- Implementation + checks commit: `284900ea8cff2c2ab78033c55ff071d8ba99dbfd`
- Changed files (strictly within Wave 3A writable scope):
  - `app/src/main/java/com/reflect/launcher/CatalogueLogic.kt`:
    - **V02:** Replaced `latestSeqAtOrBefore` delegation in `reconstructAtWallMsWithStatus` with per-`catalogueSeq` batch filtering (`batch.maxOf { it.effectiveWallMs } <= atWallMs`) replayed in ascending `catalogueSeq` order via private helper `reconstructFromEligible`. When any batch with `catalogueSeq < targetSeq` is excluded as out-of-order future, sets `status = STATUS_OK_WITH_GAPS` and appends fixed gap note `outOfOrderFutureBatchExcluded` (zero excluded app identity leaked). Kept `reconstructAtSeqWithStatus` behavior unchanged.
    - **V03:** Added `skippedEntryCount: Int = 0` to `ProfileScanOutcome`, `GAP_ENTRIES_UNREADABLE_PREFIX = "entriesUnreadable:"`, `entriesUnreadableGapNote(skippedCount, userSerial)`, non-negative `require` validation, deterministic profile sort tie-breaker, and `entriesUnreadable:` support in `parseGapSerial`. When `skippedEntryCount > 0`, `diffCatalogue` marks that profile incomplete (`failedSerials`, never `REMOVED`, including when `forceSnapshot = true`), emits `GAP` row (`app_id = "__gap__"`, `is_launchable = null`, `gap_note = "entriesUnreadable:<count>:<serialOrUnknown>"`), and sets `hasGap = true`, while cleanly read profiles still emit normally.
  - `app/src/main/java/com/reflect/launcher/CatalogueTracker.kt`:
    - **V03:** Counted `skippedEntries++` whenever `info.componentName` is `null` or throws `RuntimeException` and passed `skippedEntryCount = skippedEntries` to `ProfileScanOutcome`.
    - **V07:** Added trailing optional `bootCountProvider: (() -> Int?)? = null` (defaults to existing safe `Settings.Global.getInt` read when `null`) and moved capture of `effectiveWallMs`, `effectiveElapsedRealtimeMs`, `timezoneId`, `utcOffsetMs`, and `bootCount` into `buildScanInput(...)` called **after** profile/activity enumeration completes (on all return paths). Preserved `storageSerializer` and zero Logcat inventory logging.
  - `app/src/test/java/com/reflect/launcher/CatalogueChecks.kt`:
    - Added `checkOutOfOrderFutureBatchExcludedAtWallMs` (exact V02 repro `(1,100,A),(2,300,B),(3,150,C)` at `200`, fixed gap note & zero identity leak, reversed-order determinism, unchanged `reconstructAtSeqWithStatus`, normal monotonic `ok` status, before-earliest `noCatalogueAtTime`, and atomic mixed-batch exclusion).
    - Added `checkSkippedEntryCountEmitsGapAndNeverRemovesApps` (exact V03 repro with normal diff, `forceSnapshot = true` on known + unknown serials, mixed partial profile 0 + clean profile 10 `ADDED`, reconstruction preservation with `okWithGaps`, and clean empty `skippedEntryCount = 0` removal).

#### Commands and actual results

- Offline Gradle compile and lint (`:app:assembleDebug` deliberately NOT run):
  ```sh
  export CACHE="$HOME/.cache/reflect-build001"
  export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
  ./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug
  ```
  Outcome: `BUILD SUCCESSFUL in 2m 56s` (`27 actionable tasks: 27 executed`; pre-existing `WARNING: platform-tools package is not installed.`). `app/build/reports/lint-results-debug.txt`: `0 errors, 12 warnings` (zero issues in `CatalogueLogic.kt` or `CatalogueTracker.kt`).
- Standalone pure-Kotlin checks on cached JDK 17:
  ```sh
  STDLIB=$(find "$GRADLE_USER_HOME/caches" -name 'kotlin-stdlib-2.0.21.jar' | head -n 1)
  "$JAVA_HOME/bin/java" -cp "app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$STDLIB" com.reflect.launcher.CatalogueChecksKt
  ```
  Outcome: exited `0` — `CatalogueChecks: PASS (9 checks)`.
- Static check: `grep -n "Log\.\|println\|android\.util\.Log"` on `CatalogueLogic.kt` and `CatalogueTracker.kt` returned no matches.

#### Unrun checks & handoff notes

- `:app:assembleDebug` intentionally skipped per Wave 3A instructions (candidate APK preserved until Wave 3B).
- `:app:testDebugUnitTest` not run (no JUnit dependency in repository; executes `0` tests).
- Android runtime / device / ADB execution of `CatalogueTracker` (`LauncherApps`, `UserManager`, `bootCountProvider`) not run (Wave 3A is offline JVM/compile only).
- Wave 3B note: `CatalogueTracker` now exposes optional trailing `bootCountProvider: (() -> Int?)? = null` so the coordinator can supply a background-cached boot count.
- Blockers: none. Ready for Wave 3A integration.
