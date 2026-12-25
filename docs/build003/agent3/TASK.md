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

Status: assigned (Wave 1 — awaiting owner dispatch).
