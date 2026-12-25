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

## Progress

Status: assigned (Wave 1 — awaiting owner dispatch).
