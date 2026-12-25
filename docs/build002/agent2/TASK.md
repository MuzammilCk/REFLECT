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

Status: **ready for integration**.

- Baseline: branch `reflect/build002/agent2`, worktree `/home/muzammilck/Projects/reflect-worktrees/build002-agent2`, starting HEAD `b82b9021b19cef07cfba856c8c5e9cad0620a5bf`. Working tree and Git status were clean before edits.
- Implementation commit: `34da27ab4a46f6e8541089ac9dc86977842fb41a`.
- Changed file: `app/src/main/java/com/reflect/launcher/LauncherScreen.kt` (new). No other tracked path changed. `HomeActivity.kt`, `ProbeScreen.kt`, `ProbeLog.kt`, the manifest and Gradle files are unchanged.

### Changes

- Added `internal class LauncherScreen(activity: Activity, onSelection: (ComponentName, UserHandle) -> Unit)` with main-thread `show()`, `refresh()` and `close()`.
- `show()` installs the scrollable native view once. Recovery guidance and both Settings controls are present immediately, before any refresh. `refresh()` is safe to repeat and coalesces to at most one pending background request; obsolete results are ignored by generation. `close()` marks the screen closed, removes handler callbacks, clears row listeners and releases list view references.
- Discovery uses `LauncherApps.getActivityList(null, profile)` for returned profiles. Profiles are read on a background thread. Enumeration and label loading run on one daemon worker thread created only by `refresh()`, with bounded coalescing and no polling, callback registration or scheduled work. The worker exits when idle or closed. No extra permissions, package visibility, launch call, logging, session logic or Activity wiring were added.
- Each row button captures the exact `ComponentName` and `UserHandle` from `LauncherActivityInfo` and delivers one callback only on explicit row activation. Old row listeners are cleared before rows are replaced. No callback occurs on bind, refresh, scroll, Home or recovery controls.
- Recovery preserves both routes from `ProbeScreen`: `ACTION_HOME_SETTINGS` with fallback to `ACTION_SETTINGS`, a separate `ACTION_SETTINGS` control, the unavailable-settings toast, supervised-use guidance, the same inset handling and the same verified ADB recovery instruction.
- Error and limitation handling: unavailable `LauncherApps`, profile listing failure or empty profile report, per-profile `getActivityList` failure, unreadable components, missing or blank labels and all-profile failure are handled without crashing. The status view and limitation view show loading, empty, error and limitation text; recovery controls remain available. A static note reports the Android 11+ visibility limitation.

### Sorting and profile handling decisions

- Sort key order: case-insensitive label using `lowercase(Locale.ROOT)`, then package name, then component class name, then profile serial number, then `UserHandle.hashCode()`. This is deterministic and locale-independent.
- Missing or blank labels use the package name as display and sort label and count as a limitation.
- Profile display label uses `UserManager.getSerialNumberForUser`: `Profile <serial>` when available, otherwise `Profile <handle hash>`. The exact `UserHandle` is preserved on every row for selection; display/sort values are derived only for UI ordering and disambiguation. No historical identity scheme is frozen.
- Unique labels show the label only. Labels that collide case-insensitively within the current list, and rows with missing labels, show a second line with `package/class` and the profile label so distinct entries stay distinguishable.

### Commands and actual results

- `export CACHE="$HOME/.cache/reflect-build001"; export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"; ./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`
  - Result: `BUILD SUCCESSFUL in 51s`, `46 actionable tasks: 46 executed`.
  - `:app:assembleDebug` executed and produced `app/build/outputs/apk/debug/app-debug.apk`. The unwired APK still shows the original probe until the later wiring wave.
  - `:app:testDebugUnitTest` was `NO-SOURCE`; no unit test sources exist and no test files were added.
  - `:app:lintDebug` passed with `0 errors, 14 warnings`. New `LauncherScreen.kt` warnings: 8 `SetTextI18n` hardcoded-string warnings (no string resource file is in this slice's write scope). Remaining warnings are pre-existing manifest warnings (`UnusedAttribute`, `DataExtractionRules`, `MissingApplicationIcon`) and 3 `SetTextI18n` warnings in `ProbeScreen.kt`.
- Synthetic executed check of the compiled helpers (temporary ignored file `app/build/tmp/agent2-check/Check.java`, compiled and run against `app/build/tmp/kotlin-classes/debug`, Kotlin stdlib 2.0.21 and `android.jar`):
  - Expected order: `alpha|com.example.a|com.example.a.Alpha|0|0`, `alpha|com.example.a|com.example.a.Alpha|0|2`, `alpha|com.example.a|com.example.a.Alpha|0|5`, `alpha|com.example.a|com.example.a.Alpha|10|10`, `alpha|com.example.a|com.example.a.Zed|0|0`, `Alpha|com.example.m|com.example.m.Main|0|0`, `Beta|com.example.a0|com.example.a0.Main|0|0`, `beta|com.example.b|com.example.b.Main|0|0`, `Zeta|com.example.z|com.example.z.Main|0|0`.
  - Actual: `ORDER_OK` for forward, reversed and rotated inputs, then the same nine keys in that exact order; `DUPLICATES_OK [maps]`; `UNIQUE_ROW_OK Camera`; `DUPLICATE_ROW_OK`; `MISSING_LABEL_ROW_OK`; `ALL_SYNTHETIC_CHECKS_PASSED`. Exit code 0.
  - Covers mixed-case labels, duplicate labels across packages and case variants, same-package different components, profiles with different serials and hash tie-break, reordered inputs, unique and duplicate row text, and missing-label row text.
- Static source grep for `startMainActivity`, `Log.`, `registerCallback`, `ProbeLog`, `onBackPressed`, `setOnKeyListener` and `onNewIntent` in `LauncherScreen.kt`: no matches.

### Source-inspection review (not executed on a device)

- Selection binding: each row button's click listener closes over the row's copied `component` and `user` values from its immutable `Entry`. `bindRows()` only attaches listeners. `render()` removes old listeners and views before binding new rows. `close()` sets `closed`, removes handler callbacks and clears listeners. No row activation callback is issued by loading, refresh, scroll, recovery or stale-result paths.
- Fresh/stale paths: a result is applied only when its generation equals the latest request and the screen is not closed. Repeated refresh calls overwrite the single pending generation, so an obsolete load is skipped or discarded. A second refresh while a load is running schedules one more load for the latest generation.
- Empty/unavailable/error paths: null `LauncherApps` returns the error status; failed `getProfiles()` or empty profiles fall back to the current user with a limitation; a failed profile adds a limitation and continues when other profiles succeed; all profiles failing returns the error status; empty successful enumeration shows the empty status; missing labels, skipped components and label exceptions are counted and exposed as limitations.
- Lifecycle cleanup: `show()` is idempotent; `refresh()` before or after `show()` is safe; results arriving before `show()` are stored and rendered by `show()`; `close()` is idempotent and ignores later `show()`/`refresh()`. An in-flight enumeration finishes on its daemon thread but its result is discarded and the thread exits without further work. No polling, scheduled work or callback registration.
- UI review by inspection only: vertical `ScrollView` with `isFillViewport`, panel padding, SP text sizes, multiline left-aligned buttons with match-parent width and wrap content, same system-bar/display-cutout insets listener as `ProbeScreen`. Landscape, large text and scrolling were not viewed on a device.

### Unrun checks, limitations and blockers

- No device or emulator was available. Physical scrolling, insets, landscape and large-text rendering, Settings route behavior, error/limitation display on the C12 and discovery completeness are pending.
- Application launch behavior, Home session detection, tap logging and Activity wiring are out of this slice and remain unimplemented by contract. The later wave still needs to wire `show()`, `refresh()` and `close()` and handle Back.
- Android 11+ package visibility is not granted or declared; the manifest is unchanged. The list may omit apps REFLECT cannot see until a later owner-approved change. The UI states this limitation.
- Unit tests were not added (`NO-SOURCE`); only the pure compiled helpers received the synthetic JVM check above. Binding, stale-result, error, recovery and lifecycle paths were verified by source inspection and compilation.
- Blockers: none. No contract conflict found.

### Handoff notes

- Implementation and this task record are committed separately on `reflect/build002/agent2`. Worktree is left intact; no merge, push, deletion, integration edit or stage advancement was performed.
- Ready for integration only. Expected integration order is Agent 1 -> Agent 2 -> Agent 3 -> Agent 4 per `STATE.md`.

### Codex integration correction after review

Integrated with the owner's requested stale-row fix on main. Each foreground load and its row listeners share a validity flag. Refresh, pause and close invalidate the previous load and disable old app buttons. Recovery controls remain independent. The new pause hook must be called from HomeActivity.onPause. The added LauncherScreenChecks.kt exercises delayed deliveries, invalidated clicks, the latest click, closure, sorting and display helpers on the JVM. Android rendering, foreground lifecycle and large-list performance remain C12 checks.
