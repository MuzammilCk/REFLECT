# REFLECT — state log

## Active work — sole authorization record

**2026-12-27 · Parallel development authorized by owner.** Lead may implement REFLECT Lab with synthetic fixtures, six frozen models, chronological replay, statistics and regression checks, isolate artifacts, and assess Android foundations for Build 005. Design team (ChatGPT, Gemini, Claude) owns interaction and visual decisions. Implement a product slice only after its interaction requirements are approved. No mockup or layout is approved by this authorization.

**Scientific gate unchanged.** Experiment 001 NOT STARTED. No private data access, real scoring, phone work or trial in this workstream. Require explicit owner start approval and a future midnight under [spec §7](spec.md#7-experiment-001-data-contract). Preserve the validated collector, method, v2 list and recovery plan. Parallel development does not change the 14-day clock.

| Track | Current evidence | Next action |
|---|---|---|
| Collector | Accepted 4/004, source `f006cd8`, stock Home restored, Usage access off. Read-only local APK archive under `~/.cache/reflect-build004/f006cd8501de07c425dc91b01dd56d0cb2a1f120/collector-004.apk` matches SHA-256 `0a81e5a010b7ac98bc42416ff987d236e303784290d78750ccca65974a6b4561`. | Keep pinned. Do not build a product APK over the collector. No collection without its own gate. |
| REFLECT Lab | Generated five-stream replay, exact B0–B3/M1/M2 and 10,000 paired whole-day draws verified at `50f2ad9`. | Synthetic checks only. Real intake, daily evidence reconciliation, quality review, dataset freeze and real analysis remain separate. |
| Build 005 | [Engineering brief and questions](context.md#build-005-engineering-brief-for-the-design-team) ready. No Android product code or UI choice yet. | Design team supplies launch and recovery flows. After owner interaction approval, implement the smallest separate product slice. Visual refinement can overlap. Experiment 002 is provisional. |

### Synthetic Lab reproduction

From the repository root using the cached environment, run `lab/.venv/bin/python -B -m unittest discover -s lab/tests` and `lab/.venv/bin/python -B -m lab`. Recreate locally with `uv venv --offline --python /usr/bin/python3 lab/.venv` then `uv pip install --offline --python lab/.venv/bin/python -r lab/requirements.txt` if needed. Tested Python 3.15.2, Unicode 17.0.0, NumPy 2.5.5. No network installation. Only generated inputs, no dataset argument. Ignored `lab/output/` holds synthetic-days.npy (indices archived before replay) and synthetic-report.json (counts, daily and overall metrics, exclusions and paired contrasts). Do not use these numbers as scientific results.

Lead implemented `f61322c` on clean baseline `d0714fe`. Independent read-only reviewer `/root/lab_review` challenged chronology and historical membership. Fixed conflicting visit/confirmation order, skipped replacement snapshots, invalid evidence and missing zero counts in `642f0bf`, then non-adjacent inversions in `50f2ad9`. Both ran 25 passing tests. Independent comparison of all 24 four-visit permutations passed. The demonstration has 33 in-window visits, 29 eligible targets, one failed request and three zero-selection visits. Repeated runs produced byte-identical JSON and draw files. Collector, Android build, spec and policy are unchanged. This verifies synthetic use only.

---

The following dated history preserves earlier evidence and decisions. Use the active block above for current authorization.

## Build 004 — accepted baseline and historical evidence

- **Build 004 — System Validation** authorized on 2026-12-26. **READY for Experiment 001 on the validated C12. AWAITING EXPLICIT START APPROVAL.** Owner accepted [physical evidence](#2026-12-27--build-004-supervised-physical-validation-completed-continuation), monitored limitations, local storage, artifact, protocol and supervision on 2026-12-27. See [final review](#independent-readiness-review-and-responses).
- **Mandatory catalogue correction implemented** — comparable complete baseline restores later links while earlier gaps remain uncertain. JVM/host export checks exercise multi-boot recovery and altered future data. Physical reboot safety-skipped. Do not claim physical proof or immunity to undetected clock changes.
- **Experiment 001 NOT STARTED.** The next decision is separate owner start approval naming a future Asia/Kolkata midnight. Only then run supervised setup and verify the private development checkpoint before the approved cut. No scheduled action, new device access, trial, model scoring or Build 005. Last verified C12 state is stock Home, REFLECT stopped and Usage access off.
- **Frozen collector** `f006cd8501de07c425dc91b01dd56d0cb2a1f120`, 4/004, schema/export 1. [Protocol and offline v2 policy](spec.md#7-experiment-001-data-contract) reviewed at `81447d8`. Use [the revised safety card](build004/agent4/TASK.md#safety-card-and-b03-12), never the old kill/reboot steps.

### Build 004 — original assignments (historical scope, superseded by realignment below)

The owner explicitly requested four different agents to execute all four assignments. All started from `de345f3751808ecef722e4f51061d45ccd27de7c`, direct child of owner closure `3dfb375b4d8d1f3b160b865817fa141cfc65c920`. This table records original assignments. See current candidate above and evidence below.

| Worker and scope | Contract | Branch | Absolute worktree |
|---|---|---|---|
| 1 · Catalogue recovery and Build 004 identity | `docs/build004/agent1/TASK.md` | `reflect/build004/agent1` | `/home/muzammilck/Projects/reflect-worktrees/build004-agent1` |
| 2 · Event ordering, persistence and recovery | `docs/build004/agent2/TASK.md` | `reflect/build004/agent2` | `/home/muzammilck/Projects/reflect-worktrees/build004-agent2` |
| 3 · Synthetic export and chronological replay | `docs/build004/agent3/TASK.md` | `reflect/build004/agent3` | `/home/muzammilck/Projects/reflect-worktrees/build004-agent3` |
| 4 · C12 validation, resource measurements and readiness | `docs/build004/agent4/TASK.md` | `reflect/build004/agent4` | `/home/muzammilck/Projects/reflect-worktrees/build004-agent4` |

Original dispatch constraints and offline environment are preserved in `d1b7554`. Subsequent lead integration supersedes those dispatch rules. Use the candidate commands and current owner gate below.

**Collection gate.** After integration, check the new build, offline suites, synthetic replay, APK and privacy once on the exact candidate. Obtain fresh independent read-only verification before owner-supervised C12 work. Review actual evidence with the owner, resolve outstanding validity risks and document any remaining exceptions. Require independent and owner review of readiness, approved protocols and frozen implementation, schema and evaluation decisions (agent 4 checklist). No collection on the basis of a compile, synthetic result or worker recommendation.

### Build 003 — archived coordination

- Integration branch `main`. Build 002 closed at `649d5791b622df12c2b24921abf6d02799beceaa` (Build 002 APK SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd` at closure). See the chronological entries below for Waves 2–3 and final integration.
- **Wave 1 integrated on `main` at `7f2f29c`** (zero conflicts; order `1 → 2 → 3 → 4`):
  - Agent 1: `04d8466` (`302367d → d0f95ba`) — `HomeSession.kt`, `ProbeLog.kt`, `SessionEvents.kt`, `HomeSessionChecks.kt`
  - Agent 2: `268c97b` (`23466f4 → 37443f9`) — `CollectorSchema.kt`, `CollectorStore.kt`, `CsvExporter.kt`, `CollectorStorageChecks.kt`
  - Agent 3: `7be7475` (`4576202 → 4eae596`) — `UsageImportLogic.kt`, `UsageImporter.kt`, `UsageImportChecks.kt`
  - Agent 4: `7f2f29c` (`4493f06 → cc0ff45`) — `CatalogueLogic.kt`, `CatalogueTracker.kt`, `CatalogueChecks.kt`, `B03-01`–`B03-12` checklist
- Zero new external dependencies (pure Android SDK API 30+: `SQLiteOpenHelper`, `UsageStatsManager`, `LauncherApps` + `LauncherApps.Callback`, SAF CSV export, dependency-free standalone JVM check runners).

| Wave 2 Worker and deliverable | Task | Branch | Worktree |
|---|---|---|---|
| 1 · Collector wiring, UI controls, `PACKAGE_USAGE_STATS` manifest, v003 bump & Wave 1 fixes | `docs/build003/agent1/TASK.md` | `reflect/build003/agent1-w2` | `/home/muzammilck/Projects/reflect-worktrees/build003-wave2-agent1` |
| 4 · Cross-module `CollectorIntegrationChecks.kt` & Build 003 C12 owner procedure | `docs/build003/agent4/TASK.md` | `reflect/build003/agent4-w2` | `/home/muzammilck/Projects/reflect-worktrees/build003-wave2-agent4` |

- **Wave 2 integration order** was `agent1-w2` → `agent4-w2`. Current validation covers all eight standalone JVM suites and the separate host SQLite regression.
- **Carryover to Build 004:** Build 002 `C12-08`–`C12-19`, safety-skipped `C12-20` (broken physical power button), unprofiled `F6`, JUnit/Android test gaps `F7`, checklist clarifications `F8`, `F3` / provisional `F2` (`destroyedWithoutStop`), same-ms cross-batch `import_batch_id` tie-breaking in `CollectorStore.queryUsageEventsForContext`, and unverified OEM Recents/SystemUI/permission-dialog component IDs. Codex performs an additional comprehensive audit after Build 004 (does not waive per-gate independent verification).

### Build 002 — archived coordination

- Integration branch `main`. Authorization `9a69a85`, unchanged owner rules committed at `b365f82`. Common wave 1 baseline `b82b9021b19cef07cfba856c8c5e9cad0620a5bf` contains all four contracts.
- Owner exception for this integration only. Apply the listed corrections and their checks on main. Preserve the external handoffs, worker branches and worktrees.

| Worker and deliverable | Task | Branch | Worktree |
|---|---|---|---|
| 1 · Home sessions, probe signals and synthetic checks | `docs/build002/agent1/TASK.md` | `reflect/build002/agent1` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent1` |
| 2 · Alphabetical list, selection callback and recovery | `docs/build002/agent2/TASK.md` | `reflect/build002/agent2` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent2` |
| 3 · Tap, launch request, result and synthetic checks | `docs/build002/agent3/TASK.md` | `reflect/build002/agent3` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent3` |
| 4 · Independent test matrix, contract review and C12 procedure | `docs/build002/agent4/TASK.md` | `reflect/build002/agent4` | `/home/muzammilck/Projects/reflect-worktrees/build002-agent4` |

- Integrated in order 1 → 2 → 3 → 4. The owner's follow-up supersedes the planned second external dispatch.
- Original candidate `cb815a7` independently reviewed (0 critical, 0 high, 0 blocking medium, 8 low: F1–F8 open). Corrected candidate (`aab2f7b` + uncommitted manifest-only `<queries>` fix for `B002-D01`) independently reviewed: 0 critical, 0 high, 0 blocking medium, 4 low (`L1`–`L4`). `C12-01`–`C12-07` owner-reported (with noted limits), `C12-08`–`C12-19` pending/partial, `C12-20` skipped for safety. Post-fix Step 8 shutdown confirmation, manifest commit (`L1`), and owner acceptance pending. Follow `docs/build002/agent4/TASK.md` §5–§6. Keep traces private and local.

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

## 2026-12-25 — C12 supervised preflight resumed

- Owner confirmed the normal System Launcher, 3 GB RAM, gesture navigation and double-tap wake. Use the software screen-lock shortcut where available. No physical power button or reboot.
- Rechecked one authorized RMX2189, stock Home, no REFLECT PID, installed version 002 (2) and reviewed local APK hash. Started scoped ReflectHome capture outside Git with directory mode 700 and file modes 600. Excluded two pre-switch buffer lines. Reopened the verified HOME_SETTINGS route with stock selected.

## 2026-12-25 — Orchestrator transition, B002-D01 manifest fix and closure reconciliation

- **Orchestrator transition:** Antigravity assumed role of lead orchestrator, technical coordinator and sole integrator replacing Codex. Codex remains available later for an additional comprehensive audit; this does not waive independent verification at individual build gates. Preserved all existing history, seven clean sibling worktrees (Build 001 agents 1–3, Build 002 agents 1–4), uncommitted `docs/STATE.md` preflight entry, and uncommitted owner edit to `app/src/main/AndroidManifest.xml`. HEAD remains `aab2f7b70f0d13d02a45b0fad53d84147e1f65a8` (`cb815a7` code unchanged).
- **Defect `B002-D01` (incomplete app discovery):** Original reviewed APK (`cb815a7`, SHA-256 `9044448af4bc4f9f89af4c8eba4c28697a4dc2fac840e20419a6995a39855253`) displayed only 5 apps on the C12. ADB enumeration returned 64 launchable activities for the current user (diagnostic reference only, not an exact `LauncherApps` expectation). Source inspection of `LauncherScreen.kt` confirmed no hardcoded 5-app cap, pagination limit, or arbitrary filtering; every retained entry renders inside a `ScrollView`.
- **Owner-applied correction verified:** `git diff cb815a7` touches only `app/src/main/AndroidManifest.xml` (plus `docs/STATE.md`), adding `<queries><intent><action android:name="android.intent.action.MAIN" /><category android:name="android.intent.category.LAUNCHER" /></intent></queries>` inside `<manifest>` and outside `<application>`. Zero Kotlin, Gradle, test or dependency changes; all `.kt` mtimes precede the manifest edit (`22:35:44`) and APK rebuild (`22:37:03`). Manifest SHA-256 `5f3b7810cc59807eb0b6027609be84b5c8cb7b1c58ddc47913700088534a0097`; `git diff cb815a7 -- app/src/main/AndroidManifest.xml` SHA-256 `856a0e2bbe799331e2196ac1af46c4c3ca7e192a1a6b44ef89964d2a5da3bafc` (cosmetic note: EOF newline removed).
- **Corrected APK build & artifact evidence:** Owner ran offline `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` (BUILD SUCCESSFUL in 54s; 49 actionable tasks: 12 executed, 37 up-to-date). Orchestrator verified `app/build/outputs/apk/debug/app-debug.apk` (2,436,865 bytes, mtime `22:37:03`): SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`; `apksigner verify --verbose` passed v2 (1 signer; v1/v3/v3.1/v4 false); `aapt2 dump permissions` shows zero `<uses-permission>` entries (no `QUERY_ALL_PACKAGES`); `aapt2 dump badging` confirms `com.reflect.launcher`, `versionCode=2`, `versionName=002`, `sdkVersion=30`, `targetSdkVersion=35`, label `REFLECT Bare Launcher`, debuggable; `aapt2 dump xmltree` confirms `<queries>` under `<manifest>` containing only `MAIN`+`LAUNCHER`, single exported `singleTask` `HomeActivity` (`enableOnBackInvokedCallback=false`, `allowBackup=false`), zero services or static receivers.
- **Test & lint evidence limits:** `app/build/reports/tests/testDebugUnitTest/index.html` (`20:54:02`) reports 0 tests / 0 failures / 0 ignored (`results.bin` is 0 bytes); `:app:testDebugUnitTest` proves compilation only (no JUnit dependency). `app/build/reports/lint-results-debug.{txt,xml,html}` remain timestamped `20:54:17` (0 errors, 13 warnings from pre-fix run) while `app/build/intermediates/incremental/lintAnalyzeDebug*` updated at `22:37:02–22:37:25`; do not claim the report file itself was freshly regenerated. Orchestrator re-executed all three standalone JVM suites read-only via cached JDK 17 against compiled classes: `HomeSessionChecksKt` PASS, `LauncherScreenChecksKt` PASS, `SelectionChecksKt` PASS (10 checks). Synthetic JVM only; no Android runtime/Robolectric coverage.
- **Capture-purity & privacy record:** Raw captures remain local outside Git (`~/reflect-build002.4Z8lOQRM/` original; `~/reflect-build002-fixed.eOErBMrG/` corrected). Original capture may mix both candidates because Logcat briefly continued after installing the corrected APK; duplicate recording was stopped and both captures are preserved. Do not treat the original file as candidate-pure. No raw logs, inventories or personal data were inspected, uploaded or committed.
- **Owner-reported physical & diagnostic summary (post-fix):** All expected launchable apps appear (strongly supporting package visibility filtering as cause of `B002-D01`), scrolling smooth/responsive, alphabetical order unchanged across repeated launches, `<target-A>` opens, returning Home works, no duplicate rows, no crashes/freezes. Initial 3 explicit selections: 3 `appTap`, 3 paired `launchResult` (`requested`), matching `selectionId`/`sessionId`, no duplicates, no unknown session associations, 3 `homeExit`, new session IDs on return; two complete sessions showed 828 ms and 419 ms entry-to-tap intervals. Controlled `C12-07`: `homeEntry` session 7 at `elapsedRealtimeMs=33142235`, `appTap` session 7 / selection 7 at `33150523` (+8288 ms after entry), `launchResult` matching IDs `requested` at `33150559` (36 ms API request duration, not render latency), `homeExit` session 7 `reason=stopped`, return created session 8. Confirm locally which capture directory holds the 3 initial selections vs controlled `C12-07`.

### Build 002 — reconciled C12 matrix (vs `docs/build002/agent4/TASK.md` §5 Step 6)

| ID | Status | Evidence / limitation |
|---|---|---|
| C12-01 | PASS (owner-reported, post-fix) | Pre-fix FAIL (`B002-D01`: 5 apps vs 64 ADB ref). Post-fix: all expected apps visible, smooth scroll. Exact count vs ADB ref not archived (no inventory saved). |
| C12-02 | PASS (owner-reported) | Alphabetical order unchanged across repeated launches. Per-step 3-app trace annotations not recorded in Git. |
| C12-03 | PASS (owner-reported; detail unconfirmed) | Reported PASS. Non-sensitive summary does not state whether secondary profiles or duplicate labels exist on this C12; synthetic coverage in `SYN-A02..A04`. |
| C12-04 | PARTIAL / SYNTHETIC-ONLY | Loading/recovery UI reported PASS; actual on-device error-path execution unconfirmed (rely on synthetic checks). |
| C12-05 | PASS (owner-reported) | Refresh, Back, recovery, returning Home, no duplicate rows, no crashes reported PASS. Separate assertion of 0 `appTap`/`launchResult` on recovery/Back not itemized in summary. |
| C12-06 | PASS (visual; large text unconfirmed) | Layout and rotation reported PASS visually. Temporary large font/display-size test and restoration not separately confirmed. |
| C12-07 | PASS (owner-reported + trace summary) | Visual open of `<target-A>` + controlled `homeEntry(7)` → `appTap(7,7)` (+8288 ms) → `launchResult(7,7,requested)` (+36 ms API only) → `homeExit(7,stopped)` → return session 8. |
| C12-08 | PENDING — NOT EXECUTED | No rapid-double-tap physical trace reported. Synthetic `SYN-S02` / `SelectionChecksKt`. |
| C12-09 | PENDING — NOT EXECUTED | No safe non-destructive failure trigger reported on C12. Synthetic `SYN-S04..S07` / `SelectionChecksKt` (`SelectionDispatcher` only). |
| C12-10 | PENDING — NOT EXECUTED | No zero-selection Home visit trace reported (`C12-07` included a tap). Synthetic `SYN-05` / `HomeSessionChecksKt`. |
| C12-11 | PENDING — NOT EXECUTED | No repeated-Home 3× or focus-flicker trace reported. Synthetic `SYN-02`, `SYN-10`. |
| C12-12 | PENDING — NOT EXECUTED | Physical power button non-functional; substitute Realme software screen-lock shortcut + double-tap wake and annotate intervening UI (watch F4). |
| C12-13 | PARTIAL / INCONCLUSIVE | Visual rotation PASS (`C12-06`), but no `instanceId`/`pid`/`sessionId` log check reported; F5 means `isChangingConfigurations` is absent from raw Logcat. |
| C12-14 | PENDING — NOT EXECUTED | UNRESOLVED-C12: Recents from Home & launch from Recents; provisional `onStop` rule untested. |
| C12-15 | PENDING — NOT EXECUTED | UNRESOLVED-C12: Recents from another app. |
| C12-16 | PENDING — NOT EXECUTED | UNRESOLVED-C12: Notification shade expand/dismiss & benign notification launch (never log notification text). |
| C12-17 | PENDING — NOT EXECUTED | Direct switch without REFLECT tap (e.g., `am start -a android.settings.SETTINGS`). |
| C12-18 | PENDING — NOT EXECUTED | Safe background `am kill` (only while Settings foreground). Note F8: second `pidof` exit 1 / empty output is expected; require confirmed `P1 != P2` after returning Home + working ADB. |
| C12-19 | PENDING — NOT EXECUTED | Navigation mode re-test (device tested in gesture mode only; 3-button untested). |
| C12-20 | SKIPPED (SAFETY) | Broken physical power button; reboot skipped to avoid recovery risk. Post-reboot default Home and `elapsedRealtimeMs` reset remain unverified on device. |

### Build 002 — F1–F8 source assessment & Build 003 carryover

- **F1 (Low, open — `HomeSession.kt:36-43, 60-62`):** `diagnostic()` attaches current `visit` to `sessionGap reason=staleInstance` even though `o.instanceId` is stale; exclude `sessionId` from `staleInstance` gaps.
- **F2 (Low, open — `HomeSession.kt:69-72, 91-97`):** `onDestroy` without prior non-configuration `onStop` emits `receiverDetached` without closing or clearing `visit`. Address explicitly before freezing Build 003 session rules.
- **F3 (Low, open — `HomeSession.kt:80-84, 103-111`, `ProbeLog.kt:66`):** Lagging/unavailable `hasWindowFocus()` keeps entry suppressed or logs `unknownState`. Conservative behavior confirmed; requires `C12-11`/`C12-14`–`C12-16` traces before finalizing rules.
- **F4 (Low, open — `HomeSession.kt:64-78, 101, 107, 109-111`):** `SCREEN_OFF` without lock flags leaves `visit` open with `screenOffWithoutLockEvidence`; `SCREEN_ON` returns `null`. Extra source observation: `USER_PRESENT` does not clear `screenOff`, so a missed `SCREEN_ON` keeps eligibility blocked until `onResume` with `interactive=true` or `onCreate`.
- **F5 (Low, open — `ProbeLog.kt:75-80, 94`):** `changingConfigurations` (and `isFinishing`) are not printed on raw `ReflectHome` lines; Logcat alone cannot prove whether an `onStop` was a configuration change.
- **F6 (Low, open — `LauncherScreen.kt:128-143, 311-340`):** Full `removeAllViews()` rebind and full scan on every `onResume()`. Visually smooth on C12 for ~64 apps; quantitative latency not profiled (monitor in Build 003/004).
- **F7 (Low, open — `app/build.gradle.kts`, `app/src/test/.../*.kt`):** No JUnit runner (`:app:testDebugUnitTest` executes 0 tests); Android classes (`AppLaunch`, `ProbeLog`, `LauncherScreen` UI/loading) and edge cases (`onDestroy` without `onStop`, missed `SCREEN_ON`, non-config destroy) lack automated coverage.
- **F8 (Low, open — `docs/build002/agent4/TASK.md:304-340`):** Checklist clarifications documented here (obsolete-row tap during refresh, `requested` ≠ visual render, `reason=lock` vs `reason=stopped`, expected second-`pidof` rc=1 in `C12-18`, software lock shortcut for `C12-12`, safety skip for `C12-20`).
- **Additional Build 003 notes:** Retain targeted `MAIN`+`LAUNCHER` `<queries>` declaration (zero `<uses-permission>`, no `QUERY_ALL_PACKAGES`); check whether secondary/cloned profiles need further approval; retain visual + repeated resolver checks in recovery because Realme UI showed temporary resolver lag in Step 3/Step 8; note cosmetic missing EOF newline in `AndroidManifest.xml`; review `LauncherScreen.kt:432` static visibility note wording (still accurate regarding no extra permissions). Do not change session state machine based on assumptions.

### Fresh external verifier assignment — corrected Build 002 candidate (completed)

Use a fresh read-only reviewer who did not author `cb815a7` or the manifest correction. Work read-only in `/home/muzammilck/Projects/reflect`. Review HEAD `aab2f7b70f0d13d02a45b0fad53d84147e1f65a8` (`cb815a7cb05b82dea74ae70946061c912913f5be` code) **plus** the uncommitted `app/src/main/AndroidManifest.xml` patch (manifest SHA-256 `5f3b7810cc59807eb0b6027609be84b5c8cb7b1c58ddc47913700088534a0097`, diff SHA-256 `856a0e2bbe799331e2196ac1af46c4c3ca7e192a1a6b44ef89964d2a5da3bafc`) and `app/build/outputs/apk/debug/app-debug.apk` SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`. Read `docs/STATE.md` first, `AGENTS.md`, `docs/spec.md` §§1–4 and relevant §§7–8, `docs/context.md`, and `docs/build002/agent{1..4}/TASK.md`.

Verify: (1) exact source/manifest diff against `cb815a7` (no Kotlin/Gradle/test/permission/dependency changes, `<queries>` contains only `MAIN`+`LAUNCHER` outside `<application>`); (2) APK hash, v2 signature, badging, `aapt2 dump permissions`, and compiled `AndroidManifest.xml` `xmltree` (no `QUERY_ALL_PACKAGES`, services, static receivers, or extra permissions); (3) factual limits of Gradle `:app:testDebugUnitTest` (0 JUnit tests), lint report timestamp (`20:54:17` vs `22:37` `lintAnalyzeDebug*`), and the three standalone JVM checks; (4) F1–F8 accuracy (including `USER_PRESENT` vs `screenOff` note); (5) reconciled `C12-01`–`C12-20` honesty (`C12-20` skipped for safety, unexecuted/synthetic-only items not marked PASS, capture-purity caveat for original directory); (6) privacy and clean worktrees. No edits, commits, builds overwriting the APK, device commands, network access, or raw capture access. Return severity, file/line, evidence, unrun checks, and closure-readiness recommendation. Do not approve gates, advance builds, or start collection.

## 2026-12-25 — Corrected Build 002 independent review received

- Owner supplied a read-only independent review of `aab2f7b` (`cb815a7` code) plus the uncommitted `app/src/main/AndroidManifest.xml` patch (manifest SHA-256 `5f3b7810cc59807eb0b6027609be84b5c8cb7b1c58ddc47913700088534a0097`, diff SHA-256 `856a0e2bbe799331e2196ac1af46c4c3ca7e192a1a6b44ef89964d2a5da3bafc`) and APK SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`. No repository edits, device commands, network access, or raw capture reads were performed by the verifier.
- **Verdict:** 0 critical, 0 high, 0 blocking medium, 4 low findings. All six checks passed (scope/hashes, APK v2 signature/zero permissions/`xmltree`, test/lint limits, F1–F8 accuracy including `USER_PRESENT` vs `screenOff`, C12 matrix honesty, privacy and 7 clean sibling worktrees). Verifier re-ran all three standalone JVM suites read-only via cached JDK 17: `HomeSessionChecksKt` PASS, `LauncherScreenChecksKt` PASS, `SelectionChecksKt` PASS (10 checks). Synthetic JVM only; no Android runtime/Robolectric coverage.
- **Low findings:** `L1` — `app/src/main/AndroidManifest.xml` `<queries>` patch is uncommitted (working-tree only); pin in Git before closing. `L2` — `LauncherScreen.kt:432` wording slightly stale after `<queries>` (already tracked for Build 003). `L3` — missing final newline in `AndroidManifest.xml` (cosmetic). `L4` — `app/build/reports/lint-results-debug.{txt,xml,html}` (`20:54:17`) predate the patch (incremental `lintAnalyzeDebug*` updated `22:37:02–22:37:25`).
- **Caveat on shutdown confirmation:** Earlier Step 8 confirmation in `aab2f7b` covered the pre-fix `cb815a7` Step 3 stop; post-fix stock Home restoration and REFLECT shutdown confirmation remain to be confirmed by the owner for the corrected APK session.
- **Readiness:** Technically consistent and honestly documented; ready for the owner's closure decision with documented limits. No gate approved, Build 003 not authorized, collection clock NOT STARTED.

## 2026-12-25 — Build 002 accepted and closed by owner; Build 003 authorized

- **Owner acceptance:** Owner accepted Build 002 with its documented verification results and limitations and explicitly authorized **Build 003 — Data Collector**.
- **Pinned candidate (`L1` resolved):** `app/src/main/AndroidManifest.xml` committed verbatim (SHA-256 `5f3b7810cc59807eb0b6027609be84b5c8cb7b1c58ddc47913700088534a0097`, diff SHA-256 vs `cb815a7` `856a0e2bbe799331e2196ac1af46c4c3ca7e192a1a6b44ef89964d2a5da3bafc`; EOF newline left untouched per owner instruction). Verified APK preserved untouched at `app/build/outputs/apk/debug/app-debug.apk` (SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`).
- **Post-fix Step 8 ADB check (read-only):** On the attached authorized C12 (serial omitted for privacy), `pidof com.reflect.launcher` exited `1` with empty output (`REMOTE_PIDOF_STATUS=1`, `ADB completed remote check`), and Home resolver returned `com.oppo.launcher/.Launcher` (`isDefault=true`). Owner should still confirm visually on screen and ensure any lingering Logcat capture terminal is stopped.
- **Documented limitations carried forward (no unexecuted check marked PASS):** `C12-01`–`C12-07` owner-reported with noted limits (`C12-04` partial/synthetic-only, `C12-06` large text unconfirmed, `C12-13` partial/inconclusive); `C12-08`–`C12-19` unexecuted and carried into Build 004; `C12-20` skipped for safety (broken physical power button). `F1`–`F8` and `L2`–`L4` carried forward: `F1`, `F2`, `F4`, `F5` and durable cross-process IDs assigned to Build 003 Wave 1 before persistent storage depends on them; remaining findings and physical checks tracked for Build 003/004 (`L2` addressed in Build 003 Wave 2 UI wiring; `L3`/`L4` superseded by Build 003 manifest/lint runs). Original capture `~/reflect-build002.4Z8lOQRM/` remains non-candidate-pure; both raw captures remain local outside Git.
- **Audit note:** Owner noted Codex will perform an additional comprehensive audit after Build 004; this does not waive independent verification at individual build gates. Experiment 001 collection remains **NOT STARTED**.

## 2026-12-25 — Build 003 Wave 1 kickoff and worktrees created

- Common Wave 1 baseline on `main`: `547fd68a708bc507f0e15a0419713e1d09c53b51` (direct child of Build 002 closure `649d5791b622df12c2b24921abf6d02799beceaa`).
- Created four local branches and clean sibling worktrees at `547fd68`: `reflect/build003/agent{1..4}` in `/home/muzammilck/Projects/reflect-worktrees/build003-agent{1..4}`. Verified branch, `HEAD`, clean status, and byte-identical `TASK.md`, `docs/STATE.md`, and `AGENTS.md` via `cmp` in all four worktrees.
- Zero production, test, manifest, or build edits performed by orchestrator. Wave 2 remains blocked until Wave 1 integrates. No workers launched; stopped at **`AWAITING_WORKER_HANDOFFS`**. Collection clock: **NOT STARTED**.

## 2026-12-25 — Build 003 Wave 1 integrated and Wave 2 prepared

- **Integration:** Verified branch chains, clean statuses, strictly assigned paths, whitespace checks, and source code across all four Wave 1 branches (`reflect/build003/agent{1..4}` from `547fd68`). Merged `--no-ff` onto `main` in order 1 → 2 → 3 → 4 (`04d8466`, `268c97b`, `7be7475`, `7f2f29c`) with zero conflicts. Note: Agent 1 reported its first edit batch briefly touched `main` before moving to its worktree and restoring `main`; orchestrator confirmed `main` was clean at `ca15d41` before merging.
- **Integrated checks on `7f2f29c`:** Offline `./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug` passed (`BUILD SUCCESSFUL in 53s`, 10 executed / 17 up-to-date; pre-existing `platform-tools` cache warning). `lintAnalyzeDebug*` ran cleanly; `lintReportDebug` was `UP-TO-DATE` (`app/build/reports/lint-results-debug.txt` mtime `20:54:17`, 0 errors / 13 warnings). All six standalone JVM suites passed read-only via cached JDK 17: `HomeSessionChecksKt` PASS, `LauncherScreenChecksKt` PASS, `SelectionChecksKt` PASS (10 checks), `CollectorStorageChecksKt` PASS (7 checks), `UsageImportChecksKt` PASS, `CatalogueChecksKt` PASS (7 checks). `:app:testDebugUnitTest` still has 0 JUnit tests. Preserved Build 002 APK untouched at SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`.
- **Gate B review items queued for Wave 2 / Build 004:** (1) `UsageImportLogic.kt:468-485` checks `inStreamClockJump` across merged overlapping batches (or `batchOrder == null`) — Wave 2 `agent1-w2` scopes it per `importBatchId`. (2) `CatalogueTracker.kt:279` `info.componentName` unguarded and baseline reads/writes must serialize against `CollectorStore` — assigned to `agent1-w2`. (3) `bootCount` is `Int?` in Agents 1/2/4 vs `Long?` in Agent 3 — converted in `CollectorCoordinator`. (4) `CollectorStore.close()` awaits termination up to 5s — keep `CollectorStore` process-scoped so `Activity.onDestroy()` never blocks. (5) Same-ms cross-batch `import_batch_id` ordering in `CollectorStore.queryUsageEventsForContext` documented for Build 004.
- **Wave 2 dispatch:** Wave 2 contracts added at `11d903cc89c6e797ef5e6ffa2cb82af27fb65363` (branches `reflect/build003/agent1-w2` and `reflect/build003/agent4-w2`, sibling worktrees verified clean and byte-identical via `cmp`). No Wave 2 implementation performed by orchestrator. Wave 1 worktrees remain intact. Stopped at **`AWAITING_WORKER_HANDOFFS`**. Collection clock: **NOT STARTED**.

## 2026-12-25 — Build 003 candidate integrated (`ed6d0be`) and awaiting independent verifier

- **Wave 2 integrated onto `main` at `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c`** (zero conflicts; order `agent1-w2 → agent4-w2`):
  - `agent1-w2`: `9751794` (`b11ddc4 → f82627d`) — `CollectorCoordinator.kt`, `HomeActivity.kt`, `LauncherScreen.kt` (minimal collector controls + `L2` wording), `AppLaunch.kt`, `CatalogueTracker.kt`, `UsageImportLogic.kt` (per-batch `inStreamClockJump` fix), `UsageImportChecks.kt`, `AndroidManifest.xml` (`PACKAGE_USAGE_STATS`, `REFLECT Data Collector`, EOF newline `L3`), `app/build.gradle.kts` (`versionCode=3`, `versionName="003"`).
  - `agent4-w2`: `ed6d0be` (`54be5ce → da7908d`) — `CollectorIntegrationChecks.kt` and Build 003 supervised C12 owner procedure (`Steps 1–8`, 12/12 shell blocks passed `bash -n`).
- **Build 002 APK backup:** Preserved byte-for-byte outside Git in `/home/muzammilck/.gemini/antigravity/brain/89bec474-1c59-41f2-a098-3558cc6f50e3/scratch/build002-app-debug.apk` (SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`) prior to assembling Build 003.
- **Integrated Build 003 checks on `ed6d0be`:**
  - Offline `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug` → `BUILD SUCCESSFUL in 1m 31s` (`22` executed, `23` up-to-date; pre-existing `platform-tools` warning).
  - Fresh `app/build/reports/lint-results-debug.txt` (`23:47:21`) → `0 errors, 13 warnings` (only pre-existing categories; `0` new warnings in collector code; `L4` resolved).
  - All **7** standalone JVM suites passed via cached JDK 17: `HomeSessionChecksKt` PASS, `LauncherScreenChecksKt` PASS, `SelectionChecksKt` PASS (10 checks), `CollectorStorageChecksKt` PASS (7 checks), `UsageImportChecksKt` PASS, `CatalogueChecksKt` PASS (7 checks), `CollectorIntegrationChecksKt` PASS (5 checks). `:app:testDebugUnitTest` executes `0` JUnit tests (no JUnit dependency).
  - Build 003 APK (`app/build/outputs/apk/debug/app-debug.apk`, `2,722,442` bytes, `23:46:21`): SHA-256 `2ee6e54b9a6612d567dba037eabb81db867700afa1f43c7d6b865cc3a0f15788`; `apksigner verify --verbose` v2 valid (1 signer); `aapt2 dump permissions` shows ONLY `android.permission.PACKAGE_USAGE_STATS`; `badging` confirms `com.reflect.launcher`, `versionCode=3`, `versionName=003`, `sdkVersion=30`, `targetSdkVersion=35`, label `REFLECT Data Collector`; `xmltree` confirms `<queries>` (`MAIN`+`LAUNCHER` only outside `<application>`), `allowBackup=false`, single exported `singleTask` `HomeActivity` (`enableOnBackInvokedCallback=false`), zero services/static receivers/providers.
  - Static check: zero actual `WorkManager`, `JobScheduler`, `AlarmManager`, network, or `QUERY_ALL_PACKAGES` usage (grep matched doc/UI disclaimer text only). `Log.i` appears only in `ProbeLog.kt` and `AppLaunch.kt`.
- **Limits / unrun checks:** Zero Android runtime, Robolectric, emulator, or C12 execution yet (`SQLiteOpenHelper`, `UsageStatsManager`, `LauncherApps.Callback`, SAF export, `HomeActivity` UI wiring). Build 003 `B03-01`–`B03-12` remain `PENDING`. Build 002 `C12-08`–`C12-19`, safety-skipped `C12-20`, `F3`/`F6`/`F7`/`F8`, provisional `F2`, and unverified OEM Recents/SystemUI/permission-dialog component IDs remain carried to Build 004. Note transient in-flight lambda references in `HomeActivity.kt:49-51, 100-102, 126-128` release on completion (no permanent retention).

### Fresh external verifier assignment — Build 003 candidate (completed — BLOCKED)

Use a fresh read-only reviewer who did not author Wave 1 or Wave 2 code. Work read-only in `/home/muzammilck/Projects/reflect`. Review candidate `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` against closed Build 002 `649d5791b622df12c2b24921abf6d02799beceaa` and APK SHA-256 `2ee6e54b9a6612d567dba037eabb81db867700afa1f43c7d6b865cc3a0f15788`. Read `docs/STATE.md`, `AGENTS.md`, `docs/spec.md` (§§1, 3, 4, 5, 7, 8), `docs/context.md`, and `docs/build003/agent{1..4}/TASK.md`.

Inspect actual code, diffs, APK, lint report, and standalone checks: (1) scope, zero new dependencies, zero unapproved permissions/services/receivers/network/polling (`PACKAGE_USAGE_STATS` + targeted `MAIN`+`LAUNCHER` `<queries>` only); (2) `F1`/`F2`/`F4`/`F5` fixes and durable `processRunId` IDs; (3) SQLite Schema v1, `event_elapsed_realtime_ms == null`, `INSERT OR IGNORE` dedup, RFC-4180 CSV + SHA-256/row-count parity; (4) per-batch `inStreamClockJump` fix, overlapping dedupKey, verified-only exclusions (no guessed OEM IDs), lock/unlock persistence; (5) catalogue `GAP` safety (no false `REMOVED`), zero-future-leakage reconstruction, serialized `catalogue_seq`; (6) `CollectorCoordinator` / `HomeActivity` / `LauncherScreen` / `AppLaunch` wiring (zero UI-thread I/O, no permanent Activity leak, pure alphabetical list, recovery intact, zero inventory logs, SAF export safety); (7) `B03-01`–`B03-12` + Steps 1–8 owner procedure (`bash -n`, broken-power-button safety, privacy, carryover honesty); (8) APK hash, v2 signature, permissions, badging, `xmltree`, fresh lint (`0 errors, 13 warnings`), and all 7 standalone JVM suites. No edits, commits, APK overwrites, device commands, network, or raw capture access. Return severity, file/line, evidence, unrun checks, and recommendation on supervised C12 Build 003 readiness. Do not approve gates, advance builds, or start collection.

## 2026-12-26 — Codex independent review of Build 003 (`ed6d0be`): BLOCKED; Wave 3 authorized

- **Verdict:** **BLOCKED** — 6 High (`V01`–`V06`), 4 Medium (`V07`–`V10`), plus 4 additional evidence limitations. All verified independently in source against candidate `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` (state record `0e49dfc`, APK SHA-256 `2ee6e54b9a6612d567dba037eabb81db867700afa1f43c7d6b865cc3a0f15788`). Candidate APK and all 13 prior sibling worktrees preserved intact.
- **Confirmed findings:**
  - `V01` (High, `CollectorCoordinator.kt:115-148, 275-343`): previous-app context resolved only at entry using prior imports; subsequent manual imports never reconcile earlier sessions.
  - `V02` (High, `CatalogueLogic.kt:293, 392-411`): `reconstructAtWallMsWithStatus` picks `latestSeqAtOrBefore` then replays all earlier seqs, leaking out-of-order future batch `(2, 300, B)` at `atWallMs = 200`.
  - `V03` (High, `CatalogueTracker.kt:290-316`, `CatalogueLogic.kt:256-262`): skipped unreadable `componentName` leaves profile `readSucceeded = true`, causing false `REMOVED`.
  - `V04` (High, `UsageImporter.kt:186-218`, `CollectorCoordinator.kt:278-294, 346-355`): `partial` import advances retry watermark to full requested end time without retry.
  - `V05` (High, `CollectorStore.kt:306-318`, `CollectorCoordinator.kt:158-180`, `UsageImportLogic.kt:468-492`): SQL `WHERE event_wall_ms <= ?` strips future events before `inStreamClockJump` detection, hiding `[300, 150]` around `homeEntry = 200`.
  - `V06` (High, `AppLaunch.kt:38-41, 53-55`, `Selection.kt:33-41`, `docs/build003/agent4/TASK.md:267, 303`): `appTap` Logcat line logs full `component=` and `userSerial=`, directly conflicting with the owner's stop condition prohibiting package names in Logcat.
  - `V07` (Medium, `CollectorCoordinator.kt:115-128`, `CatalogueTracker.kt:220-226, 272-329`): session `catalogue_seq` uses latest async sequence (not bounded by `entryWallMs`), and scan timestamps precede enumeration.
  - `V08` (Medium, `CsvExporter.kt:186-216, 296-339`, `CollectorCoordinator.kt:393-408`): SHA-256 hashes intended chunks only; `verifyExportParity` accepts discarded streams and fabricated 64-zero digests.
  - `V09` (Medium, `ProbeLog.kt:85, 136-137`, `AppLaunch.kt:55, 146-153, 190-195`, `CollectorCoordinator.kt:335`): synchronous `Settings.Global.getInt` / `UserManager.getSerialNumberForUser` IPC on UI thread; `insertUsageImportBatch` bypasses `writerExecutor`.
  - `V10` (Medium, `CollectorCoordinator.kt:277-294`, `UsageImportLogic.kt:544-554`, `docs/build003/agent4/TASK.md:92`): `B03-03` requires overlap and unqueried-gap tests, but UI always starts exactly at previous end.
  - Additional limitations: (a) `importAvailable` counts failed/denied rows; `hasUnverifiedExclusions` discarded; (b) `HomeActivity.kt:67-69` clears boundary listener before `probe.unregister()`; (c) `CollectorIntegrationChecks.kt:589-609, 729-744` omits 2 claimed clock-jump rows and manually supplies enrichment; (d) `HomeActivity.kt:131-138` SAF picker lacks `EXTRA_LOCAL_ONLY` hint.
- **Correction Wave 3A (baseline `09611ca2e0e502177a3811692a471912b1a54b99`, parallel, strictly disjoint, compiles standalone against `ed6d0be`, all 4 worktrees verified clean via `cmp`):**
  - `agent1-w3` (`reflect/build003/agent1-w3`, `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent1`): `V06`, `V09` UI-thread IPC in `ProbeLog`/`AppLaunch`, `HomeActivity` unregister order + `EXTRA_LOCAL_ONLY`, `SelectionChecks.kt`, `HomeSessionChecks.kt` (`docs/build003/agent1/TASK.md`).
  - `agent2-w3` (`reflect/build003/agent2-w3`, `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent2`): `V08` real read-back RFC-4180 + SHA-256 verification, `V09` single-writer `insertUsageImportBatch`, `V05`/`V04`/`V01`/`V07` store APIs, `CollectorStorageChecks.kt` (`docs/build003/agent2/TASK.md`).
  - `agent3-w3` (`reflect/build003/agent3-w3`, `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent3`): `V02` out-of-order batch exclusion, `V03` `skippedEntryCount` `GAP` safety, `V07` post-enumeration scan timestamps, `CatalogueChecks.kt` (`docs/build003/agent3/TASK.md`).
  - `agent4-w3` (`reflect/build003/agent4-w3`, `/home/muzammilck/Projects/reflect-worktrees/build003-wave3-agent4`): `CollectorIntegrationChecks.kt` fixture reconciliation + `V05` unfiltered check; `B03-01`–`B03-12` + Steps 1–8 procedure reconciliation for `V01`/`V04`/`V06`/`V08`/`V10` (`docs/build003/agent4/TASK.md`).
- **Blocked Wave 3B (`agent1-w3b`, no branch/worktree yet):** wire `CollectorCoordinator.kt` (+ pure-Kotlin `CollectorCoordinatorLogic.kt` + `CollectorCoordinatorChecks.kt`), `HomeActivity.kt`, `LauncherScreen.kt` (`"Re-import last 1h"`), and `CollectorIntegrationChecks.kt` real read-back verification against integrated Wave 3A (`V01`, `V04`, `V05`, `V07`, `V08`, `V09`, `V10`, `importAvailable`, `hasUnverifiedExclusions`, cached `bootCount`/`userSerial`), rebuild fresh Build 003 candidate APK, run all 8 JVM suites, and submit to Codex for independent reverification.
- No orchestrator implementation performed. Collection clock: **NOT STARTED**.

## 2026-12-26 — Build 003 Wave 3A integrated (`6a38b16`) and Wave 3B prepared

- **Wave 3A merged `--no-ff` onto `main` at `6a38b1604851c5aefc3578c4de35049e52d7fd19`** (zero conflicts; order `1 → 2 → 3 → 4`):
  - `agent1-w3`: `e703478` (`72e889b → 8622e35`) — `V06` (`Selection.kt` removes `component=`/`userSerial=` from Logcat), `V09` (non-blocking providers in `ProbeLog`/`AppLaunch`), `HomeActivity` unregister order + `EXTRA_LOCAL_ONLY`.
  - `agent2-w3`: `3af5a34` (`ff9b866 → 7ccbd1f`) — `V08` (streaming RFC-4180 + SHA-256 read-back verification in `CsvExporter` + `exportAllCsvVerified`), `V09` (`submitSync` single-writer `insertUsageImportBatch`), `V05`/`V04`/`V01`/`V07` store APIs.
  - `agent3-w3`: `21fb901` (`284900e → 665499c`) — `V02` (per-batch `effectiveWallMs <= atWallMs` filtering + `outOfOrderFutureBatchExcluded`), `V03` (`skippedEntryCount` `GAP` safety), `V07` (post-enumeration scan timestamps).
  - `agent4-w3`: `6a38b16` (`bee9413 → 8725f58`) — `CollectorIntegrationChecks.kt` honest clock-jump fixture parity + unfiltered `V05` check; `B03-01`–`B03-12` + Steps 1–8 procedure aligned (`15/15` `bash -n` OK).
- **Integrated Wave 3A checks on `6a38b16`:** Offline `./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugKotlin :app:compileDebugUnitTestKotlin :app:lintDebug` passed (`BUILD SUCCESSFUL in 1m 33s`, 11 executed / 16 up-to-date; `:app:assembleDebug` skipped so preserved candidate APK `2ee6e54b...` remains untouched). Fresh `lint-results-debug.txt` (`08:03:03`): `0 errors, 13 warnings`. Six unaffected standalone JVM suites passed: `HomeSessionChecksKt` PASS, `LauncherScreenChecksKt` PASS, `SelectionChecksKt` PASS (11), `CollectorStorageChecksKt` PASS (8), `UsageImportChecksKt` PASS, `CatalogueChecksKt` PASS (9). `CollectorIntegrationChecksKt` awaits Wave 3B read-back update.
- **Extra `V01` edge case caught during Gate B review:** `CollectorStore.querySessionsForContextReconciliation()` skips `context_status = 'resolved'`, which would miss `Import A → open B → return Home (resolves stale A) → Import B`. Assigned to Wave 3B (`agent1-w3b`) to widen reconciliation by `fromEntryWallMs`.
- **Wave 3B dispatch:** Contract added at `2eede43749b309a7c0b5d04efa795042c0b46099` (single writer `agent1-w3b`, branch `reflect/build003/agent1-w3b`, worktree `/home/muzammilck/Projects/reflect-worktrees/build003-wave3b-agent1`, verified clean via `cmp`). Prior worktrees remain intact. Stopped at **`AWAITING_WORKER_HANDOFFS`**. Collection clock: **NOT STARTED**.

## 2026-12-26 — Build 003 Wave 3B integrated (`e2db87b`) and awaiting Codex reverification

- **Wave 3B merged `--no-ff` onto `main` at `e2db87b8b7ceb732835b91f9af0559ca962866cb`** (zero conflicts; `agent1-w3b` commits `4977af0 → a6f7450`):
  - `CollectorStore.kt` (widened `querySessionsForContextReconciliation(fromEntryWallMs)` for `V01` stale-`'resolved'` edge case), `CollectorCoordinatorLogic.kt` (new pure Kotlin), `CollectorCoordinator.kt` (`V01`, `V04`, `V05`, `V07`, `V08`, `V09`, `V10`, `hasSuccessfulOrPartialImport()`, `unverifiedExclusions` gap merge, cached `bootCount`/`userSerial` passed to `CatalogueTracker`), `HomeActivity.kt` (cached providers + `onImportUsageOverlap1h`), `LauncherScreen.kt` (`"Re-import last 1h"`), `CollectorCoordinatorChecks.kt` (new), `CollectorIntegrationChecks.kt` (real UTF-8 read-back parity + `V02`/`V03`/`V08` full-pipeline checks).
- **Preserved prior APKs (outside Git in conversation `scratch/`):**
  - Build 002 (`649d579`): `build002-app-debug.apk`, SHA-256 `2fe8362a7b51e997299fa8a204ef443326b986bab25fe79c13a2a7c8340209cd`.
  - Blocked Build 003 (`ed6d0be`): `build003-ed6d0be-app-debug.apk`, SHA-256 `2ee6e54b9a6612d567dba037eabb81db867700afa1f43c7d6b865cc3a0f15788`.
- **Integrated checks on `e2db87b`:**
  - Offline `./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug` → `BUILD SUCCESSFUL in 56s` (`14` executed, `31` up-to-date; pre-existing `platform-tools` cache warning).
  - Fresh `app/build/reports/lint-results-debug.txt` (`08:18:09`) → `0 errors, 13 warnings` (pre-existing categories only; `0` new warnings).
  - All **8** standalone JVM suites passed via cached JDK 17: `HomeSessionChecksKt` PASS, `LauncherScreenChecksKt` PASS, `SelectionChecksKt` PASS (11 checks), `CollectorStorageChecksKt` PASS (8 checks), `UsageImportChecksKt` PASS, `CatalogueChecksKt` PASS (9 checks), `CollectorCoordinatorChecksKt` PASS (6 checks), `CollectorIntegrationChecksKt` PASS (9 checks). `:app:testDebugUnitTest` executes `0` JUnit tests (no JUnit dependency).
  - Corrected Build 003 APK (`app/build/outputs/apk/debug/app-debug.apk`, `3,142,090` bytes, `08:17:33`): SHA-256 `e621ac2d5f3cb91a3e7ddc89f1c76df923eb780ba08ef5b20bb3fb0c4b6820cb`; `apksigner verify --verbose` v2 valid (1 signer); `aapt2 dump permissions` ONLY `android.permission.PACKAGE_USAGE_STATS`; `badging` `com.reflect.launcher`, `versionCode=3`, `versionName=003`, `sdkVersion=30`, `targetSdkVersion=35`, label `REFLECT Data Collector`; `xmltree` `<queries>` `MAIN`+`LAUNCHER` only outside `<application>`, `allowBackup=false`, single exported `singleTask` `HomeActivity` (`enableOnBackInvokedCallback=false`), zero services/static receivers/providers.
  - Static checks: zero `Settings.Global`/`UserManager`/`getSerialNumberForUser` in `ProbeLog.kt`/`AppLaunch.kt`; zero `component=`/`userSerial=` in `Selection.kt`.
- **Unrun / limits:** Zero Android runtime, Robolectric, emulator, or C12 tests yet. Note cold-start timing: `cachedBootCount()`/`cachedUserSerial()` return `null` until the first background `refreshDeviceCaches()` finishes (honest unknown, never blocking UI or fabricating `0`). Build 003 `B03-01`–`B03-12` remain `PENDING`. Build 002 `C12-08`–`C12-19`, safety-skipped `C12-20`, `F3`/`F6`/`F7`/`F8`, provisional `F2`, and unverified OEM Recents/SystemUI/permission-dialog IDs remain open for Build 004.

### Fresh independent reverification assignment — corrected Build 003 candidate (completed — BLOCKED at `e2db87b`)

Codex read-only reverification of candidate `e2db87b8b7ceb732835b91f9af0559ca962866cb` against blocked Build 003 `ed6d0be8a096052f1fb8c6d5e633e80a231ab48c` (and closed Build 002 `649d5791b622df12c2b24921abf6d02799beceaa`). APK `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `e621ac2d5f3cb91a3e7ddc89f1c76df923eb780ba08ef5b20bb3fb0c4b6820cb`.

Re-verify every prior finding (`V01`–`V10` + 4 additional limitations) with adversarial read-only probes:
- `V01`: stale `'resolved'` `Import A → open B → return Home → Import B` reconciliation, `pendingImport`/`missingUsageAccess`/`noPriorRealApp` updates, `unverifiedExclusions` gap merge, and `hasSuccessfulOrPartialImport()` ignoring failed/denied rows.
- `V02`: exact repro `(1,100,A), (2,300,B), (3,150,C)` at `atWallMs=200` → `[A, C]`, `okWithGaps`, `outOfOrderFutureBatchExcluded`, zero leak of `B`.
- `V03`: `skippedEntryCount > 0` (normal + `forceSnapshot=true`) emits `GAP`, zero false `REMOVED`.
- `V04`: `partial`/`failed`/`permissionDenied` never advance watermark (`status = 'success'` only).
- `V05`: `queryAllUsageEventsForContext()` unfiltered path + `[300,150]` around `homeEntry=200` → `clockJump`, `prevAppAgeMs=null`.
- `V06`: `Selection.kt` / compiled DEX contain NO `component=` or `userSerial=` in Logcat `appTap` output while SQLite `launch_events` retains full identity.
- `V07`: entry-bounded `catalogue_seq` via `reconstructAtWallMsWithStatus` + post-enumeration scan timestamps.
- `V08`: `CsvExporter.verifyWrittenStream` / `parseRfc4180RecordCount` / `exportAllCsvVerified` reject discarded streams, fabricated 64-zero digests, corrupted bytes, and wire SAF read-back URIs after `Writer` close.
- `V09`: zero synchronous `Settings`/`UserManager` IPC on UI thread in `ProbeLog`/`AppLaunch`; all SQLite writes routed through `reflect-collector-db` (`submitSync` / `enqueue*`); cold-start `null` cache honesty.
- `V10`: `"Re-import last 1h"` (`OVERLAP_1H`), 24h incremental cap (`unqueriedGap`), and `B03-01`–`B03-12` / Steps 1–8 alignment (`15/15` `bash -n`, `EXTRA_LOCAL_ONLY` hint + local-only procedure warning, `probe.unregister()` before clearing `onBoundaryEvent`).
- Check APK hash, v2 signature, permissions, badging, `xmltree`, fresh lint (`0 errors, 13 warnings`), all 8 standalone JVM suites, scope/zero new deps, privacy, and clean worktrees. No edits, commits, APK overwrites, device commands, network, or raw capture reads. Return severity, file/line, evidence, unrun checks, and supervised C12 readiness verdict.

## 2026-12-26 — Build 003 final correction and integration

The owner transferred lead orchestration and integration from Gemini Helium to Codex in the “Build 003 Final Correction and Integration” instruction. Following the blocking review of `e2db87b8b7ceb732835b91f9af0559ca962866cb`, the owner explicitly excepted only these six corrections, related tests, integration and documentation from AGENTS.md's worker rule for one cycle. Codex authored them directly on `main` from state-only HEAD `50f6e62b599d7e0c753569c489d9804398813428`, without a new worker wave. Candidate `bddea9f991bd3a3894dfc2eea0060590a167d921` requires a different verifier. No gate passed.

### Changes and reproducible evidence

- **High V05.** Before SQLite deduplication, `UsageImportLogic` adds a semicolon-delimited `clockJump:backwardMs=H>L` token to `import_log.gap_notes` for each adjacent backward step in original stream order. For granted access, use the union of `L <= entry_wall_ms < H` over successful and partial batches alongside the within-batch event check. Both entry and post-import resolution read this evidence. A partial [300] then retry [300,150] leaves separate batches after `INSERT OR IGNORE` (retry raw 2, inserted 1, deduplicated 1). Entry 200 retains event 150 with `clockJump` and null age. Entry 310 resolves with age 10. Tests also cover both endpoints and disjoint windows.
- **High V07.** `CatalogueLogic.reconstructForEntry` uses whole batches from `catalogue_history` bounded by Home entry wall time and elapsedRealtime on the same known boot. A at (wall 100, elapsed 100), entry (200,200), B at (150,300) yields sequence 1 with A only. An absent comparable INITIAL, unknown entry boot or incomparable wall-eligible batch yields null `catalogue_seq` and `catalogueTimeUncertain` in `home_sessions.gap_flag`. Reconciliation clears stale links. A cold entry stays unknown even after cache warmup. A cross-boot baseline can therefore leave later sessions unlinked.
- **Schema v1 / export v1.** All five §7 headers, columns, SQLite DDL, versions and deduplication keys are unchanged. The new note and flag above use existing exported fields. No private-only timing evidence or spec amendment. Lab can replay the timing decisions from the exported rows. Do not infer missing endpoints from older count-only notes or assign elapsed times to historical usage events.
- **Medium B03-01 and fixture.** Access denied gives `missingUsageAccess` even before an import. Granted with no usable import gives `pendingImport`. The host check verifies the early denied export, then `noPriorRealApp` after the partial import and the retry result above. `CollectorIntegrationChecks` removed supplied enrichment, calls production resolution and checks the first entry at 12000 against event 11500 with null age and `clockJump`. Both fixtures parse written CSVs and recompute context, catalogue and required gap flags under the synthetic access state.
- **Low receiver and procedure.** A failed unregistration emits a Gap while locked, alongside exactly one lock exit for an active visit. Checks cover keyguard, device and both, with and without an open visit. Agent 4's procedure now covers eight suites plus the host check, early local-only export, `verified=true` after read-back, bounded catalogue links and recovery. All 15 fenced sh blocks passed `bash -n` individually (syntax only). All 12 B03 scenarios remain pending across Steps 1–8.

### Offline checks on the candidate

Before assembly, copied the prior APK outside Git to `/home/muzammilck/.cache/reflect-build001/archive/build003-e2db87b-app-debug.apk`. Byte comparison passed. Its SHA-256 remained `e621ac2d5f3cb91a3e7ddc89f1c76df923eb780ba08ef5b20bb3fb0c4b6820cb` after assembly.

```sh
export CACHE="$HOME/.cache/reflect-build001"
export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"
./gradlew --offline --no-daemon --max-workers=2 :app:assembleDebug :app:compileDebugUnitTestKotlin :app:lintDebug
```

Build succeeded. Also ran the same command with `:app:lintReportDebug --rerun` appended to force a fresh report. `app/build/reports/lint-results-debug.txt` at 15:25:15 IST had 0 errors and 13 warnings (9 SetTextI18n, one each AndroidGradlePluginVersion, DataExtractionRules, MissingApplicationIcon, UnusedAttribute). Gradle warned that platform-tools is missing. No JUnit execution or credit for `:app:testDebugUnitTest`.

All eight standalone suites and the extra persistence check passed on cached Corretto 17.0.21.1. From the repo with the above environment, the following uses compiled classes. The host was prepared separately with `"$JAVA_HOME/bin/javac" -cp "$cpbase" -d "$host" $(find app/src/test/host -name '*.java')` after defining the paths below.

```sh
set -e
cpbase="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$(find "$GRADLE_USER_HOME/caches" -name kotlin-stdlib-2.0.21.jar | head -1)"
host="$CACHE/build003-sqlite-eLPbyqRM/host"
for suite in HomeSession LauncherScreen Selection CollectorStorage UsageImport Catalogue CollectorCoordinator CollectorIntegration; do
  "$JAVA_HOME/bin/java" -XX:-UsePerfData -cp "$cpbase" "com.reflect.launcher.${suite}ChecksKt"
done
"$JAVA_HOME/bin/java" -XX:-UsePerfData -cp "$host:$cpbase" CollectorPersistenceHost
```

- **Synthetic limits.** The host runs production `CollectorStore` SQL, reconciliation and verified five-file export with JDK-only Android stand-ins, Python standard-library SQLite in memory, and closed in-memory writers. The first harness run opened the DB via a summary read and tripped its writer assertion. It now queues the normal `processStart` gap first and retains the assertion. This checks the startup sequence, not arbitrary first-reader initialization, Android framework behavior or actual SAF. No new app dependency.
- **APK.** `sha256sum app/build/outputs/apk/debug/app-debug.apk` returned `c288f7ccfe6ac84402722455b2d5e4913681218747972898dce845df379ecab1` (3,142,078 bytes). Build-tools 34.0.0 `apksigner verify --verbose` passed v2 with one signer. `aapt2 dump permissions`, `badging` and `xmltree --file AndroidManifest.xml` showed only PACKAGE_USAGE_STATS, com.reflect.launcher 3/003, REFLECT Data Collector, min 30 / target 35, MAIN+LAUNCHER queries outside application, allowBackup=false, sole exported singleTask HomeActivity with MAIN+HOME+DEFAULT and zero services, static receivers or providers.
- **Privacy and scope.** Source and `dexdump -d` inspection found no target package, class, label or serial in ReflectHome appTap output (`hasTarget` boolean). Identity remains in local launch rows. Host runner and subprocess code are absent from DEX. Staged paths and notes reviewed, `git diff --check` clean, all 18 sibling worktrees preserved and clean. No Gradle, manifest, spec, context or permission changes. No raw capture access, network, device commands, APK, device serial, CSV or raw log commits.
- **AWAITING_VERIFIER.** No Android runtime, emulator, C12 or collection evidence. Pending owner-supervised B03-01–B03-12 after independent review and explicit authorization. Carry over Build 002 C12-08–C12-19, provisional F2, F3/F6/F7/F8, ordering ties and unverified OEM IDs. C12-20 remains skipped for safety due to the broken power button. No Build 004 or Experiment 001 start.

### Fresh non-Codex independent verifier assignment — completed, accepted by owner

> Independently review Build 003 read-only in `/home/muzammilck/Projects/reflect`. You must be a fresh non-Codex verifier who did not author this candidate. Verify `bddea9f991bd3a3894dfc2eea0060590a167d921` against `e2db87b` (pre-correction state `50f6e62`) and APK SHA-256 `c288f7ccfe6ac84402722455b2d5e4913681218747972898dce845df379ecab1`. Read STATE, AGENTS, spec §§1,3,4,5,7,8, context and all four Build 003 tasks. Recheck the preceding V01–V10 assignment and four limitations, then adversarially probe the six findings above, especially split-batch retries, rollback, unknown/cross-boot links, denied access, export-only timing replay and locked receiver failure. Run the eight cached JVM suites and cached host check above without recompiling. Check lint evidence, APK signature/manifest, DEX privacy, procedure syntax, scope and worktrees. No edits, commits, builds, APK replacement, network, raw capture access, adb/device commands, gate approval or collection. Report severity, exact file/line, evidence, unrun checks and a supervised C12 readiness recommendation.

## 2026-12-26 — Supervised Build 003 C12 validation

- The owner reported and accepted the fresh independent readiness result for the exact candidate and hash above, and authorized supervised C12 testing only. The one-cycle implementation exception has ended. Build 004 must correct permanent catalogue unlinking after reboot or unknown boot identity before collection. Carry over the other outstanding limits recorded above, including Build 002 C12-08–C12-19. C12-20 remains skipped for safety. Software lock and double-tap wake only.
- Preflight found one authorized RMX2189, Android 11/API 30, installed 002 and stock `com.oppo.launcher/.Launcher`. Owner confirmed Realme UI 2.0, 3 GB, gesture navigation and safe lock/wake. Before installation, `HOME_SETTINGS` opened the picker. Owner saw stock selected and returned to stock, but a resolver check reported REFLECT. Stopped before install, reopened the picker and had the owner explicitly select System Launcher. Owner confirmed stock visually. Four stock resolver checks and remote pidof exit 1 with empty PID and completion marker confirmed recovery.
- B03-12 APK audit passed. SHA-256 matched again immediately before install, v2 verified, only PACKAGE_USAGE_STATS, targeted MAIN+LAUNCHER queries outside application, allowBackup=false, one exported singleTask HomeActivity, no static receivers, services or providers. Two further stock checks passed. `adb install -r` succeeded, installed 3/003 confirmed and stock still resolved. No rebuild or data clearing.

- Started tag-filtered capture in a new private local directory outside Git (700/600, two buffered lines excluded). Owner selected REFLECT, reported smooth scrolling, Back and reachable controls. Resolver agreed. No selection from controls or Back observed. B03-01 passed with repeated manual taps confirmed. Four denied attempts, each zero raw, inserted and deduplicated with explicit gap. Two sessions showed missingUsageAccess and blank prior fields. Owner confirmed local SAF read-back success before grant. Five headers and record widths matched, no usage rows. B03-04 initial batch contained 64 sorted launchable identities at sequence 1. B03-06 observed one profile, one duplicate-label group, distinct correctly formed IDs, no unknown serial. The session preceding the first scan had no link and an explicit timing gap.

- B03-02/03. The first overlap and follow-up were still denied. The owner enabled access manually via Android Usage access settings and ADB confirmed the grant. The next local export showed seven denied attempts in total, then successful 24h import (3695 raw, 3695 inserted) and successful one-hour overlap (151 raw, 2 inserted, 149 deduplicated). All 3697 keys distinct, raw counts balanced, historical elapsed fields empty. No partial/failed query or actual >24h interval occurred.
- B03-05/07/08. Catalogue unchanged across returns. No disposable test app available, so install/rename/remove deltas and profile failure untested. One requested selection matched its historical identity, session and subsequent previous app. Both initially denied sessions reconciled. All six sessions matched their latest eligible resumed event with correct nonnegative ages and zero Home substitutions. Owner used software lock and double-tap wake. The lock exit and next entry retained the same prior event with increased age. OEM component exclusions remain unverified.
- B03-11. Android rejected `am kill com.reflect.launcher` with a KILL_BACKGROUND_PROCESSES permission denial while Settings was confirmed foreground. PID unchanged, prescribed kill test **BLOCKED**. Owner separately authorized persistence testing across stock Home shutdown and one short restart. Despite the initial visual report, repeated resolver checks returned REFLECT. Reopened HOME_SETTINGS. After explicit System Launcher selection, owner visual confirmation and repeated stock checks, remote pidof returned 1, no PID, completion marker and stock resolver. No force-stop needed.

- Separate restart check passed. After owner reselected REFLECT, PID and process-run ID both changed. Older events, launches, catalogue rows, import logs and closed session exits survived. Session, selection and import IDs were unique within their own namespaces across both runs. New incremental import began at the successful overlap's end and added 32 events. This does not exercise abrupt process death.
- B03-09/10. Three local SAF snapshots of five files each. Owner confirmed final `verified=true` and `writeErrors=0`. Independently parsed the actual exported UTF-8 CSVs with strict CSV parsing, checked headers, field counts, CRLF, empty null fields, Unicode and import counts. Final snapshot had 3729 unique usage events, 9 sessions, 2 launches, 64 catalogue rows and 10 import attempts. Both launches matched their catalogue identities and subsequent prior apps. All 9 contexts matched the latest eligible exported event and age. Eight catalogue links were temporally comparable, one pre-scan entry was unlinked with a gap. Counts describe the export instant. Actual DB-vs-SAF parity evidence is the app's verified read-back. No separate live DB dump.
- B03-12. Owner explicitly restored System Launcher and confirmed stock visually. Repeated `com.oppo.launcher/.Launcher` results, empty PID output, `REMOTE_PIDOF_STATUS=1` and ADB completion marker confirmed shutdown. Scoped capture stopped. Owner disabled Usage access and returned Home. App-op denied and final stock/shutdown checks confirmed again. Both tap lines used `hasTarget=true`. No target identity fields or missing stop flags seen across 116 fresh diagnostics. No reboot, physical power button, force-stop or personal app change.
- Privacy. Three original SAF sets remain in the owner's local internal-storage test folder. Android emulated storage retained 770/660 after chmod. The separate private validation directory outside Git holds notes, scoped diagnostics and all 15 CSV copies with verified 700/600 modes. Each copy's SHA-256 matched its phone original. No raw evidence or serial in Git.

### Build 003 physical evidence for owner review

| Check | C12 result | Limit or carryover |
|---|---|---|
| B03-01 | PASS for denied access | Granted-before-first-import pending state was not separately captured. |
| B03-02 | PASS for granted import | Partial and failed query branches unobserved. |
| B03-03 | PASS for overlap and successful cursor continuity | No physical interval over 24 hours. |
| B03-04 | PASS | One initial batch, no preceding GAP. |
| B03-05 | PARTIAL | No-op passed. Deltas and failed-profile behavior still require a safe fixture. |
| B03-06 | PASS for observed identities | No secondary, unknown-serial or missing-label case demonstrated. |
| B03-07 | PASS | No device clock rollback induced or observed. |
| B03-08 | PARTIAL | Lock persistence passed. Recents, SystemUI and permission-dialog exclusions still need verified component identification. |
| B03-09 | PASS | Local-only SAF export and read-back. Android mode limitation above. |
| B03-10 | PARTIAL | Observed parity, nulls and Unicode passed. No catalogue label with comma, quote or embedded newline in this run. |
| B03-11 | BLOCKED for prescribed kill | Separate controlled shutdown/restart persistence passed. Abrupt death remains open. |
| B03-12 | PASS | APK audit and final recovery confirmed. |

**Stopped for owner review.** Carry these limits into Build 004 alongside the mandatory pre-collection catalogue repair and earlier carryovers. No Build 003 acceptance, Build 004 start or Experiment 001 collection authorized.

## 2026-12-26 — Owner closed Build 003 and authorized Build 004

- The owner accepted Build 003 with the independent readiness result, supervised C12 evidence and all recorded limitations at `0f6c5ab967276cc557cc4e92be2bb6e37dbf3d95`. **8 PASS, 3 PARTIAL (B03-05/08/10), 1 BLOCKED (B03-11)**. Controlled shutdown and restart passed separately. Abrupt process death remains unverified after the OEM permission denial. Stock Home restored, REFLECT stopped, Usage access off at the end of testing.
- Reviewed candidate `bddea9f991bd3a3894dfc2eea0060590a167d921`. Preserved the existing debug APK and made a byte-identical archive at `~/.cache/reflect-build001/archive/build003-bddea9f-app-debug.apk`. `cmp` passed and SHA-256 matched `c288f7ccfe6ac84402722455b2d5e4913681218747972898dce845df379ecab1`. Prior worktrees, validation evidence, local diagnostics and exports remain untouched.
- Build 004 inherits the physical matrix above, Build 002 C12-08–19 and earlier evidence limits, provisional F2, F3/F6/F7/F8, temporal ties, identity, OEM exclusions, export and recovery questions. C12-20 is safety-skipped. No physical power button, reboot, permission bypass or unsafe process manipulation. The owner authorized System Validation only. The additional post-Build 004 Codex audit remains due alongside independent review.

## 2026-12-26 — Build 004 Gate A dispatch prepared

- Created the four listed branches and sibling worktrees at `de345f3751808ecef722e4f51061d45ccd27de7c`. Verified branch, HEAD and clean status for each. Compared the four shared controls and four task records byte-for-byte against the coordination commit. Pairwise writable-path check found no overlap. All 19 prior worktrees remained clean.
- Cached Corretto 17.0.21.1, Android 35, build-tools 34.0.0, Gradle 8.9 and Python 3.15.2 available. Only state and four task records changed. No source, tests, APK build, device run, raw-data access or worker execution during kickoff.
- **AWAITING_WORKER_HANDOFFS.** Resume when the owner provides actual local handoffs or requests inspection of completed branches. Collection remains **NOT STARTED**.

## 2026-12-26 — Owner authorized built-in worker execution

- The owner's follow-up supersedes manual dispatch for these four contracts. Confirmed clean worker HEADs at the common baseline, then dispatched worker 1 `/root/catalogue`, 2 `/root/persistence`, 3 `/root/replay` and 4 in separate Codex task `01a2b32b-b4b6-7601-94ab-829eee1b2ee4`. The fourth uses a separate task because the orchestrator and first three workers occupy all four local collaboration slots. No implementation by the integrator.
- All work remains offline. Device execution, actual measurements, independent verification, owner acceptance and collection remain pending.

## 2026-12-26 — Owner realignment during Build 004

Owner authorized leaner execution, direct engineering and the three collector/UI changes above. Keep scientific gates, privacy and independent verification. Product roadmap and prediction versus intention are in context. Frozen spec unchanged. No collection, device operations or trial authorized here.

At main d1b7554 all four worker branches still pointed at de345f3. Inspected uncommitted drafts in 1–3 (catalogue, persistence, synthetic replay). Missing host entry points and incomplete checks, no completed handoffs. Worker 4 procedure had no recorded changes. This resumed session is taking the lead under the owner's updated direction. Preserve worker trees, integrate scoped snapshots with attribution and finish directly on main. Reconcile procedure with actual controls. Build 003 evidence remains historical. Verified existing APK matches archived bddea9f bytes and recorded digest. Candidate, independent verification, C12 evidence, additional audit and readiness decisions pending.

## 2026-12-26 — Direct Build 004 integration and review

- `3720284` records authorization. `db5d343` preserved 18 scoped draft files from workers 1–3 byte-for-byte (checked with git show and cmp). Original worktrees and uncommitted edits retained. No invented worker completion. Lead completed implementation and fixtures in `22131a9`, and operator procedure and proposed decisions in `ece4c0c`. No new dependencies or future UI. Spec, manifest, Schema v1 and five ordered headers unchanged.
- Confirmed Entry alone requests incremental import on the collector queue and resets Home to the top. Tools exposes all controls and notes. Initial incremental query begins at zero when no success exists (all history Android retains, requiring owner awareness before enabling access). Subsequent incremental queries resume at the first hole after contiguous successes. Partial, failed and denied rows cannot certify coverage. Observed query coverage cannot prove OEM completeness. Old unsupported resolved rows are cleared to pending at process start. Current visits start pending or missing access. Local replay requires continuous successful half-open ranges including previous resume and Home entry, with rollback exclusions below. No inference from a successful query about unreported OEM events.
- Export semantics to review before freeze include `completeSnapshot:N` in catalogue gap_note on every row of a complete replacement, valid same-boot batches with wall ≤ entry and elapsed strictly before entry, `catalogueTimeUncertain` on unsupported links, `ambiguousUsageOrder` on conflicting cross-batch ties and `openAcrossProcessStart` for unclosed visits. Prior session IDs and exits remain distinct. Standalone gaps without attached visits and schema metadata still need separate summary evidence. Confirm five-file sufficiency before collection.
- Initial integration surfaced outdated expectations for recovering from unknown boot and a CSV gap flag, a missing host classpath and a hand-derived rank error (historical AA and Able precede Alpha). Corrected fixtures preserve the separate comparable-label delta and legacy future-only exclusion cases. Reran after changes. No evaluation data.
- Independent read-only review of `22131a9` held for stale context after failed backwards query and missing app after a rollback past a catalogue delta. `129ffdd` splits usage coverage at reversed query intervals and obtains new complete catalogue evidence. Independent recheck passed those cases but reproduced later overlap inserting B@245 into an older visit at 247 when the first observed low was 250. `f006cd8` adds permanent exported `clockJump:backfillMs=H>L` exclusions [L,H) from earlier new resumes after a recorded reversal, with transaction invalidation and a host regression. Keep detected clock changes under owner review. No evidence establishes unobserved wall changes or device event retention.
- C12, measurements, possible short supervised stability trial, real-device exclusions, process evidence, post-validation audit, independent readiness review, owner dispositions and final approval remain pending. Build 003 results are historical only. No trial, experimental analysis or 14-day collection.

## 2026-12-26 — Build 004 offline validation on f006cd8

Reproduce from the integration root using the cached JDK, SDK and Gradle home exports in “Offline checks on the candidate” above. These commands succeeded. Host output was compiled locally in ignored app/build. Do not use the prior Build 003 host.

```sh
./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugUnitTestKotlin :app:assembleDebug :app:lintDebug
cpbase="app/build/tmp/kotlin-classes/debug:app/build/tmp/kotlin-classes/debugUnitTest:$(find "$GRADLE_USER_HOME/caches" -name kotlin-stdlib-2.0.21.jar | head -1)"
host=app/build/validation-host
for suite in HomeSession LauncherScreen Selection CollectorStorage UsageImport Catalogue CollectorCoordinator CollectorIntegration ReplayReference; do
  "$JAVA_HOME/bin/java" -XX:-UsePerfData -cp "$cpbase" "com.reflect.launcher.${suite}ChecksKt"
done
mkdir -p "$host"
"$JAVA_HOME/bin/javac" -cp "$cpbase" -d "$host" $(find app/src/test/host -name '*.java')
"$JAVA_HOME/bin/java" -XX:-UsePerfData -cp "$host:$cpbase" com.reflect.launcher.CatalogueRecoveryChecksKt
for suite in CollectorPersistenceHost CatalogueRecoveryHost ExportReplayHost; do
  "$JAVA_HOME/bin/java" -XX:-UsePerfData -cp "$host:$cpbase" "$suite"
done
```

- Build succeeded (13 executed, 32 up-to-date). Lint analysis ran, report up-to-date, 0 errors and 14 warnings (11 SetTextI18n, DataExtractionRules, MissingApplicationIcon and UnusedAttribute). Cached SDK warns of missing platform-tools. No JUnit credit.
- All ten standalone mains and three host mains passed. Synthetic SQLite with Android substitutes included actual transaction rollback, close/reopen and interrupted reconciliation, stale coverage and ties, seven catalogue batches over nine sessions and verified CSV recovery. Replay exercised 43 rows, ten visits, seven taps, four illustrative eligible selections, six frozen distributions, paired whole-day draws, altered future and rejection cases. No Android runtime or Lab analysis.
- APK `app/build/outputs/apk/debug/app-debug.apk`, 3,242,374 bytes, SHA-256 `0a81e5a010b7ac98bc42416ff987d236e303784290d78750ccca65974a6b4561`. Ran `sha256sum`, cached Build Tools 34 `apksigner verify --verbose`, `aapt2 dump permissions`, `badging`, `xmltree --file AndroidManifest.xml` and `dexdump -d`. V2, one signer, com.reflect.launcher 4/004 min 30 target 35. Only PACKAGE_USAGE_STATS, scoped MAIN+LAUNCHER, backup off, sole exported singleTask HomeActivity, no static receivers/services/providers. DEX spot-check showed hasTarget in tap formatting, component/serial literals only in data class string methods, no host runners. Checked scope, staged diffs and whitespace. No personal data, network, adb or device access.
- Independent verifier rechecked the corrected hash, signature, manifest, selected JVM/host checks and their own adversarial 247/245 probe. It now returns pending with blank prior and age. No remaining blocker found for supervised C12 only. All 20 C12 and 12 B03 identifiers covered in the revised procedure. Four fenced shell blocks passed bash -n individually. No physical checks claimed.
- **Next gate** — obtain explicit owner authorization before any device operation. Prioritize per-visit usage coverage, cost and queued tap/exit persistence under long imports, recovery and interruption evidence, then review any remaining validity risks. Stop and quarantine detected reversals. No reboot or physical power button, no OEM kill retry. Keep all exports local. Owner review of the proposed protocol and open decisions, independent review of readiness, additional audit, freeze and separate final collection approval remain required.

## 2026-12-26 — Owner authorized supervised C12 validation

- Reconfirmed candidate, hash, matching archived 003 signer, v2, manifest and scope. One authorized RMX2189, API 30, 3 GB Realme UI 2.0 gestures, USB powered, Usage access off. Owner confirmed software lock, double-tap wake and external HOME_SETTINGS picker. Explicit stock visual confirmation and repeated com.oppo.launcher/.Launcher checks, remote pidof status 1, no PID and completion marker before install.
- adb install -r succeeded. Installed 4/004, stock verified twice, picker reopened, scoped private capture started outside Git. Excluded two buffered lines. Owner selected REFLECT, matching resolver twice. List and Tools working, owner saw one denied import and zero write errors. Five onNewIntent callbacks in the initial window, one entry, no tap.

### C12 evidence · supervised development data only

- Scoped capture ended unexpectedly after the first three deliberate taps. Stopped, reopened the picker, owner reselected stock. Initial stale resolver then two matching stock checks and confirmed shutdown. Owner saw no crash and confirmed a fourth deliberate tap during the gap. No callback claim for that tap. With explicit owner approval repeated stock, shutdown and picker preflight and resumed with a fresh capture. Distinct process and run, processStart, fresh entry, no reused durable IDs. Both runs reached entry from onCreate in 622 and 860 ms. No abrupt death or reboot performed. No open first-run row to exercise interrupted exit handling.
- First verified export while denied retained 3,729 usage events, 64 INITIAL rows and the prior development records. First new import permissionDenied, zero counts, explicit gap, missingUsageAccess, blank prior and age. Owner manually granted access and app-op confirmed. All seven denied attempts left the cursor unchanged. Automatic catch-up queried 23,047,226 ms (6 h 24 min), inserted 803 events, next automatic query 12,832 ms and 7 events. No manual trigger. The Settings row tap was 9,237 ms after entry and persisted with its exit and the correct next prior. Concurrent execution during catch-up cannot be inferred. No physical interval over 24 h.
- Second verified snapshot had nine new visits across both runs and nine automatic attempts, five new requests. Recomputed all nine previous events and ages from continuous successful coverage including retrospective reconciliation. First active workload added two Settings returns, one requested row and no tool tap. First one-hour retry deduplicated 201/201 with no context changes. On this phone an export snapshot precedes the picker return's new entry. Verify it in a subsequent snapshot.
- Owner approved **analysis decisions only**, recorded in spec §6. Additional operational proposals in agent 4 require review. A private cutoff rehearsal at the second process' first entry isolated three visits and one selection in the second snapshot, with 4,520 earlier usage events and a pre-cut prior to mask. No model scoring or actual experimental cut.

## 2026-12-27 — Gemini Helium Extra handoff

**Pause here. Experiment 001 NOT STARTED.** No repeated or new tests, trial or collection. Main code `f006cd8501de07c425dc91b01dd56d0cb2a1f120`, installed 4/004 from `app/build/outputs/apk/debug/app-debug.apk`, SHA-256 `0a81e5a010b7ac98bc42416ff987d236e303784290d78750ccca65974a6b4561`. See immediately preceding C12 evidence and spec §6 for approved analysis choices.

- **Immediate action — safety recovery only.** At 07:54 IST USB authorized, REFLECT still resolved as Home and GET_USAGE_STATS allowed. No PID returned at that instant, shutdown unconfirmed. Laptop opened HOME_SETTINGS and requested owner reselect System Launcher, press Home, turn off Usage access for REFLECT and confirm stock visually. Await confirmation, then use agent 4 safety card §5 to check stock twice 3 s apart, remote empty PID/status 1 with completion marker, stock again and app-op off. Keep USB attached until confirmed. Never force-stop active Home. Record recovery and remain paused.
- **Evidence preserved locally** in `/home/muzammilck/reflect-build004.5IMW2X0V/` (700/600). Owner-local only. Never transmit raw data to Gemini or other external agents. Keep `notes.txt`, `home{1,2}.log`, `buf{1,2}` exclusions, `pid{1,2}`, `set{1,2,3}/`, matching `.folder` files and paired endpoint files `{grant,idleA,activeA,activeB}{0,1}.*`. Phone originals in `/sdcard/Reflect004/` (770/660). No cleanup.
- **Through set3** all 15 SHA-256 transfers, ordered v1 headers, widths, strict UTF-8/CRLF round trips, IDs, totals and usage multiplicities checked. 4,558 unique events, 22 visits, eight launches, 23 imports, 64 unchanged INITIAL rows, 883,711 bytes. All 12 Build 004 visits matched automatic attempts, continuous prior/age reconstruction and same-boot, strictly earlier elapsed catalogue evidence. Six requested launches linked to historical members, tap → result 41–170 ms. Owner reported smooth Settings returns and scrolling. No isolated render time. Latest active B export owner-reported verified and zero errors, **no fourth laptop copy or independent verification yet**.
- **No commands in flight.** First capture 42048 ended EOF, second 3900 exited 255 with last file update 22:40 IST on Dec 26. Treat missing tail and overnight interval as unobserved development time. Active B job 37475 completed at 22:42 with both endpoints, exit 0. No timer to finish or terminate. Idle B never began. Do not pair a later idle window across the break.

| C12 USB charging, 100 ticks/s | Duration s | CPU s (% one core) | PSS KiB | RSS KiB | DB KiB | Janky / frames |
|---|---:|---:|---|---|---|---:|
| Grant + catch-up + interactions | 62.49 | 12.72 (20.36%) | 153601→53191 | 239897→126207 | 1360→1612 | 27/626 |
| Idle A | 180.34 | 2.40 (1.33%) | 56529→49535 | 130948→114289 | 1616→1616 | 2/189 |
| Active A | 180.43 | 10.74 (5.95%) | 52413→47214 | 118731→102796 | 1616→1636 | 16/700 |
| Active B, unpaired | 180.80 | 10.48 (5.80%) | 50759→48408 | 114212→107410 | 1636→1644 | 18/722 |

Pair A difference +4.62 percentage points. Active B two collector threads combined 1.39 CPU s. Includes reconciliation, manual overlap and export. Automatic import alone and true peaks unknown. Logical DB only, file/WAL stat denied. UID energy, wake and job deltas inconclusive, no daily drain estimate.

**Open when owner resumes** — account for existing fourth export and capture gap first. Review whether additional paired resource evidence is warranted, long-gap queue persistence, lock/unlock, Recents/shade and OEM exclusions, direct switches, rotation/layout, failure and fixture-dependent catalogue/profile/CSV cases. Boot recovery and >24 h coverage have synthetic evidence only. Realme abrupt kill blocked, reboot unsafe. Never retry, bypass or use the power button. Require protocol and data separation review, independent readiness review, owner freeze and separate start approval.

## 2026-12-27 — Build 004 supervised physical validation completed (continuation)

- **State recovered:** `HEAD` `50eb272`, code matches `f006cd8501de07c425dc91b01dd56d0cb2a1f120` unchanged, APK SHA-256 `0a81e5a010b7ac98bc42416ff987d236e303784290d78750ccca65974a6b4561`, installed `4/004`, `userId=10245`, `RMX2189` / Android 11 / API 30 / `60.0 fps` (`720x1600`, density `320`). `activeB` verified intact (`180.80 s`, `10.48 s` CPU / `5.80%`, `1.39 s` collector threads, `18/722` janky frames, DB `1636→1644 KiB`, same `starttime=11861662`, USB charging `61%`, `34.0°C`); kept honestly **unpaired** (no idle pair across overnight break). No code or schema edits.
- **Local evidence preserved (`700/600`):** `/home/muzammilck/reflect-build004.5IMW2X0V/` holds `home{1,2,3}.log`, `buf{1,2,3}`, `pid{1,2,3}`, endpoint files, and six pulled exports `set1`–`set6` (all `30/30` SHA-256 matched vs `/sdcard/Reflect004/`). Zero raw logs, inventories, serials or CSVs in Git.
- **Final `set6` export & replay compatibility:** `5,241` usage events (`0` non-empty historical elapsed, `Asia/Kolkata` `+19800000 ms`), `47` sessions, `19` launches (all `requested`, `41–311 ms` API request time), `67` catalogue rows (**real `ADDED: 3` delta at `seq=2`, `2026-12-27 00:50:03 IST`**), `51` imports (`14` `permissionDenied`, `37` `success`), `1,054,219` bytes total. Byte-identical ordered v1 headers across `set1`–`set6`; strict UTF-8/CRLF/RFC-4180 round trip passed; monotonic growth; unique IDs in all namespaces; `0` balance errors, `0` coverage holes, `0` clock jumps, `0` age/catalogue-link/launch-membership mismatches, `0` policy-v1 context mismatches, `0` same-ms `ACTIVITY_RESUMED` ties, `67/67` unique deterministic tie keys; `0` privacy hits in `home1.log`–`home3.log` (`home3.log`: `260` fresh lines after `buf3=4`). Spec §6 replay check: `days={'2026-12-26': 26, '2026-12-27': 21}`, blocks `{0: 10, 1: 11, 2: 10, 3: 16}`, `19` eligible (`12` unseen), `28` zero-selection visits.
- **Physical matrix (reused + newly verified; `PASS` only where actually executed):**
  - `C12-08` **PASS** (rapid double-tap: `0` duplicate rows, `multi_tap_sessions={}`, paired `appTap`/`launchResult` `96 ms` & `132 ms`).
  - `C12-10` / `C12-11` **PASS** (zero-selection visits retained; 13 + 2 consecutive Home invocations with zero splits and zero extra imports).
  - `C12-12` **PASS** (F4: `homeExit(6, lock)` → `SCREEN_OFF(false,true,true)` → `SCREEN_ON(true,true,true)` no premature entry → `USER_PRESENT(true,false,false)` → `homeEntry(7)` `+101 ms`, prior retained `1216→100538 ms`; plus overnight `6 h 57 m` lock → unlock `age=25,039,981 ms` with automatic `25,038 s` catch-up linking cleanly to `cat=2`).
  - `C12-13` **PASS** (F2/F5: two config rotations, `instanceId 1→2→3`, same `PID 28450`, `changingConfigurations=true isFinishing=false`, `sessionId=9` intact with `ei=1, xi=3`, `receiverDetached` logged; non-config destroy without stop remains untested).
  - `C12-14` / `C12-15` **PASS** (Recents triggers `onStop` → `homeExit(stopped)` → new `homeEntry`; see consequential exclusion finding below).
  - `C12-16` **PASS** (shade pull-down/dismiss emitted no `com.android.systemui` `ACTIVITY_RESUMED`; focus flicker `08:10:35–08:10:37` did not split `sessionId=9`; benign notification tap not executed).
  - `C12-17` **PASS** (`am start -a android.settings.SETTINGS` closed `sessionId=10` `reason=stopped`, zero `appTap`).
  - `B03-01`–`04`, `B03-06`, `B03-07`, `B03-09`, `B03-12` **PASS** (1-hour overlaps `151/2/149`, `201/0/201`, `209/0/209`). `B03-05` **PARTIAL** (real `ADDED: 3` + unchanged scans passed; rename/update/remove/profile-failure synthetic-only). `B03-08` **PARTIAL** (lock + evidenced OEM IDs captured; policy v1 not yet updated). `B03-10` **PARTIAL** (UTF-8/CRLF/Unicode passed; no comma/quote/newline label physically present).
  - `C12-18` / `B03-11` **BLOCKED** (abrupt kill denied by Realme; not retried). Separately, `12` distinct process runs (`9` Build 004 runs incl. `7` natural overnight restarts) survived with unique IDs and zero open rows.
  - `C12-09` **UNEXECUTED** (no harmless unavailable trigger). `C12-19` **UNEXECUTED** (gesture mode only). `C12-06` large-font check **UNCONFIRMED**. `C12-20` **SKIPPED (SAFETY)** (broken physical power button). Multi-boot recovery, wall rollback and `>24 h` query span remain synthetic-only (`boot_count=135` throughout; max `success` span `86,400 s`).
- **Resources & platform limits:** Prior table (`grant` `20.36%` CPU, `idleA` `1.33%`, `activeA` `5.95%`, `activeB` `5.80%` unpaired) reused unchanged. Zero `jobscheduler` entries. Direct DB/WAL/SHM `stat` denied by Android shell; logical DB grew `1360→1920 KiB` (`PSS 50429 KiB`, `RSS 115454 KiB` at `set6`). `batterystats --charged` reported coarse cumulative `Uid u0a245: 2.87 mAh (cpu=2.87)`, `38.6 mAh` smeared (not isolated window drain; no daily drain estimate). Cold `onCreate→homeEntry`: `622 ms` / `860 ms`.
- **Consequential finding (freeze blocker — exclusion policy v1 contamination, NOT a reconciliation bug):** `0` mismatches against policy v1 (`com.reflect.launcher`, `com.oppo.launcher/.Launcher`), but `set6` empirically evidenced unexcluded non-target components becoming `prev_app` in **15/47 sessions** (`0` became unknown when excluded in offline replay check):
  - `com.oppo.launcher` / `com.android.quickstep.RecentsActivity` — **11/47 sessions**
  - `com.google.android.permissioncontroller` / `com.android.permissioncontroller.role.ui.DefaultAppActivity` — **4/47 sessions**
  - Also observed as `ACTIVITY_RESUMED` in `usage_events.csv`: `com.google.android.permissioncontroller` / `com.android.permissioncontroller.role.ui.HomeSettingsActivity`, `…permission.ui.GrantPermissionsActivity`, and `com.android.systemui` / `com.android.systemui.usb.UsbDebuggingActivity`.
- **Final recovery verified (2026-12-27 08:19 IST):** Owner restored System Launcher and turned Usage access OFF. Stock resolver returned `com.oppo.launcher/.Launcher` (`isDefault=true`) twice 3 s apart and again after shutdown check; `pidof com.reflect.launcher` empty (`REMOTE_PIDOF_STATUS=1`, `ADB completed remote check`); foreground `com.oppo.launcher/com.oppo.launcher.Launcher`; `GET_USAGE_STATS: ignore`; `accel_rotation=0`, `font_scale=1.0`, `nav_mode=0`; `home3.log` capture stopped cleanly.
- **Readiness recommendation — HOLD (do not start Experiment 001 yet):** Runtime stability, persistence, automatic imports, catalogue delta/same-boot linkage, lock/rotation/Recents/shade/direct-switch behavior, privacy and recovery pass on C12 with no consequential collector bug. Before explicit owner start approval: (1) update & freeze exclusion policy v2 (evidenced Recents/SystemUI/PermissionController components) in collector or Lab replay Contract; (2) freeze development-to-experiment start boundary and remaining operational rules (daily export cadence, missing-context handling); (3) record owner disposition of unexecuted/blocked/skipped items above and unpaired `activeB`; (4) complete independent readiness review + additional Codex audit per `STATE.md`. **Experiment 001 remains NOT STARTED.**
- **Owner acceptance (2026-12-27):** Owner accepted the reported Build 004 physical validation evidence while retaining the HOLD recommendation above pending exclusion policy v2, protocol freeze, independent readiness review, additional Codex audit, and separate start approval.

## 2026-12-27 — Final instrumentation audit

Owner authorized the C12 exclusion correction and completion of the operational protocol. Lead reviewed Gemini's accepted evidence at `7c7fe4f`, the production resolver/coverage and catalogue logic, raw export semantics, safety and resource limits. Preserved recovery as reported at 08:19 IST. No new ADB operation. No changes to Android production code, manifest, schema or APK. Rechecked 3,242,374-byte APK SHA-256 `0a81e5a010b7ac98bc42416ff987d236e303784290d78750ccca65974a6b4561`. Pin code `f006cd8501de07c425dc91b01dd56d0cb2a1f120`, 4/004, export 1.

- **Policy freeze** — spec §7.1 records the owner's v2 amendment. Retain collector v1 diagnostic fields for provenance. Require v2 replay from the raw streams because the experimental cut, final coverage and approved interruptions are only known offline. One exact list shared by the collector resolver conformance test and future Lab. No APK policy bump, migration or two competing derived inputs. The Android UI and selections never use these contexts. No claim of a v2 device run or existing Lab engine.
- **Additional Codex audit** — private independent Python standard-library reconstruction on all six local snapshots checked IDs, import balances, dedup keys, blank usage elapsed, successful coverage and v1 matches for resolved rows (9/19/22/25/37/47). In set6, 35 visits had 64 members, 11 had 67 and the first pre-baseline visit was correctly unlinked with no selection. All 19 requests matched entry membership and timing. Reproduced 15 v2 corrections (six visits with requests), no newly unknown prior. Eight picker contexts retained under the exact rule. They can correlate with maintenance, so review tagged returns before outcomes. Rehearsing a cut at first Build 004 entry excluded 4,443 earlier events and two earlier taps, leaving one prior masked. No experimental cut or model scores.
- **Targeted checks** — cached offline environment above. Ran `./gradlew --offline --no-daemon --max-workers=2 :app:compileDebugUnitTestKotlin` (1 executed, 16 up-to-date), then standalone mains `ExclusionPolicyChecksKt`, `UsageImportChecksKt`, `CollectorCoordinatorChecksKt` from repo root with the existing cpbase, and `ExportReplayHost` with the existing host classpath. All passed, including exact/sibling identities, cut and coverage holes, exclusive end, tie order, altered future, six distributions and paired days. No JUnit or new physical credit. See spec §§6–7 for approved decisions, fixed protocol and future Lab parity gate.

### Residual risk and recommended owner dispositions

| Evidence or limitation | Consequence and recommendation |
|---|---|
| A matched resource pair, active B unpaired. Cold entry and launch API timings, jank, endpoint memory and logical DB growth above | Adequate for initial C12 use with monitoring. No measured reason to optimize or require a separate trial. Missing idle B, true peaks, render/queue and isolated import costs, WAL bytes and UID drain/wakeup deltas remain partial. Charging measurements cannot establish daily battery impact. Accept limited characterization, watch reloads, drain, free space and responsiveness daily. Pause for consequential degradation. |
| Realme blocks abrupt termination. Controlled restart and natural run turnover with preserved rows. Broken power button rules out reboot | Accept indirect persistence evidence and synthetic recovery with explicit residual risk of losing queued observations. Never infer an abrupt-death or physical boot pass. Review open visits, missing writes and clock/boot discontinuities. Stop on unexplained loss. |
| Real automatic catch-ups through about 6 h 57 min. Longer than 24 h, overlap during a large queued tap, clock changes and recovery across boots lack direct proof | Synthetic long-range and rollback checks support the logic. OEM retention and late events can bias sparse contexts. Daily checks, explicit UNKNOWN, quarantine uncertain days. Do not simulate risky failures. |
| Real additions and unchanged scans. Update, rename, removal, profile failure, adversarial CSV labels lack physical exercises | Accept synthetic checks for these branches, verify daily historical membership and file integrity. Exclude ambiguous membership for all models. Stop on systematic loss. |
| Failed row, notification launch, non-config destruction without stop, large display/font and three-button mode unconfirmed or unexecuted | Defer on the unchanged gesture setup. Only explicit linked requests can score. Count failures, review gaps and duplicate or orphan requests. Reassess if setup changes. |
| Local-only exports retain personal histories, phone modes 770/660 and status outside the five streams | Require explicit owner acceptance of access and retention, private backups and daily notes. No sharing of raw files. A privacy or integrity failure stops use. |

### Independent readiness review and responses

- Read-only reviewer `/root/readiness` examined `3899783`, confirmed the pinned source, APK and list hashes, v2 signature with one signer, narrow manifest and permission scope, and independently ran the cached exclusion, usage and coordinator suites. No material APK defect. Technically suitable for monitored use subject to owner dispositions and approval. No access to private data or device. No separate trial recommended.
- Medium replay issue — raw v1 compares unnormalized cross-batch classes and can return a package without a class. Added explicit offline normalization and UNKNOWN overrides, short/full tie and null/blank winner vectors and a pinned list digest. Require Lab conformance before scoring. Lead also piped locally tokenized set6 resumes and successful coverage into the compiled JVM collector resolver with v2 via a temporary Java harness. All 47 normalized prior identities and ages matched the independent Python reconstruction. This does not prove future Lab behavior.
- Medium inventory issue — a change observed after re-entering Home can leave a plausible older set despite the target surviving. Spec §7.2 now quarantines uncertain visits across all models and forbids backdating. In set6 the three additions were observed during a zero-request visit. No affected request identified in that visit. Unseen changes remain possible.
- Owner explicitly accepted the listed C12 limitations with monitoring and private storage/retention terms including Android modes, unsynced local handling, verified encrypted backups and owner-controlled deletion. This is approval of terms only, not verification of a backup or permission to start.

- Independent inspection of `81447d8` closed both medium findings and confirmed USB boundaries, with clean whitespace checks. Owner explicitly accepted the unchanged 4/004 artifact, spec §7 protocol including eligibility, policy v2, and supervision terms for readiness only. Ordinary untethered owner use is conditional on separate start approval. Setup, daily transfers and recovery checks require owner supervision over USB. No autonomous operation.
- Recompiled the amended Kotlin tests offline (1 executed, 16 up-to-date). Lead and independent reviewer each ran the rebuilt `ExclusionPolicyChecksKt` successfully. Rechecked both artifact digests and unchanged production tree. **Final lead and independent recommendation — READY** under the accepted monitoring and recovery plan. Later Lab conformance is required before scoring.

**Experiment 001 NOT STARTED.** No start date selected. No Build 005, trial or collection.

## Append future entries

Date / stage; changes and files; commands and actual results (or not run); device evidence location; blockers or proposed amendments; next permitted action and gate status. Keep entries brief, factual and chronological. Do not copy sensitive logs into this file.
