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

Assigned. No worker results recorded.
