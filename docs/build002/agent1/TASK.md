# Build 002 · Agent 1 · Home opportunities and probe signals

## Assignment

- Status at dispatch is assigned for wave 1. The owner dispatches manually.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build002-agent1` on `reflect/build002/agent1`.
- Prerequisite is accepted Build 001 with authorization at `9a69a85` and owner rules at `b365f8297154d9966b5e41a658645883fe3156b9`. Base is the single direct child of that rules commit adding these four contracts on main. Match initial HEAD to the full dispatch SHA, check branch and clean status and record that SHA before edits. No other wave 1 contribution is required.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` §§1–4 and relevant parts of §§7–8, `docs/context.md` and this contract. Use only the recorded C12 summary and synthetic cases. The archived procedure in `docs/build001/agent3/TASK.md` is reference only.
- Write only the following repository paths in your worktree. All other paths, including shared controls, other tasks and other branches, are read-only.

- `app/src/main/java/com/reflect/launcher/HomeSession.kt`
- `app/src/main/java/com/reflect/launcher/ProbeLog.kt`
- `app/src/test/java/com/reflect/launcher/HomeSessionChecks.kt`
- `docs/build002/agent1/TASK.md` (progress below)

## Objective and interfaces

Implement the in-memory Home session state machine and feed it from the existing probe in package `com.reflect.launcher`. Preserve the current `HomeActivity.kt` contract and all nine callbacks, receiver actions, sampling, raw ReflectHome diagnostics, Back and cleanup behavior. Keep the existing ProbeLog constructor and methods callable unchanged. Use one observation per event for raw logging and state decisions. Do not parse Logcat. Keep transition logic in HomeSession.kt testable on the JVM without Android.

Expose a read-only `ProbeLog.currentSessionId: Long?` on the main thread for the later Activity wiring. Return the current eligible opportunity ID or null if no safe association exists. IDs must be distinct within a process, stable through same-opportunity recreation and never evidence of continuity across process loss. No Activity references retained across instances. No tap or launch dependencies. Agent 3 reads the ID synchronously at click in a later wave.

Emit local INFO diagnostics under ReflectHome with `event=homeEntry` and `event=homeExit`, `sessionId`, `pid`, `wallMs`, `elapsedRealtimeMs` and fixed exit reason for exits. Keep visits with no taps observable. Identify uncertainty and observation gaps separately without fabricating a start, end or selection. These are development diagnostics only.

## Decisions and checks

- Apply §4 and the five recorded C12 observations in STATE. Require visible, interactive, unlocked Home as a new interaction. Timestamp entry at the qualifying Home evidence, never at tap. Lock ends an opportunity, direct unlock to Home begins another, unlock elsewhere does not. Keep repeated Home, callback bursts, scroll, rotation and recreation alone from splitting visits.
- Distinguish actual departure and return from interruptions as far as observations support. Test focus-only loss/regain, focus on either side of pause, overlapping callbacks or stale snapshots, same-process replacement, screen-off before lock flags change, wake while locked, USER_PRESENT alone, unavailable readings and fresh-process gaps. Do not equate any one callback, focus change or sub-second interval to a boundary. Document provisional transition choices, ambiguous Recents/shade and recovery cases for C12 review. Do not invent scenario annotations, time thresholds or frozen semantics.
- Provide repeatable synthetic JVM checks with explicit expected transitions, IDs, timestamps, no-selection exits and missing/unknown state. Check receiver lifecycle and API 30/35 compatibility by inspection and compilation. Use a dependency-free callable checks entry point in the named test file, run it independently with the cached JDK and Kotlin compiler if Gradle does not discover it, and record the reproducible command. No claim of OEM behavior. Deliver source and checks in their assigned paths and summarize the transition rationale below.

## Limits and handoff

Build 002 only. No device access, raw data, personal logs, screenshots, private content, network, new permissions, broad visibility, telemetry, persistent or scheduled work, dependencies, usage access, storage, historical catalogue, export, model inference, adaptive features, experiment collection or later scaffolding. No production code in docs. Stop and report any contract conflict, missing path or needed amendment before expanding scope.

Use the existing offline toolchain. Set `export CACHE="$HOME/.cache/reflect-build001"` then `export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"`. Run `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Inspect warnings and distinguish compilation, NO-SOURCE or zero discovered tests from executed checks. Use only ignored build output for temporary local checks. No wrapper, build or dependency edits in this wave.

Before each local commit stage only assigned files, inspect `git diff --cached --name-only` and `git diff --cached` including notes for privacy and scope, and run `git diff --cached --check`. Commit the implementation and checks first. Separately commit progress here with the first commit ID, baseline, changes, exact commands and actual outcomes, unrun checks, assumptions, blockers and handoff notes. Mark at most ready for integration. Return both hashes, branch, base, changed paths, evidence summary and final `git status --short --branch`. Report failed or blocked work honestly. Leave the worktree intact. No merging, pushing, integration edits, verifier claims or stage changes.

## Progress

Assigned. No worker results recorded.
