# Build 002 · Agent 2 · Alphabetical launcher and recovery UI

## Assignment

- Status at dispatch is assigned for wave 1. The owner dispatches manually.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build002-agent2` on `reflect/build002/agent2`.
- Prerequisite is accepted Build 001 with authorization at `9a69a85` and owner rules at `b365f8297154d9966b5e41a658645883fe3156b9`. Base is the single direct child of that rules commit adding these four contracts on main. Match initial HEAD to the full dispatch SHA, check branch and clean status and record that SHA before edits. No other wave 1 contribution is required.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` §§1–4 and relevant parts of §§7–8, `docs/context.md` and this contract. Use only the recorded C12 summary and synthetic cases. The archived procedure in `docs/build001/agent3/TASK.md` is reference only.
- Write only the following repository paths in your worktree. All other paths, including shared controls, other tasks and other branches, are read-only.

- `app/src/main/java/com/reflect/launcher/LauncherScreen.kt`
- `docs/build002/agent2/TASK.md` (progress below)

## Objective and interfaces

Build the native, fixed alphabetical launcher screen and its live list of launchable entries. Use package `com.reflect.launcher`. Provide `internal class LauncherScreen(activity: Activity, onSelection: (ComponentName, UserHandle) -> Unit)` with main-thread methods `show()` to install content once, `refresh()` to request the current list on foreground resume and `close()` to release resources on destruction. Show recovery immediately even before refresh. Make repeated refresh safe and ignore obsolete results. Agent 3 will wire these calls in a later wave. Keep the existing ProbeScreen and HomeActivity compiling and untouched now. Reuse the recovery behavior from ProbeScreen as a reference. Its obsolete file is scheduled for removal only when the new UI is wired.

- Use LauncherApps.getActivityList for the current launchable list with only platform-permitted visibility. Report limitations for inaccessible profiles, missing labels, failures and Android 11 visibility. Preserve the exact ComponentName and UserHandle for each row through sorting and activation. Keep distinct entries distinguishable even for duplicate labels. Sort consistently by case-insensitive label, then package, component and a deterministic profile tie-break if needed. Document display choices without freezing a historical identity scheme.
- Use a scrollable, legible text list with no recommendations, ranking by behavior, search, highlighting or icon pipeline. Deliver exactly one main-thread callback per explicit row activation with the bound pair. No callbacks on bind, refresh, scroll, Home, recovery controls or stale UI. Do not launch list targets, log inventory, infer sessions or request access.
- Preserve both default-Home and system Settings routes, fallback and errors, supervised-use guidance, system insets, landscape and large text usability. Keep controls available in loading, empty and error states. Leave Back to the Activity. Keep slow enumeration and label loading off the UI thread, limited to the live screen and foreground demand. No polling, scheduled jobs, persistent work or unbounded work queues. Flag any need for additional access before changes.

## Checks

Compile the standalone screen against the existing app. Trace binding to callback and review fresh, stale, empty, unavailable and error paths, recovery and lifecycle cleanup. Exercise mixed case, duplicate names across packages, components and accessible profiles, and reordered inputs with synthetic examples. Record expected versus actual order and distinguish manual inspection from executed tests. Do not attach temporary Activity wiring. The baseline APK still shows the probe until the later wiring wave. Physical scrolling, Settings, visibility and launch behavior remain pending.

## Limits and handoff

Build 002 only. No device access, raw data, personal logs, screenshots, private content, network, new permissions, broad visibility, telemetry, persistent or scheduled work, dependencies, usage access, storage, historical catalogue, export, model inference, adaptive features, experiment collection or later scaffolding. No production code in docs. Stop and report any contract conflict, missing path or needed amendment before expanding scope.

Use the existing offline toolchain. Set `export CACHE="$HOME/.cache/reflect-build001"` then `export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"`. Run `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Inspect warnings and distinguish compilation, NO-SOURCE or zero discovered tests from executed checks. Use only ignored build output for temporary local checks. No wrapper, build or dependency edits in this wave.

Before each local commit stage only assigned files, inspect `git diff --cached --name-only` and `git diff --cached` including notes for privacy and scope, and run `git diff --cached --check`. Commit the implementation and checks first. Separately commit progress here with the first commit ID, baseline, changes, exact commands and actual outcomes, unrun checks, assumptions, blockers and handoff notes. Mark at most ready for integration. Return both hashes, branch, base, changed paths, evidence summary and final `git status --short --branch`. Report failed or blocked work honestly. Leave the worktree intact. No merging, pushing, integration edits, verifier claims or stage changes.

## Progress

Assigned. No worker results recorded.
