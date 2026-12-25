# Build 002 · Agent 4 · Independent acceptance tests and C12 recovery

## Assignment

- Status at dispatch is assigned for wave 1. The owner dispatches manually.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build002-agent4` on `reflect/build002/agent4`.
- Prerequisite is accepted Build 001 with authorization at `9a69a85` and owner rules at `b365f8297154d9966b5e41a658645883fe3156b9`. Base is the single direct child of that rules commit adding these four contracts on main. Match initial HEAD to the full dispatch SHA, check branch and clean status and record that SHA before edits. No other wave 1 contribution is required.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` §§1–4 and relevant parts of §§7–8, `docs/context.md` and this contract. Use only the recorded C12 summary and synthetic cases. The archived procedure in `docs/build001/agent3/TASK.md` is reference only.
- Write only the following repository paths in your worktree. All other paths, including shared controls, other tasks and other branches, are read-only.

- `docs/build002/agent4/TASK.md` (test procedure and progress below)

## Objective and interfaces

Independently design reproducible acceptance tests for the owner and review the three contracts for missing cases or incompatible assumptions. This assignment is procedure and test design only. The fresh verifier will review the actual candidate later. Read the three sibling contracts, the existing probe and archived safety procedure without changing them. Put the owner procedure, synthetic cases and traceability matrix in this task only. No test programs, separate files, raw traces or device execution.

## Deliverables and checks

- Map §3 Build 002, §4 and the relevant §8 checks to specific steps, expected observations, failure conditions and inconclusive outcomes. Distinguish frozen expectations from unresolved C12 behavior. Compare the planned LauncherScreen callback, ProbeLog.currentSessionId, AppLaunch.select and diagnostic fields across the three contracts. Report inconsistencies for Codex to resolve. No edits to other assignments.
- Supply independently reasoned synthetic event sequences and expected counts or invariants for Home entries and exits, IDs, entry versus tap times, tap/result pairs, unsuccessful requests and gaps. Cover the five STATE observations, repeated Home and scroll, departure and return, no selection, lock, unlock Home versus elsewhere, recreation, interrupted Home, varying callback orders, unknown state and lost process continuity. Include negative cases and identify which cannot be decided by prior evidence.
- Provide supervised C12 tests for alphabetic stability, duplicates, profiles if available, empty/error or synthetic substitutes, refresh, usable recovery, Back, layout, repeated taps, correct chosen target, failure then retry, Recents, shade, notifications, direct switches and recovery actions. Distinguish request success from visible launch. Include safe alternatives or pending cases when forcing failures would be destructive. Do not prescribe changing personal apps or collecting private content.
- Include exact owner-only commands for identifying the authorized device and current stock Home, checking the reviewed APK and safe install/update from Build 001, proving external ADB Home settings and Settings fallback before switching, filtered local diagnostics outside Git, stopping on trouble, restoring and verifying stock Home after each session, then confirming REFLECT shutdown. Never force-stop the active Home. Include navigation/OS/RAM notes, log gaps, privacy and minimal non-sensitive reporting. No reboot stress campaign, collector or collection.
- Review coverage and safety order, syntax-check the proposed shell blocks with `bash -n` without executing them, and document actual results. Report any contract or evidence gaps with task/section, consequence and test case. Leave each physical result pending. A complete procedure is the deliverable, never a pass claim.

## Limits and handoff

Build 002 only. No device access, raw data, personal logs, screenshots, private content, network, new permissions, broad visibility, telemetry, persistent or scheduled work, dependencies, usage access, storage, historical catalogue, export, model inference, adaptive features, experiment collection or later scaffolding. No production code in docs. Stop and report any contract conflict, missing path or needed amendment before expanding scope.

Before each local commit stage only assigned files, inspect `git diff --cached --name-only` and `git diff --cached` including notes for privacy and scope, and run `git diff --cached --check`. Commit the procedure and test matrix first. Separately commit progress here with the first commit ID, baseline, changes, exact commands and actual outcomes, unrun checks, assumptions, blockers and handoff notes. Mark at most ready for integration. Return both hashes, branch, base, changed paths, evidence summary and final `git status --short --branch`. Report failed or blocked work honestly. Leave the worktree intact. No merging, pushing, integration edits, verifier claims or stage changes.

## Test procedure and matrix

> **Status:** Design and procedure prepared by Agent 4 (wave 1). **All physical-device checks, integrated checks, and candidate verification are PENDING.** This document contains test design and owner instructions only — it is **not** a candidate verification report and makes no pass claims. No production code, test programs, executed device commands, or raw traces are included.

---

### 1. Scope and status labels

| Tag | Meaning |
|---|---|
| **FROZEN** | Fixed requirement from `docs/spec.md` (Revision 5 + owner amendments). Do not alter without owner approval. |
| **PROVISIONAL** | Build 002 implementation choice permitted by wave 1 contracts; subject to C12 trace review before Build 003. |
| **UNRESOLVED-C12** | Behavior that cannot be decided from the Build 001 evidence summary alone; requires supervised Build 002 C12 trace review. |
| **DEFERRED** | Requirement belonging to Build 003+, Build 004, Experiment 001, or REFLECT Lab; out of scope for Build 002. |

---

### 2. Requirements-to-test coverage matrix

#### 2.1 `spec.md` §3 — Build 002 deliverables

| Req ID | Requirement summary | Classification | Linked checks | Expected observation | Failure condition | Inconclusive condition |
|---|---|---|---|---|---|---|
| S3-01 | Fixed alphabetical app list (no ranking, highlighting, predictions, or adaptive search) | FROZEN | `SYN-A01..A05`, `C12-01..04` | Launchable entries sorted consistently by case-insensitive label, then package, component, and deterministic profile tie-break. Order unchanged by taps or restarts. | Order shifts after launching apps; search bar, recommendations, or highlighting appear; rows missing distinct labels/identifiers needed to tell duplicates apart. | Only 0–1 distinct duplicate-label pairs or no secondary profile exist on C12 (mark duplicate/profile sub-cases N/A or synthetic-only). |
| S3-02 | `LauncherApps.startMainActivity` launch call with exact bound `(ComponentName, UserHandle)` | FROZEN | `SYN-S01..S06`, `C12-07..09` | Tapping a row calls `startMainActivity` once with that row's exact bound component and user handle. No fallback `Intent` launch. | Wrong app requested; zero or >1 launch calls per tap; fallback `Intent` used; crash on launch. | `startMainActivity` returns normally (`result=requested`) without visually opening an Activity (e.g., quiet/locked profile or OEM block) — request success ≠ render proof. |
| S3-03 | Confirmed tap logging (`appTap` + paired `launchResult`, request success separated from failure) | FROZEN | `SYN-S01..S07`, `SYN-N01..N06`, `C12-07..10`, `C12-14..17` | Every explicit row tap emits `appTap` before `launchResult`, sharing process-unique `selectionId`, original `sessionId` (or `unknown`), `pid`, `wallMs`, `elapsedRealtimeMs`. | Missing `appTap` or `launchResult`; wrong order; mismatched IDs; duplicate emission for one tap; tap logged on recovery/Recents/notification/direct switch; failure reported as `requested`. | Logcat buffer drops/truncates a line leaving an unpaired event (mark segment inconclusive and re-run). |
| S3-04 | Home session state machine informed by Build 001 C12 observations | PROVISIONAL / UNRESOLVED-C12 | `SYN-01..16`, `C12-10..20` | Emits `homeEntry` / `homeExit` under `ReflectHome` with `sessionId`, `pid`, `wallMs`, `elapsedRealtimeMs`, fixed exit reason; exposes `ProbeLog.currentSessionId: Long?`. Does not parse Logcat. | Hardcodes single-callback boundary, sub-second threshold, or `USER_PRESENT`-only entry; splits session on repeated Home/focus flicker/recreation alone; fabricates session continuity across PID change; leaks Activity reference. | Ambiguous Recents/shade interruptions, brief power-button off without lock, or `onDestroy` without `isChangingConfigurations` — flag for owner C12 review. |
| S3-05 | Gate: owner verifies selection and session behavior on C12 before Build 003 | FROZEN | `C12-01..20`, §6 | All required supervised scenarios executed/annotated with non-sensitive report; stock Home restored and shutdown verified; owner explicitly approves next stage. | Unreviewed APK installed; stock Home not verified/restored; collection started or Build 003 begun without approval. | Any unrun/unannotated scenario or missing navigation/RAM/recovery metadata (remains pending). |

#### 2.2 `spec.md` §4 — Observation and scoring semantics (Build 002 applicability)

| Req ID | Requirement summary | Classification | Linked checks | Expected observation | Failure condition | Inconclusive condition |
|---|---|---|---|---|---|---|
| S4-01 | Opportunity starts when REFLECT is visible, interactive, unlocked as a new interaction | FROZEN | `SYN-01`, `SYN-07`, `SYN-08`, `SYN-15`, `C12-10`, `C12-12` | `homeEntry` emitted only once qualifying state holds. Unknown readings do not fabricate entry. | `homeEntry` emitted while `keyguardLocked=true`, `deviceLocked=true`, `interactive=false`, or `unknown`. | Delayed OEM flag update (see Build 001 obs #4) makes lock state briefly inconsistent; annotate raw sequence. |
| S4-02 | Entry timestamp is Home entry time, **not** tap time | FROZEN | `SYN-S01`, `C12-07` | `homeEntry.elapsedRealtimeMs <= appTap.elapsedRealtimeMs` (and `wallMs` correspondingly unless wall clock adjusted). `homeEntry` is emitted when Home opens, before any tap. | `homeEntry` created by the tap or recorded after it. Equal millisecond readings are valid if event order and independent Home evidence establish entry first. | Wall-clock adjustment distorts `wallMs`; use `elapsedRealtimeMs` within one boot/process. |
| S4-03 | Unlock directly into Home creates new opportunity; lock ends old one; unlock elsewhere is not Home entry | FROZEN | `SYN-06..09`, `C12-12` | Lock closes active session `S1`; unlock into Home opens `S2 != S1`; unlock into Settings emits no `homeEntry`. | Session `S1` survives lock/unlock; `SCREEN_ON` while locked opens `S2`; `USER_PRESENT` alone while Home is stopped opens `S2`. | Screen-off bounce with no lock (brief toggle without `keyguardLocked` or `USER_PRESENT`) — mark inconclusive and record flags. |
| S4-04 | Repeated Home, scroll, rotation, and Activity recreation alone do not create new opportunities | FROZEN | `SYN-02`, `SYN-03`, `SYN-12`, `C12-05`, `C12-11`, `C12-13` | Same `sessionId` retained (no spurious `homeExit`+`homeEntry`) across repeated Home, scrolling, rotation, and same-process recreation. | New `sessionId` created solely from `onNewIntent`, scroll, rotation, or `onDestroy`/`onCreate` pair in same PID. | OEM destroys Activity without config-change signal; check `instanceId`, `pid`, and `isChangingConfigurations` gap (`CF-01`). |
| S4-05 | Home visits without selections are retained/observable | FROZEN | `SYN-05`, `C12-10` | `homeEntry` and `homeExit` emitted even when zero `appTap` events occur in that session. | Visit suppressed or deleted because no tap occurred. | Process killed while on Home before exit logged — report observation gap honestly. |
| S4-06 | Temporary interruptions (Recents, shade) require C12-trace-derived state machine | UNRESOLVED-C12 | `SYN-10`, `SYN-11`, `SYN-13`, `C12-14`, `C12-15`, `C12-16` | Document provisional handling; preserve raw Build 001 callbacks alongside `homeEntry`/`homeExit` for owner review. | Silent assumption hardcoded without documenting provisional status; raw callbacks altered/suppressed. | Focus/pause ordering varies across navigation modes or Realme UI animations; repeat in both modes. |
| S4-07 | Explicit selections through REFLECT only; Recents, notifications, direct switches are never targets | FROZEN | `SYN-N03`, `C12-14..17` | Zero `appTap`/`launchResult` when opening apps from Recents, notification shade, or direct system switch. | Any `appTap` or `launchResult` emitted without an explicit row tap in REFLECT. | Logcat line from a prior action confused with current action — prevent via timestamps and local notes. |
| S4-08 | Unsuccessful launch requests reported separately; success ≠ proof of external render | FROZEN | `SYN-S04..S06`, `C12-09`, `C12-10` | Failed call logs `result=failed` + fixed category; normal API return logs `result=requested` (never `rendered`/`confirmed`). | Failed call logged as `requested`, retried silently, or swallowed without `launchResult`; UI crashes or blocks recovery. | Non-destructive failure cannot be triggered on C12 (rely on JVM synthetic checks and leave physical trigger pending/safe-alternative). |
| S4-09 | No scoring, model training, usage import, previous-app context, historical catalogue, or CSV export | DEFERRED (Build 003+/Lab) | Static diff review + `C12-02` | None present in Build 002 APK/code/manifest/permissions. | Any usage-access prompt, DB/storage, export, network, background job, or ranking logic present. | N/A |

#### 2.3 Relevant `spec.md` §8 validation checklist items (Build 002 portion)

| §8 item | Build 002 scope | Linked checks | Notes |
|---|---|---|---|
| Home-origin tap logging, no double counts, failure handling; Recents/notifications excluded | In scope (Build 002 live diagnostics; durable counts deferred) | `SYN-S01..S06`, `SYN-N01..N06`, `C12-07..10`, `C12-14..17` | Verifies Logcat events only; persistent database/export checks deferred to Build 003/004. |
| Unlock, repeated Home, rotation, interruption, process recovery semantics on C12 | In scope (provisional state machine + trace review) | `SYN-01..16`, `C12-10..20` | Final freeze of session semantics requires owner review of Build 002 C12 traces. |
| Previous-app exclusions, usage import, historical catalogue, CSV export, replay fixtures, meminfo/batterystats | Out of scope for Build 002 | Deferred | See Build 003/004 gates. |

#### 2.4 Build 001 safety and regression carryover

| Req ID | Check | Linked checks | Notes |
|---|---|---|---|
| B01-01 | All 9 Build 001 raw callbacks and 3 dynamic broadcasts preserved unchanged under `ReflectHome` | `SYN-01..16`, `C12-05`, `C12-10..20` | Existing `ProbeLog` fields must stay intact alongside new events. |
| B01-02 | Recovery parity (both Settings controls, fallback order, failure toast, warning/ADB text, Back, insets, landscape, large text) | `C12-05`, `C12-06`, `CF-11` | Required before retiring `ProbeScreen.kt` in wave 2. |
| B01-03 | Uncorroborated Build 001 evidence: T13 restart (PID change), T14 single reboot (`elapsedRealtimeMs` reset), nav mode, RAM, exact ADB recovery route | `C12-01`, `C12-18`, `C12-19`, `C12-20` | Build 002 procedure records all missing annotations explicitly. |

---

### 3. Shared interface compatibility review and contract findings

#### 3.1 Cross-contract interface matrix

| Surface | Agent 1 (`HomeSession.kt`, `ProbeLog.kt`) | Agent 2 (`LauncherScreen.kt`) | Agent 3 (`AppLaunch.kt`, `Selection.kt`) | Wave 2 wiring (Agent 3, blocked) | Compatibility assessment |
|---|---|---|---|---|---|
| Entry / construction | `ProbeLog(activity: Activity)` (unchanged signature) | `internal class LauncherScreen(activity: Activity, onSelection: (ComponentName, UserHandle) -> Unit)` | `internal class AppLaunch(activity: Activity)` | One `ProbeLog`, `LauncherScreen`, `AppLaunch` per `HomeActivity` | Compatible. Keep all Activity refs confined to instance lifecycle; no cross-instance leaks. |
| Lifecycle hooks | `record(...)`, `register()`, `unregister()` unchanged | `show()` on `onCreate`, `refresh()` on `onResume`, `close()` on `onDestroy` | None; called only on explicit tap | Wire exact lifecycle calls; keep Back and receiver intact | **Watch `CF-01`, `CF-04`**: no `isChangingConfigurations` passed to `record("onDestroy")`; no `onStop`/`onPause` hook on `LauncherScreen` for in-flight refresh cancellation. |
| Selection handoff | Exposes read-only `ProbeLog.currentSessionId: Long?` (main thread) | Invokes `onSelection(component, user)` once per explicit tap (main thread) | `fun select(component: ComponentName, user: UserHandle, sessionId: Long?)` (main thread) | Forward `(c, u) -> appLaunch.select(c, u, probe.currentSessionId)` | Types and threading match cleanly. **Watch `CF-09`**: behavior when tapped during focus flicker or `null` session ID. |
| Diagnostic tag & common fields | `ReflectHome` INFO: `wallMs`, `elapsedRealtimeMs`, `pid`, `sessionId` (plus existing raw fields) | **No Logcat emission** (forbids logging inventory) | `ReflectHome` INFO: `wallMs`, `elapsedRealtimeMs`, `pid`, `selectionId`, `sessionId` (or `unknown`) | N/A | **Watch `CF-02`, `CF-03`, `CF-07`, `CF-08`**: exact key names for exit reason, gaps, failure categories, component/profile, and optional `instanceId`/snapshot fields are unpinned. |
| Launch target & sorting | N/A | `LauncherApps.getActivityList`, case-insensitive label → package → component → profile tie-break | `LauncherApps.startMainActivity(component, user, ...)` | N/A | **Watch `CF-05`, `CF-06`**: no `<queries>` in manifest; sort locale/fallback/profile tie-break unpinned. |
| Manifest & Gradle | Unchanged in wave 1 | Unchanged in wave 1 | Unchanged in wave 1 | Wave 2 edits `android:label` and `versionCode`/`versionName` only | **Watch `CF-10`, `CF-11`**: exact label/version pending; recovery parity required before removing `ProbeScreen.kt`. |

#### 3.2 Contract conflicts, ambiguities, and evidence gaps (for Codex to resolve)

No sibling contracts were modified by Agent 4. Review these items before/during Gate B integration and wave 2 dispatch:

| ID | Severity | Task / section | Conflict, ambiguity, or gap | Consequence | Linked tests | Suggested resolution (orchestrator / owner) |
|---|---|---|---|---|---|---|
| **CF-01** | Medium | Agent 1 (`ProbeLog.kt` / `HomeActivity.kt`) | `HomeActivity.onDestroy()` calls `probe.record("onDestroy")` without passing `isChangingConfigurations` or `isFinishing`, and Agent 1 must keep `HomeActivity.kt` untouched in wave 1. | `HomeSession` cannot reliably distinguish rotation/config-change recreation from Activity finish unless `ProbeLog` inspects `activity.isChangingConfigurations` / `activity.isFinishing` itself when recording `onDestroy`. Pure JVM tests cannot confirm OEM flag values. | `SYN-12`, `C12-13` | Confirm during Gate B whether Agent 1 reads `isChangingConfigurations`/`isFinishing` directly (and preserves existing raw line format) or treats all same-PID destroys provisionally. |
| **CF-02** | Medium | Agent 1 (diagnostics) | Agent 1 specifies `event=homeEntry` and `event=homeExit` with `sessionId`, `pid`, `wallMs`, `elapsedRealtimeMs`, and "fixed exit reason for exits", plus "uncertainty and observation gaps separately", but does not pin exact key names (`reason=` vs `exitReason=`, gap event name) or whether `instanceId` and the 4 snapshot booleans appear on those lines. | Trace parser/owner checklist cannot pre-freeze exact regex/keys until wave 1 lands; missing `instanceId` or snapshot flags would hinder debugging Build 001-style out-of-step callbacks. | `SYN-01..16`, `C12-05` | Record exact emitted key names and sample synthetic lines from Agent 1 at Gate B; verify consistency with verifier checklist before wave 2. |
| **CF-03** | Medium | Agent 3 (diagnostics) | Agent 3 specifies `event=appTap`, `event=launchResult`, `selectionId`, `sessionId` (or `unknown`), `pid`, `wallMs`, `elapsedRealtimeMs`, `result=requested\|failed`, fixed failure category, and "minimal selected component/profile reference on the tap", without pinning: (a) `selectionId` type/initial value (monotonic `Long`/`Int` resetting per process), (b) exact key names for component/profile/category, (c) whether `instanceId` or snapshot flags are logged, (d) whether component is omitted on `launchResult`. | Minor risk of inconsistent log formatting with `ProbeLog` (e.g., `user` vs `profile`, `error=` vs `category=`, opaque `UserHandle.toString()` leaking non-portable text). Dropping `appTap` leaves `launchResult` without target info (acceptable only if pairing is strict). | `SYN-S01..S07`, `C12-07..10` | Record exact Agent 3 key names and failure categories at Gate B; confirm profile reference avoids PII/non-deterministic hash codes and confirm `selectionId` is paired with `pid`. |
| **CF-04** | Medium | Agent 2 (`LauncherScreen`) | Contract defines `show()`, `refresh()`, `close()` (called on `onCreate`, `onResume`, `onDestroy`). No `onPause()`/`onStop()` hook exists, though a `singleTask` Home stays alive across stops. | Background refresh started during a brief `onResume` may finish while Home is stopped (or during rotation). If it mutates views unsafely or fires stale callbacks, it could leak work or corrupt state. | `SYN-N05`, `C12-03`, `C12-13` | Check in Agent 2 diff that late results check lifecycle/generation token and never invoke `onSelection` or leak Activity refs. Decide whether wave 2 needs an explicit pause/cancel signal (do not add without contract update). |
| **CF-05** | High (device risk) | `AndroidManifest.xml`, Agent 2, Wave 2 | `AndroidManifest.xml` has no `<queries>` element, and wave 2 limits manifest edits to `android:label` only. `AGENTS.md` forbids broad package visibility without explicit owner approval. | On Android 11+ (API 30, targetSdk 35), `LauncherApps.getActivityList` is expected to expose launcher apps to the **default Home**, but Realme UI / non-default previews may filter packages unexpectedly. | `C12-01`, `C12-04` | Verify on C12 once REFLECT is set as default Home. If the list is unexpectedly incomplete, stop and request an explicit owner decision before adding `<queries>` or permissions. |
| **CF-06** | Low–Medium | Agent 2 vs `spec.md` §5 | Agent 2 requires "case-insensitive label, then package, component and a deterministic profile tie-break", without pinning: (a) locale (`Locale.ROOT` vs device locale vs `Collator`), (b) fallback when app label is null/blank/whitespace, (c) `ComponentName` string form (`flattenToShortString` vs `className`), (d) deterministic `UserHandle` ordering (note `context.md` warns against storing raw `UserHandle`; `UserManager.getSerialNumberForUser` is platform-provided). | Minor ordering mismatch possible across locales or duplicate/profile entries; must not be confused with the frozen Build 003 identity scheme (still OPEN). | `SYN-A01..A05`, `C12-02`, `C12-03` | Record Agent 2's chosen comparator and profile tie-break in Gate B notes; ensure it is deterministic and documented as display-only. |
| **CF-07** | Low | Agent 1 & Agent 3 | `AppLaunch` logs directly via `Log.i("ReflectHome", ...)` independently of `ProbeLog`. | If `AppLaunch` used a different clock source than `System.currentTimeMillis()` / `SystemClock.elapsedRealtime()`, cross-event ordering against `homeEntry`/`homeExit` could be corrupted. | `SYN-S01`, `C12-07` | Verify at Gate B that Agent 1 and Agent 3 use the exact same wall/monotonic clock calls and `Process.myPid()`. |
| **CF-08** | Low | Agent 2 (errors) | Agent 2 forbids logging app inventory and defines no `ReflectHome` event for `LauncherApps` enumeration failures or inaccessible profiles. | Refresh failures are visible only on screen / via owner manual notes, not in the filtered Logcat file. | `C12-04` | Confirm this is intentional for Build 002 privacy/minimality; document visual error observations in owner `notes.txt`. |
| **CF-09** | Medium | Agent 1 & Agent 3 (`sessionId` timing) | Build 001 C12 obs #2 showed focus loss/regain without pause/stop and out-of-step focus/pause. Contracts do not pin whether `ProbeLog.currentSessionId` stays non-null during transient focus loss or turns `null` until focus returns. | A tap landing during a focus-only flicker or right before `onWindowFocusChanged(true)` could log `sessionId=unknown` (safe gap) or the active `sessionId`. Both are acceptable in Build 002 only if consistent and documented. | `SYN-10`, `SYN-11`, `SYN-S03`, `C12-11` | Verify Agent 1's documented provisional rule matches the synthetic tests and review actual C12 timing during Gate B / owner review. |
| **CF-10** | Low | Wave 2 (`AndroidManifest.xml`, `app/build.gradle.kts`) | Wave 2 notes label/version updates without pinning the exact new `android:label`, `versionCode`, or `versionName`. | Owner recovery/Force Stop instructions must match the **actual** Build 002 APK label (not Build 001's `"REFLECT Home Probe"`). `adb install -r` also requires `versionCode >= 1` and matching signing key. | `C12-01` (Step 2), Step 8 | Codex records exact APK SHA-256, `applicationId`, `versionCode`, `versionName`, and `android:label` when handing off the verified candidate for C12 testing. |
| **CF-11** | Medium | Agent 2 / Wave 2 (`ProbeScreen.kt` retirement) | `ProbeScreen.kt` has exact fallback order (`ACTION_HOME_SETTINGS` → `ACTION_SETTINGS` → Toast), second button (`ACTION_SETTINGS` → Toast), warning text, ADB text, `ScrollView`, and system-bar + display-cutout `WindowInsets`. | Deleting `ProbeScreen.kt` without verifying every element risks losing recovery usability during loading/empty/error/landscape/large-font states. | `C12-05`, `C12-06` | Fresh verifier must check full recovery parity across loading, empty, error, portrait, landscape, and large-text states before approving wave 2. |
| **CF-12** | Low (evidence limit) | `STATE.md` (Build 001 closure) & `spec.md` §4 | Build 001's reviewed Logcat segment had one PID and no elapsed-time reset (T13/T14 uncorroborated), and lacked nav-mode/RAM/exact recovery-route annotations. Also API 30+ `startMainActivity` returns `Unit` (accepted ≠ rendered). | Cannot rely on Build 001 summary to claim restart, reboot, or OEM render guarantees. | `C12-01`, `C12-07`, `C12-18`, `C12-19`, `C12-20` | Collect complete annotations in Build 002 `notes.txt` and keep `requested` strictly distinct from visual render. |

---

### 4. Synthetic lifecycle, session, and selection scenarios

These are **independent paper/reference expectations** for verifying Agent 1, Agent 2, and Agent 3 implementations and guiding C12 trace review. They are **not** executed tests and do not contain application code.

Notation: `P1`/`P2` = PIDs; `I1`/`I2` = Activity `instanceId`s; `S1`/`S2` = `sessionId`s (process-local, distinct within PID); `sel1`/`sel2` = `selectionId`s; `w`/`e` = `wallMs`/`elapsedRealtimeMs`; state tuple `(focus, inter, kgLock, devLock)`. `→` = sequential events in one process unless PID changes.

#### 4.1 Home lifecycle and session scenarios (including all 5 Build 001 C12 observations)

| ID | Scenario & synthetic event sequence | Expected `homeEntry` / `homeExit` & `currentSessionId` | Expected counts & invariants | Decision status / undecidable edge |
|---|---|---|---|---|
| **SYN-01** | **Return Home from another app in <1 s (C12 obs #1):** Active session `S1` exited when user left for Settings. Later in same `P1`, `I1`: `onStart` → `onNewIntent` → `onResume` → `onTopResumed(true)` → `onWindowFocusChanged(true)` with `(T,T,F,F)` all within 400 ms. | **1** `homeEntry(S2)` with `S2 != S1`; `homeEntry.e` equals qualifying event time (never later tap time). `currentSessionId == S2`. | Entry +1, Exit +0. Exactly 1 session for the whole burst — no split from `onNewIntent` or sub-second sequence. | Frozen expectation for new return Home. Exact trigger event within the burst (e.g., `onResume` vs `focus(true)`) is PROVISIONAL. |
| **SYN-02** | **Repeated Home while already on Home:** On `S1` `(T,T,F,F)`: `onNewIntent` → `onResume` (or `onNewIntent` alone) with no intervening `onStop`/`SCREEN_OFF`. Repeat 3×. | **0** new `homeEntry`, **0** `homeExit`. `currentSessionId` remains `S1`. | Entry +0, Exit +0, `appTap` 0. | FROZEN. |
| **SYN-03** | **Browse/scroll app list with no selection:** On `S1` `(T,T,F,F)`: user scrolls up/down for 10 s; no lifecycle/focus events, no row tap. | **0** new `homeEntry`, **0** `homeExit`, **0** `appTap`. `currentSessionId == S1`. | Entry +0, Exit +0, `appTap` 0. | FROZEN. |
| **SYN-04** | **Departure to another app via explicit selection:** On `S1` `(T,T,F,F)` entered at `e=1000`: user taps app at `e=3500` → `appTap(S1, sel1)` → `launchResult(S1, sel1, requested)` → `onPause` → `onWindowFocusChanged(false)` → `onStop` `(F,T,F,F)`. | `homeExit(S1)` emitted on confirmed departure (e.g., `onStop` with fixed reason). After exit, `currentSessionId == null`. | Entry 1, Exit 1, Tap 1, Result 1 (`requested`). `entry.e (1000) < tap.e (3500) <= result.e < exit.e`. | Example timing only. Equal millisecond values are possible. The exact exit trigger (`onStop` vs `onPause`) is PROVISIONAL (must tolerate C12 obs #2). |
| **SYN-05** | **Home visit with no selection:** `S1` opens at `e=1000` `(T,T,F,F)`. User switches away (or locks) at `e=4000` with zero row taps. | `homeEntry(S1)` and `homeExit(S1)` both emitted. | Entry 1, Exit 1, Tap 0, Result 0. Visit remains observable. | FROZEN. |
| **SYN-06** | **Lock on Home with lagging lock flags (C12 obs #4a):** On `S1` `(T,T,F,F)`: `SCREEN_OFF` arrives with snapshot `(T,T,F,F)` (`interactive=true, keyguardLocked=false, deviceLocked=false`) → `onPause` → `onStop` → focus loss; later lock flags become `(F,F,T,T)`. | `homeExit(S1)` emitted once (must NOT miss lock just because flags lagged on `SCREEN_OFF`). `currentSessionId == null`. | Entry 1, Exit 1 (not 0, not 2). No duplicate exit if `onStop` follows `SCREEN_OFF`. | **UNRESOLVED-C12** edge: brief `SCREEN_OFF` bounce with NO subsequent lock (`keyguardLocked` stays `F`) cannot be distinguished from lock by `SCREEN_OFF` alone; document provisional choice. |
| **SYN-07** | **Wake while locked (C12 obs #4b):** After `SYN-06`, `SCREEN_ON` arrives with snapshot `(F,F,T,T)` (`keyguardLocked=true, deviceLocked=true`). Optional `onStart`/`onResume` flash behind lockscreen with `keyguardLocked=true`. | **0** `homeEntry` while either lock flag is `true`. `currentSessionId == null`. | Entry +0, Exit +0. | FROZEN (`spec.md` §4: unlocked required). |
| **SYN-08** | **Unlock directly into Home:** After `SYN-07`, `USER_PRESENT` arrives `(F,F,F,F)` followed by Home becoming visible, interactive, unlocked `(T,T,F,F)` (`onStart`/`onResume`/`onTopResumed(true)`/`focus(true)`). | **1** `homeEntry(S2)` with `S2 != S1`. `currentSessionId == S2`. | Entry +1 (`S2`), Exit +0. Old `S1` never reopened. | FROZEN. |
| **SYN-09** | **Unlock into another app (`USER_PRESENT` alone, C12 obs #5):** Home is stopped in background (`S1` exited). User wakes and unlocks into Settings. Receiver sees `USER_PRESENT` with `(F,T,F,F)` and Home stays stopped (no `onStart`/`onResume`/`focus(true)`). | **0** `homeEntry`. `currentSessionId == null`. | Entry +0, Exit +0. | FROZEN (`USER_PRESENT` alone never opens a Home session). |
| **SYN-10** | **Focus-only loss and regain ×3 without pause/stop (C12 obs #2a):** On `S1` `(T,T,F,F)`: `onWindowFocusChanged(false)` → `onWindowFocusChanged(true)` repeated 3× with **no** `onPause`, `onStop`, or `SCREEN_OFF`. | **0** `homeExit`, **0** new `homeEntry`. `S1` remains active (document provisional `currentSessionId` behavior during the brief false window — see `CF-09`). | Total Entry 1, Exit 0. Focus flicker never splits session. | FROZEN (no split on focus flicker alone); exact `currentSessionId` during `focus=false` while resumed is PROVISIONAL. |
| **SYN-11** | **Focus loss before vs after `onPause` / out-of-step snapshots (C12 obs #2b):** Case A: `focus(false)` → `onPause` → `onStop`. Case B: `onPause` → `focus(false)` → `onStop`. Case C: `onPause` → `focus(true)` (stale snapshot) → `onStop`. Case D: `onStart` → `onResume` → `focus(false)` (stale) → `focus(true)`. | Cases A–C emit at most **1** `homeExit(S1)` on departure (no double-exit, no phantom re-entry). Case D waits or merges cleanly into **1** `homeEntry(S2)` without splitting. | Cases A–C: Exit 1 total. Case D: Entry 1 total. | PROVISIONAL trigger order; **must not** emit double exit or crash. |
| **SYN-12** | **Same-process Activity recreation ×2 (C12 obs #3):** In `P1`, `S1` active on `I1`: `onPause` → `onStop` → `onDestroy` (`I1`) → `onCreate` (`I2`) → `onStart` → `onResume` → `focus(true)` `(T,T,F,F)`. Repeat (`I2` → `I3`). | Same `P1`, changing `instanceId` (`I1`→`I2`→`I3`) ≠ process restart. Under recreation, `S1` must be preserved (no split). | Recreation alone: Entry 1 total, Exit 0, `sessionId` unchanged (`S1`). Receiver re-registered cleanly on `I2`/`I3`. | **UNRESOLVED-C12 / CF-01**: without `isChangingConfigurations` / `isFinishing`, distinguishing recreation from genuine Activity finish on `onDestroy` is ambiguous; document gap honestly! Also flag broadcast gap while unregistered between `onDestroy` and `onCreate`. |
| **SYN-13** | **Interrupted Home (Recents / notification shade):** Case A (Shade): on `S1`, `focus(false)` (possibly `onPause`?), expand/dismiss shade, return `focus(true)` `(T,T,F,F)` without leaving to another app. Case B (Recents): on `S1`, `onPause` → maybe `onStop`? → return to Home without launching another app. | Case A (no `onStop`): keep `S1`. Case B (if `onStop` occurred): provisional choice (either keep `S1` or exit/re-enter) **must be explicitly flagged as provisional/ambiguous** — never claimed frozen. | No `appTap`/`launchResult`. All raw callbacks preserved. | **UNRESOLVED-C12**: cannot decide Recents/shade boundary semantics from Build 001 summary alone; requires Build 002 C12 trace inspection across button & gesture nav. |
| **SYN-14** | **Varying callback orders:** (a) `onNewIntent` before `onStart`; (b) `onTopResumed(true)` before `onResume`; (c) `focus(true)` before `onResume`; (d) `SCREEN_OFF` after `onPause`/`onStop` instead of before; (e) `onDestroy` without prior `onStop`. | No crash, no negative/inverted state machine panic, no duplicate `homeEntry`/`homeExit` for one logical transition. | Every emitted `homeExit` matches a previously opened `homeEntry` (never orphan exit or double-exit of same `S`). | PROVISIONAL; state machine must be order-tolerant. |
| **SYN-15** | **Unavailable / `unknown` state readings:** `interactive=unknown`, `keyguardLocked=unknown`, `deviceLocked=unknown`, or `windowFocus=unknown` during `onStart`/`onResume`/`SCREEN_ON`. | **Do not** invent `homeEntry` when unlocked/interactive state is `unknown`. Emit gap/uncertainty diagnostic without fabricating session ID. `currentSessionId == null` when unsafe to associate. | Entry 0 fabricated; uncertainty recorded separately. Subsequent tap still works with `sessionId=unknown`. | FROZEN (honest gap reporting, no invented state). |
| **SYN-16** | **Lost process continuity (process kill / fresh PID / reboot):** `P1` has active `S1`, receiver dies with `P1` (no `onDestroy`, no `homeExit`). Later `P2` starts (`I1`, fresh `elapsedRealtimeMs` if rebooted), enters Home `(T,T,F,F)`. | `P2` must **not** emit `homeExit(S1)` or claim `S2` continues `S1` (even if numeric `S2 == 1 == S1` because IDs reset per process!). Emit fresh `homeEntry` in `P2` with gap note / distinct PID. | `P1` has orphan `homeEntry` (honest gap). `(P1, S1)` ≠ `(P2, S2)`. No cross-reboot comparison of raw `elapsedRealtimeMs`. | FROZEN (never fabricate exit or continuity across process death). |

#### 4.2 Explicit selection and launch request scenarios

| ID | Scenario | Expected events & field invariants | Expected counts | Failure / edge note |
|---|---|---|---|---|
| **SYN-S01** | **Single valid explicit tap with active session `S1` (entered at `e=1000`, tapped at `e=2500`):** Target `(pkgA/clsA, user0)`. `startMainActivity` returns normally. | 1. `appTap(selectionId=sel1, sessionId=S1, pid=P1, w, e=2500, target=pkgA/clsA+user0)` 2. `launchResult(selectionId=sel1, sessionId=S1, pid=P1, w, e>=2500, result=requested)` | `appTap`: 1, `launchResult`: 1, `startMainActivity`: 1, `entry.e < tap.e <= result.e`. | Do **not** label `result=rendered`. Exact key names subject to `CF-03`. |
| **SYN-S02** | **Rapid separate intentional double-tap:** User intentionally taps row A twice quickly (before `onPause`) on `S1`. | `appTap(sel1, S1)` → `launchResult(sel1, S1, requested)` → `appTap(sel2, S1)` → `launchResult(sel2, S1, requested)` with `sel2 != sel1`. | `appTap`: 2, `launchResult`: 2, `startMainActivity`: 2. **No deduplication** of separate intentional taps. | Failure if throttled/suppressed into 1 tap without contract approval. |
| **SYN-S03** | **Explicit tap while `currentSessionId == null` (unknown/gap state):** E.g., unavailable lock snapshot or tap before qualifying entry. | `appTap(sel1, sessionId=unknown)` → `launchResult(sel1, sessionId=unknown, requested\|failed)`. Launch still attempted; Home stays usable. | `appTap`: 1, `launchResult`: 1, `startMainActivity`: 1 (if service available). | Gap is visibly `unknown` — **not** dropped, **not** fabricated ID, **not** scored. |
| **SYN-S04** | **Stale/missing/disabled target (`ActivityNotFoundException` or equivalent):** App uninstalled between `refresh()` and tap. | `appTap(sel1, S1)` → `launchResult(sel1, S1, result=failed, fixed category)`. Safe UI feedback shown; no crash; Home stays on `S1` (no `homeExit`). | `appTap`: 1, `launchResult`: 1 (`failed`), `startMainActivity`: 1, retries: 0. | Never substitute `startActivity(Intent)` or log raw exception message text. |
| **SYN-S05** | **Denied target (`SecurityException`):** Target restricted or cross-profile denied. | `appTap(sel1, S1)` → `launchResult(sel1, S1, result=failed, fixed category)`. Safe UI feedback; recovery controls stay usable; no `homeExit`. | `appTap`: 1, `launchResult`: 1 (`failed`), `startMainActivity`: 1, retries: 0. | Same privacy rule: no exception message/stacktrace/private info in log. |
| **SYN-S06** | **Unavailable `LauncherApps` service (`null`):** System service cannot be obtained. | `appTap(sel1, S1)` → `launchResult(sel1, S1, result=failed, fixed category)`. Safe feedback; recovery buttons remain reachable; no crash. | `appTap`: 1, `launchResult`: 1 (`failed`), `startMainActivity`: 0. | Must still emit paired `launchResult`. |
| **SYN-S07** | **Failure then retry on valid target:** User taps broken row A (`sel1`, fails) then taps working row B (`sel2`, requested) within same `S1`. | `appTap(sel1, S1)` → `launchResult(sel1, S1, failed)` → `appTap(sel2, S1)` → `launchResult(sel2, S1, requested)`. | `appTap`: 2, `launchResult`: 2 (1 failed, 1 requested), `sel1 != sel2`, both preserve `S1`. | Failed first tap stays separate intent evidence; does not poison second tap. |

#### 4.3 Negative scenarios (must emit zero `appTap` and zero `launchResult`)

| ID | Negative trigger | Expected behavior | Failure condition |
|---|---|---|---|
| **SYN-N01** | `LauncherScreen.show()`, `refresh()`, initial bind, rotation, re-layout, scroll | Zero `onSelection`, zero `appTap`, zero `launchResult`, zero `startMainActivity`. | Any callback fired during bind/refresh/scroll/layout. |
| **SYN-N02** | Tapping `"Change default Home app"` or `"Open system Settings"` recovery buttons (or Settings fallback) | Opens Settings directly (not via `onSelection`/`AppLaunch`). Zero `appTap`/`launchResult`. | Recovery action mislogged as app selection. |
| **SYN-N03** | Launching app via Recents, notification shade, or direct system switch (e.g., assistant/shortcut) | Zero `appTap`, zero `launchResult`. | Inferring launch origin from Home disappearing or another app opening. |
| **SYN-N04** | Pressing Back, pressing Home repeatedly, `onNewIntent`, `onPause`, `onStop`, `onDestroy` | Zero `appTap`, zero `launchResult`. Back does not exit/crash Home. | Lifecycle event triggering synthetic selection. |
| **SYN-N05** | Obsolete/in-flight `refresh()` finishing after newer `refresh()`, after pause/stop, or after `close()` | Ignored safely; list not overwritten with stale data; zero crash/leak/`onSelection`. | Stale list replaces fresh list, crash on detached Activity, or spurious tap callback. |
| **SYN-N06** | Repeated `show()` or repeated `refresh()` or repeated `close()` | Idempotent / safe; no duplicate listeners, duplicate rows, or crashes. | Duplicated rows, double click listeners (1 tap → 2 `appTap`s!), or crash on double `close()`. |

#### 4.4 Synthetic alphabetical ordering reference cases (for Agent 2 review)

| ID | Unsorted synthetic input `(label, package, component, profile)` | Expected deterministic order & invariant |
|---|---|---|
| **SYN-A01** | `[("zeta","p.z","c.Z","u0"), ("Alpha","p.a","c.A","u0"), ("beta","p.b","c.B","u0")]` | `Alpha`, `beta`, `zeta` (case-insensitive ascending label). |
| **SYN-A02** | Duplicate labels, different packages: `[("Notes","p.two","c.Main","u0"), ("notes","p.one","c.Main","u0")]` | `("notes","p.one",...)` before `("Notes","p.two",...)` (label tie → package ascending). Both distinct rows visible and distinguishable. |
| **SYN-A03** | Same label and package, different components: `[("App","p.a","c.Two","u0"), ("App","p.a","c.One","u0")]` | `c.One` before `c.Two` (component tie-break). Exact `ComponentName` preserved on tap. |
| **SYN-A04** | Same label, package, component, different profiles: `[("Mail","p.m","c.M","u10"), ("Mail","p.m","c.M","u0")]` | Deterministic tie-break (documented in `CF-06`); exact `UserHandle` preserved on tap; rows distinguishable visually. |
| **SYN-A05** | Reordered input permutation of `SYN-A01..A04` + missing/blank label entry | Identical final ordering regardless of input order from `LauncherApps`; blank/missing label does not crash and remains selectable and distinguishable. |

#### 4.5 Explicit list of cases NOT decidable from prior Build 001 evidence

- Exact boundary semantics for **Recents from Home → back to Home** (`SYN-13`, button vs gesture nav).
- Exact boundary semantics for **notification shade expand/dismiss** (`SYN-13`, transient focus loss vs pause).
- **Brief screen-off without lock** (`SYN-06` edge).
- **Process restart / kill** (`SYN-16`, `C12-18`) — Build 001 reviewed trace had only 1 PID.
- **Post-reboot behavior and `elapsedRealtimeMs` reset** (`C12-20`) — Build 001 reviewed trace had no elapsed-time reset.
- **Default-Home Android 11 package visibility on Realme UI** (`CF-05`) and **secondary/cloned profile visibility**.
- **Whether `startMainActivity` normal return rendered the target Activity** (`spec.md` §4).
- **Whether `onDestroy` without `isChangingConfigurations` indicates recreation vs finish** (`CF-01`).

---

### 5. Supervised Realme C12 physical-device procedure (PENDING)

> **STOP — PREREQUISITES:** Run this procedure **only after**: (1) Build 002 wave 1 & wave 2 are integrated, (2) local build/lint/tests pass, (3) a **fresh independent verifier** reviews the candidate commit and APK, and (4) the owner authorizes supervised testing. Keep the laptop and USB cable connected throughout. Never leave REFLECT as the everyday Home launcher. **All steps below are UNRUN / PENDING.**

#### Step 1 · Identify the authorized device and stock Home

Enable USB debugging on the unlocked C12 and authorize this laptop. Continue **only** if `adb devices` shows exactly one device marked `device`.

```sh
adb devices
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Keep these notes private outside Git. Copy them to the private directory created in Step 4 once available:
- Verified model (compare against `RMX2189`)
- Android release and API level (must be `>= 30`)
- Realme UI version and RAM (from Settings → About phone)
- Current navigation mode (3-button or gesture), auto-rotate state, display/font size
- Exact stock Home component (Build 001 recorded `com.oppo.launcher/.Launcher`; re-verify, do not assume!)
- Do **not** save device serial numbers or screenshots.

Stop if the device is not the authorized C12, multiple devices appear, or the Home resolver is ambiguous / shows a chooser.

#### Step 2 · Inspect the reviewed APK and safely install/update

From the reviewed integration project root, set `EXPECTED_SHA256` to the exact SHA-256 reported by the fresh verifier for the reviewed Build 002 candidate APK (do **not** guess). Confirm stock Home is **currently active** (from Step 1) before updating.

```sh
APK="app/build/outputs/apk/debug/app-debug.apk"
BUILD_TOOLS="$HOME/.cache/reflect-build001/sdk/build-tools/34.0.0"

sha256sum "$APK"
"$BUILD_TOOLS/apksigner" verify --verbose "$APK"
"$BUILD_TOOLS/aapt2" dump permissions "$APK"
"$BUILD_TOOLS/aapt2" dump xmltree "$APK" --file AndroidManifest.xml
"$BUILD_TOOLS/aapt2" dump badging "$APK" | grep -E '^(package:|application:|application-label:)'
```

Check manually against the verifier report before installing:
- SHA-256 matches `EXPECTED_SHA256` verbatim.
- `package:` shows `name='com.reflect.launcher'`, expected Build 002 `versionCode` and `versionName`.
- Check the label on the `application:` line against the manifest. This candidate uses **REFLECT Bare Launcher**. Use the verified label in the Home picker and app settings.
- Require successful signature verification. Inspect the manifest tree for a single exported singleTask HomeActivity with MAIN, HOME and DEFAULT. Stop on any mismatch, new permission, service, static receiver or unapproved `<queries>`.

Install/update safely while stock Home is active:

```sh
adb install -r "$APK" &&
adb shell dumpsys package com.reflect.launcher | grep -m2 -E 'versionCode=|versionName='
```

Stop immediately on signature mismatch, downgrade error, or unexpected install failure. Do **not** force uninstall while REFLECT is selected as Home.

#### Step 3 · Prove external ADB recovery BEFORE switching Home

```sh
adb shell am start -a android.settings.HOME_SETTINGS
```

Visually confirm the Home picker opens and lists the verified stock Home. If `HOME_SETTINGS` fails or opens the wrong screen, run the fallback and locate Default apps → Home app manually:

```sh
adb shell am start -a android.settings.SETTINGS
```

Record the exact working command and tap path in `notes.txt`. Leave **stock Home** selected, press Home, and confirm stock Home visually and with the resolver from Step 1. **Do NOT switch to REFLECT unless a working external ADB recovery route is confirmed.**

#### Step 4 · Start privacy-safe filtered local capture

In a **second laptop terminal**, create a private temporary directory outside all Git repositories and cloud-sync folders:

```sh
umask 077
trace_dir=$(mktemp -d "$HOME/reflect-build002.XXXXXXXX") &&
  echo "trace_dir=$trace_dir" &&
  touch "$trace_dir/notes.txt" &&
  adb logcat -v threadtime -s ReflectHome:I > "$trace_dir/reflect-home-build002.log"
```

Keep `$trace_dir` strictly local and never commit, push, upload, or paste raw logs into external agents. Note the initial line count / timestamp of any old buffered lines before starting scenarios so prior probe output is never confused with Build 002 test actions.

#### Step 5 · Switch default Home to Build 002 and smoke-check

In the first terminal, run the proven recovery command (`HOME_SETTINGS` or `SETTINGS` fallback), manually select the verified Build 002 label, press Home, and verify the resolver now names `com.reflect.launcher`:

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Smoke-check immediately:
1. App list renders (note whether loading state appears briefly and whether recovery controls are already visible during loading).
2. `"Change default Home app"` reaches the picker (or Settings fallback); return to REFLECT without switching away yet.
3. `"Open system Settings"` opens Settings; return via Home.
4. Back leaves recovery controls reachable and does not exit or crash.
5. Check `$trace_dir/reflect-home-build002.log` in the second terminal (or locally with `tail -n 20`) to verify fresh `ReflectHome` lines appear with expected fields.

Stop and restore stock Home immediately (Step 7) if the screen is blank, slow/frozen, crashing, recovery fails, or logs do not appear.

#### Step 6 · Supervised Build 002 C12 test cases

Before each scenario, record in `notes.txt`: test ID, approximate start/end wall time, navigation mode, starting screen type, action sequence, expected outcome, observed visual outcome, any PID/instance/session anomalies, and any capture gaps. Use generic labels for apps (`<target-A>`, `<target-B>`, `Settings`) — never record personal app names, screenshots, or notification text.

| Test ID | Supervised action on C12 | Observe & verify | Status |
|---|---|---|---|
| **C12-01** | **Initial list & visibility check:** Inspect the loaded list on REFLECT. Check approximate count/presence of normal launchable apps (e.g., Settings, Calculator, Clock) without saving the inventory. | List is populated (not unexpectedly empty due to Android 11 filtering, `CF-05`), scrollable, plain text, no icons/search/ranking/highlighting. | PENDING |
| **C12-02** | **Alphabetical stability:** Scroll top → bottom → top. Note relative order of 3 harmless apps (`<A> < <B> < <C>`). Launch `<C>` twice, return Home. | Order is strictly case-insensitive alphabetical and **unchanged** after launching `<C>`. No recency/frequency reordering or highlighting. | PENDING |
| **C12-03** | **Duplicate labels & profiles (if present):** Without installing/altering personal apps, check whether any duplicate labels or secondary/work/cloned profile apps appear. | Distinct entries stay distinguishable (package/component/profile hint); tapping the chosen row targets that exact item. If none exist on C12, mark `N/A — no duplicate/profile present` (rely on `SYN-A02..A04`). | PENDING |
| **C12-04** | **Empty / unavailable / error state check:** Do **not** uninstall or corrupt personal apps to force errors. Inspect whether loading state briefly shows recovery controls; rely on JVM/synthetic tests for `LauncherApps` null/error/empty paths. | Mark synthetic-only unless a safe real error occurred naturally. Confirm recovery controls are usable during loading. | PENDING |
| **C12-05** | **Foreground refresh, Back, & recovery parity:** Open Settings via `"Open system Settings"`, return Home (`refresh()` fires). Press Back twice on Home. Test `"Change default Home app"` and return. | No duplicate rows, no crash, Back stays on Home with recovery reachable. Zero `appTap`/`launchResult` emitted by Settings/Home buttons or Back. | PENDING |
| **C12-06** | **Layout (portrait, landscape, large text, insets):** Enable auto-rotate; rotate to landscape and back. Temporarily increase system font/display size (note original value to restore!). Scroll to bottom and top. | Recovery buttons and app rows stay legible, reachable, and clear of status/nav bars and display cutout. Restore original font/display size afterward. | PENDING |
| **C12-07** | **Explicit target selection (`requested` vs render):** From settled Home, tap a harmless target (e.g., Settings = `<target-A>`). Return Home. | Visually Settings opens. Log shows `homeEntry(S)` → `appTap(S, sel)` → `launchResult(S, sel, result=requested)` → departure callbacks → `homeExit(S)` with `entry.e <= tap.e`. Confirm entry was already logged before tapping. Identical millisecond values alone cannot prove event order. Check for a new session on the return. Record `requested` separately from visual open. | PENDING |
| **C12-08** | **Repeated intentional taps:** Tap a harmless target twice quickly before transition completes (if possible cleanly on C12; repeat if only 1 tap registers). | Each registered click yields distinct `selectionId`, paired `appTap`+`launchResult`, same `sessionId`. If OS transition prevents 2nd click from registering, note honestly and rely on `SYN-S02`. | PENDING |
| **C12-09** | **Failure then retry (safe alternative only):** **Do NOT uninstall/disable personal apps** solely to manufacture a failure. If a safe test/placeholder failure is unavailable, mark physical failure trigger `PENDING (covered by SYN-S04..S07)`. If a naturally unavailable/disabled entry exists and is safe to tap, tap it then tap Settings. | If triggered: `result=failed` + fixed category, no crash, no `homeExit`, subsequent tap on Settings yields new `selectionId` + `requested`. | PENDING |
| **C12-10** | **No-selection Home visit:** From Settings return Home, scroll briefly without tapping anything, then lock the phone or open Settings via Recents/ADB. | Log shows `homeEntry(S)` and `homeExit(S)` with **0** `appTap`/`launchResult`. | PENDING |
| **C12-11** | **Repeated Home & focus flicker:** Invoke Home 3× while already visible on REFLECT. Observe any focus changes/callbacks. | Same `sessionId` retained (no new `homeEntry`), 0 `appTap`. | PENDING |
| **C12-12** | **Lock & unlock Home vs unlock elsewhere:** (a) On Home, press Power to lock; note if screen-off lags behind lock flags. (b) Wake phone **without unlocking** — inspect log. (c) Unlock directly into Home. (d) Open Settings, lock, wake, unlock into Settings. | (a) `homeExit(S1)`. (b) No `homeEntry` while locked. (c) New `homeEntry(S2)` with `S2 != S1`. (d) `USER_PRESENT` alone while Settings is foreground emits **no** `homeEntry`. | PENDING |
| **C12-13** | **Rotation / Activity recreation:** With auto-rotate on, rotate Home landscape → portrait → landscape. Check `instanceId`, `pid`, `sessionId` in log. | Record whether Activity recreated (`instanceId` changed in same `pid`). Same `sessionId` expected if recreated; flag any split (`CF-01`). | PENDING |
| **C12-14** | **Recents from Home & launch from Recents:** (a) From Home open Recents, dismiss back to Home. (b) From Home open Recents, select Settings (a harmless existing task). | Annotate exact raw callbacks & session transition (UNRESOLVED-C12). **Zero** `appTap`/`launchResult` on both (a) and (b). | PENDING |
| **C12-15** | **Recents from another app:** From Settings open Recents, pause briefly, return to Settings. | **No** `homeEntry` merely because stock Recents appeared. **Zero** `appTap`/`launchResult`. | PENDING |
| **C12-16** | **Notification shade expand/dismiss & benign notification launch:** (a) On Home pull down shade fully and dismiss. (b) From Home pull down shade and tap a benign test notification (skip/mark inconclusive if none available — do not record notification text). | Annotate raw focus/pause/stop callbacks (UNRESOLVED-C12). **Zero** `appTap`/`launchResult` for both (a) and (b). | PENDING |
| **C12-17** | **Direct switch without REFLECT tap:** From Home use a harmless non-REFLECT path (e.g., Settings via `adb shell am start -a android.settings.SETTINGS`). | `homeExit` observed as Home leaves; **zero** `appTap`/`launchResult`. | PENDING |
| **C12-18** | **Safe process-kill restart (NOT active Home!):** Open **Settings** so REFLECT is in the background. Record PID, kill, return Home, recheck PID: see command block below. | PID changes (`P1 != P2`), `instanceId` resets, `P2` emits fresh `homeEntry` without claiming continuity with `P1`. If PID did not change, mark `INCONCLUSIVE`. | PENDING |
| **C12-19** | **Navigation mode re-test (if supported):** Switch between 3-button and gesture navigation in Settings. Re-verify external recovery first, then repeat `C12-05`, `C12-11`, `C12-14`, `C12-15`, `C12-16` in the other mode. | Record differences in callback timing/focus/Recents between modes. Restore original navigation mode afterward. | PENDING |
| **C12-20** | **Optional single post-reboot check (NOT a stress campaign):** Only if recovery is verified and unlock credentials are ready, restart once via the power menu. Unlock, reconnect ADB, start a **new** capture file (do not overwrite!), verify resolver & external recovery. | Record which Home appeared, whether `elapsedRealtimeMs` reset, PID, and capture gap. Restore stock Home immediately afterward. | PENDING |

Command block for **C12-18** (run **only** while Settings is visible in the foreground with REFLECT still selected as default but off screen. Skip if foreground state or external recovery is uncertain. **Never** force-stop the default Home):

```sh
adb shell pidof com.reflect.launcher &&
  adb shell am kill com.reflect.launcher &&
  adb shell pidof com.reflect.launcher
```

After the second `pidof` (or empty output), press Home to bring REFLECT back, then check the new PID:

```sh
adb shell pidof com.reflect.launcher
```

#### Step 7 · Stop conditions

Stop testing immediately and execute Step 8 if **any** of the following occur:
- Crash loop, blank screen, frozen UI, or unresponsive recovery controls.
- Home resolver points to an unexpected package/component.
- Any `appTap` / `launchResult` fires for recovery buttons, Recents, notifications, scrolling, or direct switches.
- Any unexpected permission dialog (usage access, notifications, accessibility, storage, network) appears.
- Filtered Logcat capture stops unexpectedly or drops records during an active scenario.
- USB disconnects while REFLECT is Home (use Settings via notification shade to restore stock Home, or reconnect and reauthorize ADB).

#### Step 8 · Restore stock Home and verify shutdown (after EVERY session)

1. Run the proven external ADB recovery command (`HOME_SETTINGS`, or `SETTINGS` fallback) and select the recorded **stock Home** component.
2. Restore original navigation mode, auto-rotate, and font/display size settings.
3. Press Home and **visually** confirm the stock launcher appears.
4. Verify the resolver matches the exact component recorded in Step 1:

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

5. **ONLY after confirming stock Home visually and via resolver**, check whether the REFLECT process is still alive:

```sh
adb shell pidof com.reflect.launcher
```

6. On connection or command errors, mark shutdown unconfirmed and restore ADB access first. If `pidof` returns a PID, open **Settings → Apps → `<actual Build 002 label>` → Force stop** to end the process and any lingering dynamic broadcast receiver. Never use Force stop until items 3 and 4 of this restoration step both succeed.
7. Confirm the remote shell actually ran `pidof` and recheck the resolver. Require `REMOTE_PIDOF_STATUS=1` and `ADB completed remote check`, no PID, no errors, and the exact stock component. A missing marker, unexpected status, diagnostic, offline device or ambiguous output means **unconfirmed**. Reconnect, verify the authorized C12 and repeat while supervised.

```sh
adb shell 'pidof com.reflect.launcher; rc=$?; echo "REMOTE_PIDOF_STATUS=$rc"; test "$rc" = 1' &&
  echo "ADB completed remote check" &&
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

8. In the second terminal, stop Logcat capture with `Ctrl+C`. Restore prior USB debugging settings once recovery and shutdown are confirmed.
9. If shutdown cannot be confirmed, keep the phone supervised and resolve before ordinary use.

---

### 6. Privacy-safe reporting template (owner → Codex / verifier)

Keep `$trace_dir` (`reflect-home-build002.log` and `notes.txt`) **strictly local**. Never commit, force-add, push, upload, or paste raw traces, installed app lists, personal app names/packages, notification text, screenshots, or device serials into Git or external agents.

Share only a non-sensitive summary matching this template:

```text
REFLECT Build 002 — Supervised C12 Report (non-sensitive summary)
- Candidate commit / APK SHA-256: <commit> / <sha256>
- Actual label / versionCode / versionName: <label> / <code> / <name>
- Device: <model>, Android <release> (API <sdk>), Realme UI <ver>, RAM <gb>
- Settings during test: nav=<buttons|gesture|both>, auto-rotate=<on|off>, font=<default|large>
- Stock Home verified before & after: <yes|no> (matches Step 1: <yes|no>)
- External ADB recovery proven: <HOME_SETTINGS|SETTINGS fallback>
- Process shutdown confirmed (no PID after stock Home verified): <yes|no>
- Scenario results (use generic app labels <target-A/B> only):
  C12-01..C12-20: <PASS | FAIL | INCONCLUSIVE | N/A | PENDING> + 1-line non-sensitive note
- Observed diagnostic anomalies / capture gaps:
  <e.g., PID count, elapsedRealtimeMs reset yes/no, unpaired tap/result count, unknown sessionId count, focus/lock ordering notes>
- Privacy check: raw logs kept local outside Git; no serials, screenshots, or personal app names included.
```

---

### 7. Evidence limits and next gate

- **What this artifact covers:** Design of requirements traceability, cross-contract review (`CF-01`..`CF-12`), synthetic scenarios (`SYN-01`..`SYN-16`, `SYN-S01`..`SYN-S07`, `SYN-N01`..`SYN-N06`, `SYN-A01`..`SYN-A05`), supervised C12 procedure (`C12-01`..`C12-20`), external recovery/shutdown, and privacy-safe reporting.
- **What this artifact does NOT cover:** No application code, no executable JVM tests, no Gradle build, no APK verification, no candidate verification, and **zero** physical-device execution.
- **Gate:** Codex must review `CF-01`..`CF-12` at Gate B alongside Agents 1–3, integrate wave 1, dispatch wave 2 wiring, run integrated checks, and obtain a **fresh read-only verifier** report before the owner executes §5 on the C12. Experiment 001 collection remains **NOT STARTED**.

## Codex integration corrections

The compatibility matrix above is the independent review of the original contracts. For the integrated candidate, the stop rule and interruptions remain provisional. Check for `reason=lock` or `reason=stopped` on paired exits and separate `event=sessionGap` diagnostics. The updated screen invalidates old loads and row activations on pause, refresh and close. Verify recovery while loading and confirm attempts to activate an obsolete row produce no selection. Selection diagnostics use `component`, `userSerial` and `failureCategory`. Treat serial and session unknowns as gaps. Verify actual C12 visibility and performance without adding permissions.

Codex corrected timestamp ties, reboot cross-reference, manifest inspection, foreground wording and shutdown checks after branch review. The following external handoff remains historical. All device checks remain pending.

## Progress

Status: **ready for integration** (wave 1 test design and owner procedure only — **not** candidate verification).

- Branch: `reflect/build002/agent4`
- Starting/baseline SHA: `b82b9021b19cef07cfba856c8c5e9cad0620a5bf` (verified clean before edits)
- Procedure commit SHA: `107719a7b507078feac00ce52909dab25aa97b7f`
- Modified path: `docs/build002/agent4/TASK.md` only (no sibling contracts, shared controls, source, tests, build scripts, or manifest modified; no new files created)

### Changes delivered
- Requirements-to-test coverage matrix mapping `spec.md` §3 Build 002 (`S3-01..05`), §4 (`S4-01..09`), relevant §8 items, and Build 001 carryover (`B01-01..03`), tagging frozen vs provisional vs unresolved-C12 vs deferred.
- Cross-contract compatibility matrix and 12 findings (`CF-01`..`CF-12`) across Agent 1 (`ProbeLog.currentSessionId`, `homeEntry`/`homeExit`), Agent 2 (`LauncherScreen`, `onSelection`, `show`/`refresh`/`close`), Agent 3 (`AppLaunch.select`, `appTap`/`launchResult`), and blocked wave 2 (`HomeActivity`, `ProbeScreen` retirement, `AndroidManifest.xml`, `app/build.gradle.kts`).
- 34 synthetic paper/reference scenarios: lifecycle & all 5 `STATE.md` C12 observations (`SYN-01..16`), selection/launch & failures (`SYN-S01..S07`), negative cases (`SYN-N01..N06`), and alphabetical ordering (`SYN-A01..A05`), plus explicit list of undecidable cases.
- Supervised Realme C12 procedure (`C12-01..20`, all `PENDING`), including device/stock-Home check, reviewed APK inspection & `adb install -r` update while stock Home is active, pre-switch ADB recovery proof (`HOME_SETTINGS` + `SETTINGS` fallback), privacy-safe filtered Logcat capture outside Git (`umask 077`, `mktemp -d`), stop conditions, safe `am kill` procedure, stock Home restoration + post-verification shutdown check, and non-sensitive reporting template.

### Checks executed and actual results
- Pre-edit verification (`pwd`, `git rev-parse --abbrev-ref HEAD`, `git rev-parse HEAD`, `git status --short`): confirmed `/home/muzammilck/Projects/reflect-worktrees/build002-agent4`, `reflect/build002/agent4`, `b82b9021b19cef07cfba856c8c5e9cad0620a5bf`, clean tree.
- Read-only inspection in order: `docs/STATE.md`, `AGENTS.md`, `docs/spec.md`, `docs/context.md`, `docs/build002/agent4/TASK.md`, sibling contracts (`docs/build002/agent{1,2,3}/TASK.md`), existing probe (`HomeActivity.kt`, `ProbeLog.kt`, `ProbeScreen.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`), and Build 001 task records (`docs/build001/agent{1,2,3}/TASK.md`).
- Inline Python validation script (no device commands executed): extracted all 12 fenced shell blocks and checked each with `bash -n` (all 12 exited 0); confirmed zero `force-stop` commands in shell blocks; confirmed safety step ordering (Steps 1–8); enumerated `CF-01..12` (12), `SYN-*` (34), and `C12-01..20` (20); confirmed all 20 C12 rows are `PENDING`; confirmed `umask 077`, `mktemp -d`, and filtered `ReflectHome:I` capture path outside Git.
- Pre-commit checks for `107719a`: `git diff --cached --name-only` showed only `docs/build002/agent4/TASK.md`; `git diff --cached --check` passed (exit 0); diff boundaries inspected.

### Unrun checks, limitations, and blockers
- **Unrun / pending:** All physical-device C12 checks (`C12-01..20`), APK verification/installation, Gradle build/unit-test/lint (not required or permitted in this docs-only task), wave 1/wave 2 integration checks, and fresh independent candidate verification.
- **No worker blockers** preventing integration of this procedure.
- **Key items flagged for Codex at Gate B (before wave 2 / C12 testing):**
  - High device risk: `CF-05` (no `<queries>` in manifest; default-Home visibility on Realme UI/Android 11 unverified).
  - Medium: `CF-01` (`onDestroy` lacks `isChangingConfigurations`/`isFinishing`), `CF-02` & `CF-03` (unpinned diagnostic key names, `selectionId` type, failure categories, optional snapshot fields), `CF-04` (`LauncherScreen` lacks pause/stop hook for in-flight refresh cancellation), `CF-09` (`currentSessionId` during focus flicker), `CF-11` (`ProbeScreen` recovery parity checklist before removal).
  - Low/evidence limits: `CF-06` (sort locale/fallback/profile tie-break), `CF-07` (shared clock APIs), `CF-08` (no Logcat event for refresh failure), `CF-10` (exact Build 002 label/version pending), `CF-12` (Build 001 T13/T14/metadata gaps; `requested` ≠ rendered).
- **Handoff note:** Do not merge/push/delete worktree or advance the stage from this worker. Note that this task's initial status line inside `## Test procedure and matrix` explicitly marks the artifact as test design only — not candidate verification. Experiment 001 collection remains NOT STARTED.
