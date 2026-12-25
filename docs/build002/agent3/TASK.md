# Build 002 · Agent 3 · Explicit selection and launch request

## Assignment

- Status at dispatch is assigned for wave 1. The owner dispatches manually.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build002-agent3` on `reflect/build002/agent3`.
- Prerequisite is accepted Build 001 with authorization at `9a69a85` and owner rules at `b365f8297154d9966b5e41a658645883fe3156b9`. Base is the single direct child of that rules commit adding these four contracts on main. Match initial HEAD to the full dispatch SHA, check branch and clean status and record that SHA before edits. No other wave 1 contribution is required.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` §§1–4 and relevant parts of §§7–8, `docs/context.md` and this contract. Use only the recorded C12 summary and synthetic cases. The archived procedure in `docs/build001/agent3/TASK.md` is reference only.
- Write only the following repository paths in your worktree. All other paths, including shared controls, other tasks and other branches, are read-only.

- `app/src/main/java/com/reflect/launcher/AppLaunch.kt`
- `app/src/main/java/com/reflect/launcher/Selection.kt`
- `app/src/test/java/com/reflect/launcher/SelectionChecks.kt`
- `docs/build002/agent3/TASK.md` (progress below)

## Objective and interfaces

Implement the explicit app-row selection path in package `com.reflect.launcher`. Provide `internal class AppLaunch(activity: Activity)` with main-thread `fun select(component: ComponentName, user: UserHandle, sessionId: Long?)` returning Unit. Agent 2 supplies the exact bound pair and Agent 1 supplies the current opportunity ID later via Activity wiring. This branch must compile independently without those classes. Keep request/result semantics testable in ordinary Kotlin in Selection.kt, with the Android call and diagnostics in AppLaunch.kt. Do not retain an Activity beyond its lifetime.

- For a single explicit activation record one tap before attempting one LauncherApps.startMainActivity request for that same component and user. Pair exactly one result to the original tap even if the call fails. No intent substitutes, retries, inferred targets, timers, deduplication of separate intentional taps or assumptions about rendered Activities. No selection from Settings recovery, Recents, notifications, lifecycle callbacks or direct switches.
- Use local INFO ReflectHome diagnostics with `event=appTap` then `event=launchResult`, process-unique `selectionId`, original `sessionId` or explicit `unknown`, `pid`, `wallMs` and `elapsedRealtimeMs` for each event. Include a minimal selected component/profile reference on the tap for supervised local checking, no unrelated inventory, labels, intent contents, exception text or private content. Keep actual logs local. Document the exact fields and any opaque identifier limits. No durable identity scheme.
- Result uses `result=requested` for normal API return, `result=failed` with fixed category for a failed request or unavailable service. Handle missing, disabled, stale or denied targets gracefully with safe feedback and continued recovery. Failed requests remain separate intent evidence. A missing session association must be visible as a gap without blocking usable Home, inventing a session or labeling a scored observation. Do not implement scoring.

## Checks

Use a dependency-free JVM checks entry point with synthetic targets, fake request outcomes and a recording sink. Run independently with the cached JDK and Kotlin compiler if Gradle does not discover it. Check order, exact call and pair counts, preserved IDs and target, separate rapid activations, null association, missing service, denied and stale target failures, subsequent recovery and no unsolicited emissions. Inspect the Android mapping, exception coverage and main-thread cost. Report exact reproducible commands and which checks were synthetic. No device execution.

## Blocked follow-up · do not perform now

Agent 3 is reserved for final Activity wiring after Codex integrates and checks Agents 1–3. Wait for a revised task with the exact integrated baseline and renewed dispatch. Planned follow-up ownership is `app/src/main/java/com/reflect/launcher/HomeActivity.kt`, `app/src/main/java/com/reflect/launcher/ProbeScreen.kt` (retire after recovery parity), `app/src/main/AndroidManifest.xml` (launcher label only), `app/build.gradle.kts` (Build 002 version only) and this task record. These extra paths are forbidden in wave 1.

The later wiring will create one screen and AppLaunch per Activity, call show on creation, refresh on resume, close on destroy, and forward only the explicit row callback to select with `probe.currentSessionId` sampled at click. Preserve all raw callbacks, dynamic receiver, Back, singleTask Home and recovery. No other build, permission or dependency changes. Integrated build, lint, tests, manifest and wiring checks must precede independent review.

## Limits and handoff

Build 002 only. No device access, raw data, personal logs, screenshots, private content, network, new permissions, broad visibility, telemetry, persistent or scheduled work, dependencies, usage access, storage, historical catalogue, export, model inference, adaptive features, experiment collection or later scaffolding. No production code in docs. Stop and report any contract conflict, missing path or needed amendment before expanding scope.

Use the existing offline toolchain. Set `export CACHE="$HOME/.cache/reflect-build001"` then `export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"`. Run `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Inspect warnings and distinguish compilation, NO-SOURCE or zero discovered tests from executed checks. Use only ignored build output for temporary local checks. No wrapper, build or dependency edits in this wave.

Before each local commit stage only assigned files, inspect `git diff --cached --name-only` and `git diff --cached` including notes for privacy and scope, and run `git diff --cached --check`. Commit the implementation and checks first. Separately commit progress here with the first commit ID, baseline, changes, exact commands and actual outcomes, unrun checks, assumptions, blockers and handoff notes. Mark at most ready for integration. Return both hashes, branch, base, changed paths, evidence summary and final `git status --short --branch`. Report failed or blocked work honestly. Leave the worktree intact. No merging, pushing, integration edits, verifier claims or stage changes.

## Progress

- Status: **ready for integration** (wave 1 only; wave 2 remains blocked).
- Branch: `reflect/build002/agent3`
- Starting/base commit: `b82b9021b19cef07cfba856c8c5e9cad0620a5bf`
- Implementation commit: `6d7c547b13d67e3bf4b2234a95108575835ca0eb`
- Handoff commit: this separate commit recording progress (not self-referenced).

### Changes
- Added `app/src/main/java/com/reflect/launcher/Selection.kt` (pure Kotlin, no Android imports): fixed failure categories (`targetNotFound`, `accessDenied`, `invalidTarget`, `serviceUnavailable`, `requestFailed`), `LaunchRequestResult` (`Requested` vs `Failed`), `LaunchTarget`, `SelectionRecord` formatter, `SelectionClock`, `SelectionDispatcher`, and `sanitizeLogToken`. Emits one `appTap` before invoking the launch request and exactly one paired `launchResult` after return or caught `RuntimeException`, with no retries, timers, deduplication or assumptions about rendered Activities.
- Added `app/src/main/java/com/reflect/launcher/AppLaunch.kt`: `internal class AppLaunch(activity: Activity)` holding only a `WeakReference<Activity>` with main-thread `fun select(component: ComponentName, user: UserHandle, sessionId: Long?)`. Reads `UserManager.getSerialNumberForUser(user)` (negative or unavailable mapped to `unknown`), forwards the exact `ComponentName` and `UserHandle` to `LauncherApps.startMainActivity(component, user, null, null)`, logs INFO `ReflectHome` records, and shows a short non-blocking `Toast` on failure without crashing Home or blocking recovery. Uses a process-wide `AtomicLong` counter (`lastSelectionId`) so IDs do not collide across Activity recreations within one process.
- Added `app/src/test/java/com/reflect/launcher/SelectionChecks.kt`: dependency-free JVM checks (`runSelectionChecks()` / `main()`) covering ordering, exact call and pair counts, target/ID preservation, no unsolicited emissions, separate rapid activations, process-wide ID uniqueness across recreated dispatchers, `null` and `0` `sessionId`, `userSerial` (`0`, positive, `null`, negative), all five failure categories without retry, exception-message suppression, recovery after failures, token sanitization, and missing-outcome fallback.

### Diagnostic fields and failure behavior
- Tag/level: `ReflectHome` at INFO.
- `appTap` fields: `wallMs`, `elapsedRealtimeMs`, `pid`, `selectionId`, `sessionId` (original `Long` or `unknown`), `event=appTap`, `component` (sanitized `ComponentName.flattenToString()`), `userSerial` (non-negative `UserManager` serial or `unknown`).
- `launchResult` fields: `wallMs`, `elapsedRealtimeMs`, `pid`, `selectionId`, `sessionId` (same as tap), `event=launchResult`, and either `result=requested` or `result=failed failureCategory=<category>`.
- No labels, unrelated inventory, intent extras, exception messages or private content are logged. `selectionId` is process-local (restarts at 1 after process restart) and `userSerial` is a local profile serial (not a durable cross-device identity). `result=requested` indicates normal API return only, not proof that an external Activity rendered.
- Android exception mapping: `ActivityNotFoundException` -> `targetNotFound`; `SecurityException` -> `accessDenied`; `IllegalArgumentException` -> `invalidTarget`; null `LauncherApps`, missing/finishing/destroyed `Activity`, or `IllegalStateException` -> `serviceUnavailable`; any other `RuntimeException` -> `requestFailed`. Failed requests remain separate intent evidence; no intent fallback or retry occurs.
- Main-thread cost: one `UserManager.getSerialNumberForUser`, one `LauncherApps.startMainActivity`, two `Log.i` calls, and a `Toast` only on failure; no disk I/O, icon work, package scanning or background work.

### Commands and actual results
- Environment: `export CACHE="$HOME/.cache/reflect-build001"`, `export JAVA_HOME="$CACHE/jdk"`, `export ANDROID_HOME="$CACHE/sdk"`, `export GRADLE_USER_HOME="$CACHE/gradle-home"`.
- `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` -> exit 0 (`BUILD SUCCESSFUL in 2m 8s`, 49 actionable tasks: 49 executed). Note: platform-tools warning from cached SDK; deprecation warning from Gradle 8.9. `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:assembleDebug`, and `:app:lintDebug` all succeeded. `:app:testDebugUnitTest` ran with no XML test reports (no JUnit dependency, so zero JUnit tests were discovered).
- `app/build/reports/lint-results-debug.txt`: 0 errors, 6 warnings — all pre-existing in `AndroidManifest.xml` (`UnusedAttribute`, `DataExtractionRules`, `MissingApplicationIcon`) and `ProbeScreen.kt` (3 `SetTextI18n`). Zero warnings in `AppLaunch.kt`, `Selection.kt`, or `SelectionChecks.kt`.
- Executed synthetic JVM checks (Gradle-compiled classes): `java -cp app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:<kotlin-stdlib-2.0.21.jar> com.reflect.launcher.SelectionChecksKt` -> exit 0, `SelectionChecks: PASS (10 checks)`.
- Standalone pure-Kotlin compile and run (no `android.jar` on classpath) using cached `kotlin-compiler-embeddable-2.0.21.jar` (`org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -cp <kotlin-stdlib-2.0.21.jar> -d app/build/tmp/selection-checks-standalone app/src/main/java/com/reflect/launcher/Selection.kt app/src/test/java/com/reflect/launcher/SelectionChecks.kt`) followed by `java -cp app/build/tmp/selection-checks-standalone:<kotlin-stdlib-2.0.21.jar> com.reflect.launcher.SelectionChecksKt` -> exit 0, `SelectionChecks: PASS (10 checks)`.

### Unrun checks, limitations, and blockers
- Synthetic JVM checks cover `Selection.kt` only; `AppLaunch.kt` Android framework interactions (`LauncherApps.startMainActivity`, `UserManager.getSerialNumberForUser`, `Toast`, `Log.i`, `WeakReference` teardown) were compiled and linted against SDK 35 (`minSdk=30`), not exercised via Robolectric, emulator or physical device.
- No C12/device execution, no Logcat capture, no end-to-end verification with Agents 1 and 2, and no scoring/collection.
- Blocked: wave 2 Activity wiring (`HomeActivity.kt`, `ProbeScreen.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`) was NOT performed and remains blocked pending wave 1 integration and renewed dispatch.
- Shared control files, other worker task records, wrapper, build config and manifest were left untouched.

### Codex integration and wiring

Integrated the worker's wave 1 launch contribution unchanged. The owner then assigned completion to Codex, superseding the blocked follow-up above. On main Codex connected the explicit list callback to AppLaunch with the session ID read at activation, added show, refresh, pause and close calls, and retired the old probe screen after comparing both recovery routes, fallback, failure feedback, guidance and insets. Back and raw lifecycle diagnostics remain intact. Build identification is REFLECT Bare Launcher, version 002, code 2. See docs/STATE.md for evidence and remaining independent and physical verification.
