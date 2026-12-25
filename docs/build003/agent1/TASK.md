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
