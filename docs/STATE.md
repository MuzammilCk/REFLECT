# REFLECT — state log

## Active build — sole authorization record

- Owner-authorized stage: **Build 002 — Bare Launcher**.
- Status: **SUPERVISED_C12_VALIDATION**. Owner authorized §5 testing only on the independently reviewed APK from `cb815a7cb05b82dea74ae70946061c912913f5be`. Build 002 remains open.
- Next permitted action: Confirm stable stock Home after the Step 7 stop and complete supervision prerequisites before resuming. No planned Home switch before private local capture.
- Current gate: Owner verification of selection and session behavior on the C12 is required before any subsequent build.
- Collection clock: NOT STARTED.

### Build 002 — coordination

- Integration branch `main`. Authorization `9a69a85`, unchanged owner rules committed at `b365f82`. Common wave 1 baseline `b82b9021b19cef07cfba856c8c5e9cad0620a5bf` contains all four contracts.
- Owner exception for this integration only. Apply the listed corrections and their checks on main. Preserve the external handoffs, worker branches and worktrees.

| Worker and deliverable | Task | Branch | Worktree |
|---|---|---|---|
| 1 · Home sessions, probe signals and synthetic checks | `docs/build002/agent1/TASK.md` | `reflect/build002/agent1` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent1` |
| 2 · Alphabetical list, selection callback and recovery | `docs/build002/agent2/TASK.md` | `reflect/build002/agent2` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent2` |
| 3 · Tap, launch request, result and synthetic checks | `docs/build002/agent3/TASK.md` | `reflect/build002/agent3` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent3` |
| 4 · Independent test matrix, contract review and C12 procedure | `docs/build002/agent4/TASK.md` | `reflect/build002/agent4` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent4` |

- Integrated in order 1 → 2 → 3 → 4. The owner's follow-up supersedes the planned second external dispatch.
- Independent report received. F1–F8 open. Step 6 scenarios C12-01–20 and owner acceptance pending. Follow `docs/build002/agent4/TASK.md` §5 for testing and recovery, §6 for a non-sensitive summary. Keep traces private and local.

### Build 001 — archived coordination

- Integration branch `main`. Original controls 27927fa, Android foundation d1e17da. Common baseline dc3aa26895ae600ca3321db055c7795b2280b12c. Activity wiring 3a161c5, wrapper eb02da6. APK built on b1f3682. Final reviewed candidate `741a3ba87a1d95e37a0c15c0398f7128c8af4a62` includes revised shutdown instructions.
- All three handoffs integrated and independently verified for local readiness from that baseline in the order below
  - Diagnostics | `docs/build001/agent1/TASK.md` | `reflect/build001/agent1` | `/home/muzammilck/Projects/reflect-worktrees/build001-agent1`
  - Recovery UI | `docs/build001/agent2/TASK.md` | `reflect/build001/agent2` | `/home/muzammilck/Projects/reflect-worktrees/build001-agent2`
  - C12 test procedure | `docs/build001/agent3/TASK.md` | `reflect/build001/agent3` | `/home/muzammilck/Projects/reflect-worktrees/build001-agent3`
- Build and local checks passed with seven lint warnings. Independent implementation review found no unresolved issues. See the closure entry below for device results and limits of the evidence.

## 2026-12-25 — initial handoff

- Initial authorization: Build 001; repository and toolchain had not been inspected.
- Experiment 001: Revision 5 plus the owner's final statistical and previous-app amendments, frozen. See `spec.md`.
- Completed: project discussions, experiment definitions, build sequencing and four-file control structure.
- Code changes: none recorded. APK/build/test evidence: none. Device traces: none. Collection clock: NOT STARTED.
- Open issues: actual C12 lifecycle, unlock, repeated Home, Recents and notification behavior; exact system package/component exclusions; installed SDK/toolchain; later schemas require finalization after probe evidence.
- Initial gate: owner reviews C12 traces and fresh-agent review before authorizing Build 002.

## 2026-12-25 — control file correction

- Owner approved documentation fixes: single source of stage authorization, reference-only context, external ADB recovery, temporary probe Home selection and Git exclusion of personal traces/exports. No implementation or device tests performed; stage and collection status unchanged.

## 2026-12-25 — orchestration workflow

- Owner selected Codex as orchestrator with four available worker slots and independent verification; use only justified parallel slices. `AGENTS.md` now defines task ownership, per-build coordination directories, worktree isolation, dispatch, integration and review. `spec.md`, `context.md` and `.gitignore` unchanged.
- No repository inspection, task allocation, branches, worktrees, agent dispatch, APK compilation or device validation has occurred as part of this documentation handoff. No stage advancement. Codex must create the task records for the authorized build, not pre-create later stages.

## 2026-12-25 — Build 001 setup

- No Git repository, previous tasks or app sources found. Initialized local main, preserved supplied gitignore, enabled .gitignore and checked exclusions. Git 2.56.1, ADB 1.0.41 (37.0.0p1), system JRE 25.0.5. No SDK, Gradle or JDK on PATH. Owner allowed build-tool downloads only. No device actions.
- Single Android module, API 30 minimum, compile/target 35, Kotlin and native Views. Codex owns build files, manifest, lifecycle wiring and Back handling. Three independent contracts. No gate change.

## 2026-12-25 — Build 001 integration

- Reviewed commits, paths, task notes and source against contracts. Merged agent1 b32c96c → cbd87dd, agent2 b1abf5b → bcc0941, agent3 6638578 → a02db3a. Codex added HomeActivity lifecycle calls and Back handling. Worktrees retained.
- Inline Python source checks passed for manifest scope, callbacks, receiver calls/actions, log keys, intent access, Back and T01–T14 coverage. Procedure shell blocks passed bash -n. Static checks only. Owner procedure in agent3/TASK.md. No raw data or device evidence.
- Gradle build and fresh review pending. No stage transition.

## 2026-12-25 — Local toolchain

- Owner accepted the Android SDK license and authorized local installation. Verified distribution checksums for Corretto 17.0.21.1, Gradle 8.9, Android Platform 35 rev 2 and Build Tools 34.0.0. Generated wrapper, verified `./gradlew --offline --version`. Project uses AGP 8.7.3 and Kotlin 2.0.21.
- In this checkout use `export CACHE="$HOME/.cache/reflect-build001"`, then `export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"`. The tool cache is outside Git.
- Preliminary compile of all three sources with Gradle's embedded Kotlin 1.9.23 against android.jar 35 passed. Local synthetic JVM ProbeLog checks with substitute Android classes passed both SDK_INT branches (30/35), including allowlisting, repeat registration/cleanup, exception handling and instance IDs. No actual Android runtime evidence.

## 2026-12-25 — APK and first independent review

- Candidate b1f3682. `gradle --no-daemon --max-workers=4 :app:assembleDebug` passed (33 tasks executed). APK `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `6f579cd66f6b8a4a510212dea0193303a50ff6fa76d8818abbf44c1a1ca05140`. Gradle warned about unaccepted separate Platform-Tools package in this SDK cache. System ADB available.
- `apksigner verify --verbose` passed v2. `aapt2 dump permissions` and `dump xmltree` showed one exported singleTask Home, no permissions or services. `bash "$CACHE/smoke/smoke.sh"` passed against compiled Gradle classes (local synthetic substitutes only). `:app:testDebugUnitTest` NO-SOURCE.
- Fresh verifier confirmed APK, synthetic branches, ownership and recovery, recommended supervised C12 testing. One low finding accepted. Receiver can survive restoring stock Home, so the agent3 procedure now requires confirming shutdown after verifying stock. Recheck pending. No device actions or collection.

## 2026-12-25 — Build 001 local verification complete

- On 741a3ba, `./gradlew --offline --no-daemon --max-workers=4 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` succeeded (5 executed, 41 up-to-date). Unit tests NO-SOURCE. Local synthetic ProbeLog checks passed again. Unchanged APK hash. No device or emulator checks.
- Lint reported 0 errors and 7 warnings in `app/build/reports/lint-results-debug.txt`. Retained API 33+ Back opt-out alongside legacy handling, pinned AGP, disabled backup without newer transfer rules (no stored data), no custom icon and three English string literals for this test probe.
- Second independent verifier checked the amended candidate, APK and report. Low shutdown finding resolved by procedure. Ready for supervised testing only. All worker branches and clean worktrees retained. No push, stage advancement or collection.

## 2026-12-25 — Build 001 physical smoke test

- Owner confirmed Realme C12 (RMX2189), Android 11 / API 30, stock Home `com.oppo.launcher/.Launcher`.
- APK installation and default Home selection succeeded. The probe rendered, both Settings controls worked, and Home and Back behaved as expected during the smoke test.
- Owner started Logcat recording outside the repository. Diagnostic fields and lifecycle sequences have not yet been reviewed. No individual T01–T14 result recorded. Build 001 remains open and experimental collection has not started.

## 2026-12-25 — Build 001 accepted and closed by owner

- The owner reported the smoke test and all T01–T14 scenarios passed on the Realme C12 (RMX2189, Android 11, API 30) and confirmed completion of the closing checklist. Stock Home was restored and verified as `com.oppo.launcher/.Launcher`. The owner confirmed no remaining probe PID.
- The final implementation matches independently reviewed candidate `741a3ba`. The local APK still matches the SHA-256 recorded above. The offline build, lint, signature, manifest and synthetic checks are recorded above. Gradle had no unit-test sources.
- Local diagnostic review found 231 probe events and two Logcat headers (233 lines at review, 227 initially reported). All events had the required fields. All nine callbacks and all three broadcasts appeared. Raw captures remain local outside Git. Review of tracked files, the index and reachable Git history found no personal logs or datasets.
- A fresh verifier reviewed the non-sensitive evidence summary and recommended further corroboration before closure. The reviewed segment had one PID and no elapsed-time reset. It cannot independently establish T13 restart or T14 post-reboot behavior. Scenario annotations by navigation mode, RAM and the exact pre-switch ADB recovery route were unavailable to this review. These limits remain part of the record.

### C12 observations for Build 002

- The owner observed multiple callbacks for a single return Home. Eight sequences in the capture ran from start through new intent, resume, top-resumed and focus gain in under one second each.
- Focus was lost and regained three times without an intervening pause or stop. Lifecycle changes and sampled focus can be out of step. Focus loss occurred both before and after pause.
- Two destroy/create pairs changed Activity instance ID within the same process. Recreation alone does not establish a process restart.
- One `SCREEN_OFF` arrived with `interactive=true`, `keyguardLocked=false` and `deviceLocked=false`. A `SCREEN_ON` arrived while both lock flags were still true.
- `USER_PRESENT` alone does not establish a new Home session. Use these observations when evaluating session detection against the frozen definitions. No session boundaries were inferred from the probe.

The owner authorized Build 002 — Bare Launcher for the next session. No implementation or planning began during closure. Experiment 001 remains frozen and collection remains off.

## 2026-12-25 — Build 002 kickoff

- Owner requested manual Gate A orchestration. Inspected controls, Build 001 handoffs, Git log, status, worktrees and app sources. Compared with `741a3ba` using `git diff --name-only` on app and build paths, with no differences. Preserved the sole pending edit, the owner's AGENTS.md rules, unchanged. No unreviewed launcher implementation found.
- Verified cached Corretto JDK 17.0.21.1, SDK 35 rev 2, Build Tools 34.0.0, Gradle 8.9 distribution, AGP 8.7.3 and Kotlin plugin 2.0.21 availability. System ADB 1.0.41. Prepared four non-overlapping contracts under `docs/build002/`. No code, build, test, device, verifier or collection activity.
- Created four local branches and sibling worktrees at `b82b902` with `git worktree add -b`. Checked branch, HEAD and clean status in each, compared all controls and contracts with `cmp` and reviewed staged paths and diffs. All matched. No workers launched. Awaiting manual wave 1 handoffs.

## 2026-12-25 — Build 002 wave 1 branch review

- Owner requested review of all four implementations. Checked each two-commit chain against `b82b902` with `git log --name-only`, `git diff --check` and source/task review. All clean, in scope and contracts unchanged. No control, permission, configuration or dependency changes on worker branches. No merged build, candidate, device checks or collection.
- **Return 1** (`f2fc0f0 → 7f416ca`). HomeSession.kt:56–96 admits creation before visibility and exits only on lock. Home → Settings → Home without lock reuses the old session. Lock returns a null exit ID logged by ProbeLog.kt:111. Require visible Home evidence, departure/return handling distinct from recreation and interruptions, correlated exits, gap diagnostics and safe association. Test actual transitions, IDs, timestamps and no-selection visits. Correct T6–T8 expectations and rerun the committed Kotlin checks. Separate the earlier Java harness claim from these results.
- **Return 2** (`34da27a → 12f2291`). LauncherScreen.kt:119–132, 302–309, 365–367 rejects outdated loads but previous rows remain clickable during a newer refresh. Prevent stale activations without losing Settings recovery. Check a delayed refresh, obsolete clicks, latest-row delivery and teardown. Full list rebinding cost remains a C12 observation.
- **Hold 3 for ordered integration** (`6d7c547 → 4bb3b58`). Explicit selection, exact target forwarding, paired request outcomes and unknown session handling match the wave 1 contract. Android behavior awaits wiring and device review.
- **Return 4** (`107719a → 11be306`). TASK.md:371 falsely reports no PID on transport errors. Require confirmed remote completion, mark errors inconclusive and keep stock restoration first. Reconcile millisecond ties vs event order (65, 311), fix reboot link (192 → C12-20), include actual manifest inspection for services/queries (235–243), and distinguish default Home from foreground visibility (326). Repeat syntax and coverage checks. No device execution.
- Ran `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` in 1–3 using the recorded cache. All succeeded, zero lint errors and 6/14/6 warnings respectively. No XML test reports, Agent 2 NO-SOURCE. Used cached JDK 17 with `cpbase=app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$stdlib` where stdlib is the cached Kotlin 2.0.21 jar.
- `"$JAVA_HOME/bin/java" -cp "$cpbase" com.reflect.launcher.HomeSessionChecksKt` exited 1 (36 passed, 5 failed in T6–T8). `"$JAVA_HOME/bin/java" -cp "$cpbase:$ANDROID_HOME/platforms/android-35/android.jar" app/build/tmp/agent2-check/Check.java` passed the existing untracked sorting/text checks. `"$JAVA_HOME/bin/java" -cp "$cpbase" com.reflect.launcher.SelectionChecksKt` passed 10 checks. Agent 4's 12 shell blocks passed `bash -n` individually. Counted 12 findings, 34 paper cases and 20 pending C12 scenarios.

## 2026-12-25 — Build 002 integration authorization

- Following the recorded review, owner directed Codex to finish the remaining work and fixes. This covers the outstanding corrections, tests, recovery procedure and planned wiring within Build 002. No change to frozen semantics, review independence, device gate or collection authority.

## 2026-12-25 — Integrated wave 1

- Local merges on main, in order, were `ef8df3e` (sessions and corrected Kotlin checks), `6a08c40` (stale row and load invalidation with helper checks), `88c6505` (Agent 3 unchanged) and `1fd1afa` (test procedure and recovery corrections). No mechanical conflicts. Codex authored the corrections on main. Original handoffs remain intact in history.
- Before wiring, the same offline Gradle command as branch review succeeded, lint 0 errors / 16 warnings. Ran HomeSessionChecksKt, LauncherScreenChecksKt and SelectionChecksKt directly with the same cached Java classpath. All passed. All 12 procedure shell blocks passed bash -n. No ADB execution.

## 2026-12-25 — Build 002 candidate and local checks

- Codex wired the launcher in `cb815a7` with the owner's authorization. All four reviewed worker tips are ancestors. No changes to worker worktrees. `git diff --check b82b902 cb815a7` passed.
- Using the recorded offline cache, `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` succeeded (24 tasks executed, 25 up-to-date). No JUnit XML results. Ran `"$JAVA_HOME/bin/java" -cp "$cpbase" "com.reflect.launcher.$entry"` with the branch-review classpath and each of HomeSessionChecksKt, LauncherScreenChecksKt and SelectionChecksKt. All three passed, including 10 selection checks.
- Lint reported 0 errors and 13 warnings (9 English UI literals, Back compatibility attribute, backup rules, icon and pinned AGP). Gradle warned about missing cached platform-tools and deprecated features. No SDK changes.
- APK `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `9044448af4bc4f9f89af4c8eba4c28697a4dc2fac840e20419a6995a39855253`. Build Tools 34.0.0 `apksigner verify --verbose` passed v2. `aapt2 dump permissions`, `dump xmltree "$APK" --file AndroidManifest.xml` and `dump badging` confirmed com.reflect.launcher, REFLECT Bare Launcher 002 (2), API 30–35 min/target, single exported singleTask Home, no permissions, services, static receivers or queries.
- Supplemental local substitute Android classes in ignored `app/build/tmp/build002-smoke.irBGFbbV` were compiled with cached javac 17. `"$JAVA_HOME/bin/java" -ea -cp "$tmp/out:$cpbase" com.reflect.launcher.Smoke` passed SDK_INT 30 and 35 probe logging, registration, recovery and paired session checks. These temporary fixtures are not part of the committed suites. Rechecked 12 procedure blocks with `bash -n`, APK label filter and mock shell outcomes for absent PID, present PID, offline transport and command failure. No ADB or Android runtime execution.
- Provisional stop behavior, Recents/shade, lock timing, configuration flags, launcher visibility, list performance, actual launching and recovery require owner C12 evidence. All 20 physical scenarios remain pending. No experimental observations.

### Fresh external verifier assignment (completed)

Use a fresh reviewer who did not author this candidate. Work read-only in `/home/muzammilck/Projects/reflect`. Review exactly `cb815a7cb05b82dea74ae70946061c912913f5be` against `b82b9021b19cef07cfba856c8c5e9cad0620a5bf` and the APK hash above. The later state-only commit records this assignment. Read docs/STATE.md first, AGENTS.md, docs/spec.md §§1–4 and applicable §§7–8, docs/context.md and all four Build 002 TASK.md records. Use the original contracts plus the explicit integration corrections.

Inspect the actual diff and evidence. Check departures and same-process recreation, timestamp ties and exit IDs, lock and ambiguity handling, actual callback wiring, stale refresh and click invalidation, list stability, explicit request/result pairing, recovery parity, APK manifest, privacy and the owner procedure. Distinguish static review, synthetic checks and pending C12 evidence. Use only local non-sensitive material. No edits, commits, builds that overwrite the candidate, device commands, network or raw data. Return severity, file and line, reproduction or evidence, unrun checks and a recommendation on supervised C12 readiness. Do not fix, approve the gate or start collection.

## 2026-12-25 — Build 002 independent review received

- Owner supplied the read-only report on `cb815a7`. It confirms the APK, scope, privacy, recovery order, three standalone JVM suites and shell syntax. No blocking findings. Codex rechecked `sha256sum` against the recorded APK hash, `git diff --check b82b902 cb815a7`, the state-only delta at `8822600` and all seven sibling worktrees with `git worktree list` and `git status --short --branch`. All present and clean. No rebuild, device access or collection.
- Preserve the reviewed APK for supervised diagnostics only, pending owner authorization. F1 means a staleInstance gap can carry an unrelated session ID. Exclude that field from association. F2–F5 cover destroy without stop, lagging or unavailable focus, missed wake signals and unlogged configuration flags. Record ambiguity and unknown IDs, never infer continuity from them. A configuration flag cannot be established directly from this APK's logs.
- F6–F8 cover slow list loads and full rebind cost, gaps in automated coverage and checklist clarity. Check obsolete row taps during refresh, launch result vs actual opening, and lock vs stopped exits. In C12-18 an empty second pidof with status 1 can be expected after a kill. Require a confirmed PID change and working ADB. Follow Step 8 separately for shutdown. Reassess findings with owner evidence. Any changed candidate requires independent re-review.

## 2026-12-25 — Supervised Build 002 validation started

- Owner authorized supervised physical validation only. Physical power button is non-functional. Confirm a reliable alternate wake method before any lock test. Use the Realme software screen-lock shortcut if available and annotate any intervening UI. Avoid power cycling. No implementation changes, acceptance, stage advancement or collection.
- Step 1. `adb devices` found exactly one authorized USB device. `getprop` returned RMX2189, Android 11, API 30, Realme UI V2.0. Home resolver reported `com.oppo.launcher/.Launcher` with isDefault=true. Auto-rotate off, font scale 1.0, physical density 320, navigation setting 0. Owner confirmation of navigation and About phone RAM pending.
- Step 2. `sha256sum --check` matched the recorded candidate hash immediately before install. Signature v2 and manifest, permissions and badging matched. `adb install -r` succeeded, installed versionCode 2 / versionName 002 confirmed. Stock resolver unchanged after update.
- Step 3. `adb shell am start -a android.settings.HOME_SETTINGS` opened the picker. Owner reported both entries, stock selected and visual return to stock. The subsequent resolver instead repeatedly reported `com.reflect.launcher/.HomeActivity`. Cause unknown. Stopped before planned switch and capture under Step 7. No scenario result inferred.
- Step 8. Reopened HOME_SETTINGS. Owner explicitly chose System Launcher, pressed Home and confirmed the normal launcher. Initial rechecks still returned REFLECT, then repeated resolver checks returned the original stock component. General Settings was also opened. After visual and resolver confirmation, the remote pidof check returned no PID, REMOTE_PIDOF_STATUS=1 and the ADB completion marker. Stock resolver confirmed again. No force-stop needed.

## Append future entries

Date / stage; changes and files; commands and actual results (or not run); device evidence location; blockers or proposed amendments; next permitted action and gate status. Keep entries brief, factual and chronological. Do not copy sensitive logs into this file.
