# REFLECT — Experiment 001 and build specification

**Status** — Frozen Revision 5 with owner amendments through 2026-12-27. The analysis decisions in §6 and exclusion policy in §7.1 supersede earlier open points. The owner accepted the Build 004 artifact and operating contract in §7, including supervision, storage and monitoring. Only `STATE.md` records authorization. This file is the sole normative experiment specification.

## 1. Research question and scope

Can personal Home-selection history predict the next application selected from Home better than simple recency/frequency models, without influencing the selections? Single participant: Muzammil. Target: Realme C12. The collection Home uses a fixed alphabetical list, no ranking, highlighting, predictions or adaptive search. The list itself may influence behavior; results apply to this user and this interface, not to all app switches or users.

Collect 14 days **only after** the owner approves full collector validation. Development/probe traces are not experimental observations. No on-device model inference, knowledge graph, RL, semantic/visual observation, accessibility or notification monitoring, cloud calls or adaptive UI in Experiment 001. No parameter tuning on the initial evaluation period.

## 2. Build 001 — Home Probe

A minimal Kotlin Home Activity with native Android Views, no external library required for functionality. Declare MAIN + HOME + DEFAULT and singleTask; provide a safe way to open system Settings and change the default Home. Back must not make the phone unusable. The user chooses REFLECT as default Home only during supervised testing; restore the stock launcher after each test session, before ordinary phone use. The probe has no app list and is not a daily-use launcher. No app list, usage access request, database, importer, exporter, worker, ML or session inference in this build.

Development environment: target Realme C12 (RMX2189), reported Android 11 / API 30; verify OS, RAM and navigation configuration on-device. Proposed package ID `com.reflect.launcher`, minimum SDK 30. Use Android SDK / Gradle, ADB and Logcat; inspect available toolchain and record exact versions. Treat vendor-specific behavior as unverified until tested.

Record raw events to Logcat (tag `ReflectHome`), without interpreting a callback as a logical session. Include:

- Activity callbacks: onCreate, onStart, onResume, onPause, onStop, onDestroy, onNewIntent.
- onWindowFocusChanged and onTopResumedActivityChanged.
- Dynamically registered SCREEN_ON, SCREEN_OFF, USER_PRESENT broadcasts while the probe process/receiver is alive. Register/unregister safely; document any periods when observation is unavailable. Do not add a persistent service to compensate.
- Each record: wall-clock timestamp (ms), elapsedRealtime (ms), PID, activity instance ID, event type, window focus, interactive state, keyguard locked, device locked. Record callback-specific arguments when useful; never log arbitrary intent extras or private content.

The state snapshots are observational; callback ordering and visibility semantics on the C12 are not assumed. Logcat is a diagnostic buffer, not durable experiment storage. Capture traces on the laptop while testing; absence of a callback is not evidence it could never occur.

### 2.1 Build 001 acceptance checklist

- [ ] Project compiles; record command, toolchain and artifact path.
- [ ] Installs on actual C12; can select as Home, enter Settings, and restore stock Home. Verify the external ADB recovery route before selecting the probe; restore stock Home after testing.
- [ ] Raw diagnostic fields appear in Logcat; no unapproved permissions/services/dependencies.
- [ ] Capture and annotate the following actual-device scenarios; record navigation mode and observed event sequence. Repeat as needed to establish behavior. If a scenario cannot be performed, document why; do not mark it passed.

| ID | Scenario | Intended logical meaning (not a callback assertion) |
|---|---|---|
| T01 | Home from Settings/another app | New Home opportunity |
| T02 | Home again while already on Home | Same opportunity |
| T03 | Lock on Home | End opportunity |
| T04 | Unlock into Home | New opportunity |
| T05 | Unlock into another app | No Home opportunity |
| T06 | Open Recents from Home, return | Interruption; inspect traces |
| T07 | Open Recents from another app | No Home opportunity merely because stock Recents appears |
| T08 | Select app from Recents | Not a confirmed REFLECT selection |
| T09 | Expand/dismiss notification shade | Interruption; inspect traces |
| T10 | Launch app from notification | Not a confirmed REFLECT selection |
| T11 | Rotate/recreate Home Activity | Not inherently a new opportunity |
| T12 | Switch button/gesture navigation if supported | Verify both modes |
| T13 | Restart probe process | Observe recovery; avoid unsafe force-stop assumptions |
| T14 | Reboot device | Verify default Home and recovery |

Useful diagnostics (execute only on authorized device):

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
adb shell am start -a android.settings.HOME_SETTINGS
adb logcat -v threadtime -s ReflectHome:I
adb logcat -v threadtime -s ReflectHome:I > reflect-home-probe.log
```

Before switching Home, record the stock component, ensure USB debugging is enabled and the laptop is authorized, and verify that `adb shell am start -a android.settings.HOME_SETTINGS` opens the system Home selection screen on the C12. If the probe crashes, use that command from the laptop to select the stock Home without relying on the probe UI. If the OEM does not resolve HOME_SETTINGS, try `adb shell am start -a android.settings.SETTINGS` and navigate to the default Home settings; confirm a working recovery route before selecting the probe. If no recovery route is verified, do not set the probe as default. Restore stock Home after each test session. Record actual stock Recents/SystemUI/permission-dialog components later using evidence rather than guessed names. Do not commit or upload raw device logs or personal exports to any GitHub repository, public or private. Keep them local and ignored by Git. Fresh agent reviews implementation and traces; owner approves stage transition. **No session state machine in Build 001.**

## 3. Subsequent build requirements and gates

| Build | Deliverables | Gate |
|---|---|---|
| 002 — Bare Launcher | Fixed alphabetical app list, LauncherApps launch call, confirmed tap logging, Home session state machine based on 001 traces | Owner verifies selection and session behavior on C12 |
| 003 — Data Collector | Historical catalogue, usage access and event importer, durable local storage, previous-app context, CSV export | Reconstruct historical candidate sets and verify completeness, deduplication and export |
| 004 — Validation | Reboot/process death tests, gap checks, resource measurements, end-to-end replay fixtures | Owner approves collection readiness; freeze implementation and schemas |
| Experiment 001 | 14 days of validated observation | Preserve data integrity; no changes based on scores |
| REFLECT Lab | Offline Python chronological replay, six models, paired day bootstrap | Report evidence and select simplest supported model |

Python fixtures and replay implementation can be prepared after the data contract is approved and the owner authorizes that work; no need to wait for real data to test code correctness. Do not inspect model results to choose experimental parameters.

## 4. Frozen observation and scoring semantics

- Home opportunity starts when REFLECT is visible, interactive and unlocked as a new interaction; timestamp is Home entry, not tap time. Unlocking directly into Home creates a new opportunity; locking ends the old one. Unlock into another app is not a Home entry. Repeated Home invocation, scroll, rotation and Activity recreation alone do not create new opportunities.
- Retain Home visits without selections, but exclude them from next-app ranking scores. A later experiment may predict whether an app will be selected. Temporary interruptions and recovery require a state machine derived from Build 001 traces, not assumptions.
- Score only explicit selections through REFLECT. Never infer confirmed launch origin from an app appearing after Home. Recents, notifications and direct switches do not become targets. Log tap and launch request result; unsuccessful launch requests are reported separately and not scored (they remain evidence of intent). A successful launch request is not proof an external Activity rendered successfully.
- All model training targets are confirmed Home selections only, under the same eligibility rules. Usage imports supply the last genuine app before Home, not MFU/MRU counts or transition targets. The previous app may be recommended again.
- Previous real app excludes REFLECT, stock launcher (including its Recents component), SystemUI and permission dialogs by the verified identities in §7.1. The last real app can persist across a lock/unlock. Retain context age without using it as an initial model parameter. Use one UNKNOWN category for missing context.
- Catalogue is the set of apps launchable at prediction time. Reconstruct it from historical records, not the final installed list. An unseen but eligible target is not silently discarded. Catalogue mismatches/gaps and failed launches must be counted and disclosed, with an agreed eligibility policy before collection.

## 5. Frozen models and mathematics

Let A be the historical candidate set at prediction time, K = |A|, a in A, t the local time block and p the previous real app. All counts use past eligible confirmed Home selections only, restricted to the current candidate set. Use four local time blocks: [00:00,06:00), [06:00,12:00), [12:00,18:00), [18:00,24:00).

| ID | Distribution | Context | Complexity ordering |
|---|---|---|---|
| B0 | MFU | All prior selections | 1 |
| B1 | MRU | Recency of distinct previously selected apps | 1 |
| B2 | Temporal frequency | Time block t | 2 |
| B3 | First-order Markov | Previous real app p | 3 |
| M1 | Joint frequency | Pair (t,p) | 4 |
| M2 | Ensemble | Equal mixture of five distributions | 5 |

For each of B0, B2, B3, M1 use one total pseudo-launch distributed uniformly across A:

`P(a | c) = (n(a,c) + 1/K) / (N_c + 1)`

where `N_c = sum(n(b,c) for b in A)`. No hard fallback or fitted smoothing. Unseen context produces uniform probabilities. With K=30 and one observed selection, that app gets 51.6667%; its contribution to M2 is 10.3333 percentage points. An empty candidate set is an invalid/unscorable opportunity, not a division by zero.

MRU: order distinct eligible previously selected apps by most recent confirmed Home selection. For rank r (1-indexed), and N such apps, `P_MRU(a) = (1/r) / sum(1/i for i=1..N)`. Repeated selection moves an app to rank 1. Unseen apps receive zero; if no prior eligible selections, use uniform over A.

M2: `P_M2(a) = (P_B0(a) + P_B1(a) + P_B2(a) + P_B3(a) + P_M1(a)) / 5`. All five weights fixed at 0.20. No tuning.

Rank by descending probability with exact rational comparison. Break ties by ascending historical label (Python Unicode casefold, record runtime and Unicode version), case-sensitive package, fully qualified activity, then numeric profile serial. Compare text by code point. Use the recorded package fallback for missing labels and disclose the flag. No tolerance.

## 6. Frozen evaluation and selection

Replay chronologically in Python. At Home entry, predict from information available then. When the confirmed selection occurs, score the saved predictions, then update counts/recency from that selection. Neither its label nor intervening future events may influence its earlier prediction. Non-target usage history only informs previous-app context. All models evaluate identical eligible opportunities and candidate sets; no random row split. Never optimize parameters using final evaluation outcomes.

Primary metric HR@3 = fraction of scored opportunities whose target is in the first three recommendations. Also report HR@1, HR@5, MRR, coverage, daily scores, unseen-app rate, exclusions and collection gaps. Unseen eligible targets outside top k count as misses. Report sample size and uncertainty; no arbitrary accuracy threshold.

A more complex model wins only when the **lower bound of the paired 95% confidence interval for its HR@3 gain over the best simpler model is strictly above zero**, resampling whole days with replacement. Use the same sampled days for both models in each replicate, preserving their paired outcomes. Recompute the launch-weighted HR@3 difference from sampled opportunities. When inconclusive prefer simpler. Apply the approved decisions below. Do not substitute independent per-launch intervals for paired whole-day resampling.

Initial duration is 14 days; any collection interruption/extension or protocol change must be recorded and approved before using results. Report limitations of small single-user correlated samples and model selection. The published STAP study is motivation for strong baselines, not a Home-only benchmark: https://www.sciencedirect.com/science/article/pii/S095741742603174X

### Owner decisions on open analysis points · 2026-12-26

The owner approved the following clarifications to §§4–6 during supervised Build 004 validation, before experimental collection or scoring. They supersede the corresponding OPEN questions only.

- Use the first unambiguously ordered successful request per visit. Use the exact historical package, activity and profile for target identity. Apply the same exclusions for ambiguous targets or catalogues to all models. Treat unknown previous context as a single category.
- Use 14 full Asia/Kolkata calendar days. Include fully observed zero-launch days. Interruptions require owner review. Use 10,000 paired bootstrap draws of 14 whole days with replacement, PCG64 seed 1. Compute launch-weighted HR@3 and reselect the highest HR@3 among strictly simpler models in each draw. Take the paired difference and use linear 2.5th and 97.5th percentiles. Empty draws or fewer than two informative days make superiority inconclusive. Retain the strictly positive lower-bound rule.
- For equal complexity and equal HR@3 prefer lower computational cost (MFU first), then higher MRR, HR@1, HR@5 and finally ascending model ID.

This approval covers analysis decisions only. Implementation, dataset and collection protocol review and separate explicit start approval remain required.

## 7. Experiment 001 data contract

Pin the Build 004 collector at `f006cd8501de07c425dc91b01dd56d0cb2a1f120`. Schema and export v1 use that commit's CollectorSchema columns, order, types, keys and nullability and CsvExporter UTF-8/CRLF quoting and unquoted nulls. Preserve all five original streams unchanged. Record metadata and gap counts from Tools separately because standalone gaps and metadata are outside these CSVs.

| Export | Required logical information |
|---|---|
| usage_events.csv | Local event ID; event wall time ms; event type; package and activity class where available; timezone offset (or sufficient historical time-zone mapping); import batch and original ordering information |
| home_sessions.csv | Session ID; entry and exit time; termination reason; context linkage/previous app and age (or sufficient data to derive them); candidate catalogue linkage or reconstructable historical reference |
| launch_events.csv | Selection ID; session ID; timestamp; selected app/component/profile identity; launch request result; failure category if applicable |
| catalogue_history.csv | Effective time/order; app identity; historical label/package/component/profile; launchable membership changes or snapshots, including initial catalogue |
| import_log.csv | Batch ID; query interval; attempt time; success/failure; imported/deduplicated counts; known or suspected gaps |

### 7.1 Frozen previous-app policy v2

Owner-authorized 2026-12-27 from C12 validation set6, recorded at `7c7fe4f`. The phone's v1 previous-app fields are historical diagnostics only. They misidentified Recents on 11/47 visits and DefaultAppActivity on 4/47. **Always rederive v2 for every visit from raw events and import ranges**, including rows marked resolved. Preserve the raw v1 version, fields and flags. Require analysis metadata naming source policy 1, effective policy 2 and the [canonical UTF-8 list](../app/src/test/resources/experiment001-exclusions-v2.txt) SHA-256 `df7b00c6850cdddb22fc54c0c1f9936ec3aa2b6b75349b1df6fa142684575ea5`. Reject an unexpected source version, missing list or digest mismatch. Use this same list and the collector resolver conformance vectors in Lab before scoring. No scoring directly from the v1 cache.

- A bare line excludes only the exact REFLECT package. Each other line matches an exact package/full-class pair, case-sensitive. Expand a leading dot with the package, never rewrite a full class to match its package. Retain the stock Launcher and add RecentsActivity, DefaultAppActivity, HomeSettingsActivity, GrantPermissionsActivity and UsbDebuggingActivity. No prefix, sibling or guessed OEM exclusions. File pickers remain eligible under this rule. Flag maintenance returns separately and disclose their effect on scored coverage. Retain the stored v1 `unverifiedExclusions` flag for provenance only. It cannot disqualify a visit after mandatory v2 reconstruction. Assess genuine clock, ordering, catalogue and process uncertainty under §§7.1–7.2, keeping UNKNOWN context distinct from an ineligible visit. New evidence of contamination requires documented owner review before analysis, never outcome-driven edits.
- Deduplicate by the exported key (event wall ms, type, package, class or empty, identical-tuple ordinal). Check original within-batch indices and preserve genuine multiplicities. Never fabricate historical elapsed time or infer profiles. Only type 1 resumes at or before entry and within the valid collection segment can supply context. Remove exact exclusions **before** choosing the latest. Among same-ms ties use highest original index per batch. Across batches require agreement of the remaining normalized identities. No batch-ID or insertion-order tiebreak. Missing winning identity or ambiguous order yields UNKNOWN. No fallback past an ambiguous event.
- Require one continuous union of successful half-open query ranges containing both winning event and entry. Denied, failed or partial imports cannot certify ranges. Subtract reversed query [end,start), backward steps and recorded backfills [low,high). Never carry through a gap or detected reversal. A disconnected retry cannot fill a hole. For an absent eligible prior, unsupported coverage or clock ambiguity retain the reason and use UNKNOWN with blank age. Otherwise context is normalized package/activity and age is entry minus event ms. Use the original event time even if imported later. Query success cannot certify every OEM event was delivered.
- **Lab parity gate before scoring.** Reject blank event packages as invalid input. Normalize short classes before comparing batch winners. A winning blank/null activity yields UNKNOWN without falling back. These rules override the raw v1 tie and missing-class behavior. Require the [v2 vectors](../app/src/test/java/com/reflect/launcher/ExclusionPolicyChecks.kt), cut, gap and rollback cases plus fixtures where UNKNOWN still trains, multiple successes produce just one target and future changes cannot alter an earlier prediction. The original synthetic replay host alone does not certify those Lab rules.

### 7.2 Entry, membership and eligibility

- Reconstruct by ascending whole catalogue sequences using the pinned CatalogueLogic.reconstructForEntry semantics. Require known matching boot, effective wall ≤ entry wall and effective elapsed **strictly earlier** than entry. Start from a valid INITIAL or complete replacement SNAPSHOT (all N rows marked completeSnapshot:N), then apply eligible additions, updates and removals. Unknown timing, invalid batch or unreadable membership breaks continuity until a new comparable baseline. Never backfill an earlier gap. Reject unsupported or mismatched links. Disclose tied times and omitted future batches.
- A scan timestamps observation. An installation, removal or label change may have occurred earlier while Home was stopped. At daily quality review flag entries spanning an observed change (including an equal elapsed timestamp), plus any visits in a documented uncertain interval. Unless independently established at entry, count their membership as uncertain and exclude them across all models even when the requested target survived. Never use the later inventory to repair an earlier prediction. Unobserved transient changes remain a limitation. Escalate systematic uncertainty for owner review before scoring.
- Keep identity as package, normalized activity and numeric serial. At entry freeze the candidate set, historical labels, recorded local time block and past training state. Order directly observed events by same-boot elapsed time and within-run sequence where applicable. A visit's own entry precedes its tap and result. Quarantine unresolved order across visits or runs. Train only after scoring the first ordered requested result, before strictly later predictions. Failed requests and extras remain diagnostics. Never substitute a later success for an ineligible first success.
- Use one eligibility mask for scoring and updates. Exclude orphan or ambiguous requests, unresolved interruptions, untrusted clock/identity/membership, empty sets and absent targets. A missing previous app alone keeps the visit eligible for every model. Score unseen eligible targets normally. Retain zero-selection visits. Report daily and overall entries, zero-selection visits, attempts, failures, extras, successful visits, exclusions by reason, scored / successful visits, unseen / scored, unknown context and coverage gaps. Report undefined ratios with their counts. Review systematic losses by circumstance before outcomes.

### 7.3 Collection and recovery protocol

All validation and assistant device operations require explicit authorization, owner supervision and USB. Only a separate start approval permits ordinary owner use of REFLECT between checks without a tether. Setup, daily transfers and recovery checks are owner-supervised over USB. Limit debugging to those windows, restore its prior state afterward and keep the external picker route available. If disconnected and recovery is needed, use shade → Settings → Default apps → Home app immediately, then reconnect to verify. No remote control or unattended device operation.

1. **Before start** require owner acceptance of the artifact, contract, residual risks and local storage, then separate explicit approval naming a future Asia/Kolkata midnight S. Record S and exclusive end E = S + 14 calendar days as dates and epoch ms privately. No automatic start. After authorization, verify stock recovery, safe wake, storage, grant, REFLECT Home, automatic import, settled complete current inventory against the comparable historical baseline, zero errors and a read-back verified pre-cut development export. Record build, policy, boot, clock/offset, run, last IDs, counts and hashes. If setup is incomplete by S, defer and obtain a new approved cut. No DB clearing.
2. **Boundary** — [S,E) by entry with tap and confirmation inside the same approved interval. Exclude setup, trial, pre-cut and straddling targets from scoring and training. Begin with empty counts and recency. Carry only verified historical catalogue state. Filter previous events by original time ≥ S even on later retries. Assign day and block by entry. Keep uninterrupted midnight crossings within the study on the entry day. Use 14 valid full days including completely observed days with zero launches.
3. **Daily** — keep the unchanged alphabetical collector, gesture mode and granted access. Each new visit requests incremental import from the first uncovered point. No background schedule. At the first convenient evening Home visit each day, log the maintenance window privately. Run one manual incremental retry then one one-hour overlap, waiting for reconciliation. Use Tools to export to a new internal local-only SAF subfolder. Record write errors, gaps, last import and fresh five-file verification. Avoid scripted app launches. The picker return may first appear in the next snapshot. Do not silently remove ordinary selections. Repeat once after E for final coverage. Exclude post-E observations from model history.
4. **Review daily and at close** — compare cumulative snapshots by stable keys, never concatenate. Check preserved raw rows, permitted exit/context updates, unique IDs, import balances, ranges, clocks, permission gaps, open visits, entry/request linkage, historical membership and v2 context. Compare counters at snapshot time allowing traced later writes. Process-local errors may reset. Account for every unexplained discrepancy before use. Verify five phone-to-laptop SHA-256 matches per snapshot. Keep immutable originals and a second verified local copy on owner-controlled encrypted storage outside Git, sync and shared folders (laptop 700/600). No cloud, spreadsheet, raw logs to agents or permanent USB debugging. Accept emulated phone 770/660 explicitly or hold. Remove redundant phone copies only on owner instruction after backups. Retain through review, then owner decides deletion.
5. **Interruption** — log exact times, affected IDs, boot, reason and recovery privately. A restart with intact evidence or isolated missing context alone need not invalidate a day. For loss of Home/access, unsafe operation, failed writes/verification, significant unknown observation, clock/zone change or unexplained missing records, pause, preserve evidence and quarantine affected days. Restore stock via the verified Home picker, confirm visually and twice 3 s apart, check shutdown, disable Usage access and restore settings per Build 004 safety card. No power button, reboot, active-Home force stop or OEM bypass. At normal close perform the same recovery after final export. No scoring before quality review and dataset freeze.
6. **Disposition** — require recorded owner approval before resuming, declaring a day valid, extending or amending after an interruption. Exclude invalid days entirely from training and scoring. No silent replacement. If approved, extend by full days to 14, keeping earlier valid history in order, breaking prior-app continuity at gaps and re-establishing comparable inventory. Otherwise report incomplete and inconclusive. Retain exclusions and decisions irrespective of scores.

## 8. Later validation checklist

- [ ] Confirm Home-origin tap logging, no double counts, correct failure handling; Recents and notification launches excluded from targets.
- [ ] Confirm unlock, repeated Home, rotation, interruption and process recovery session semantics using actual C12 traces.
- [ ] Verify previous-app exclusions and missing/stale context, usage import completeness and deduplication.
- [ ] Verify install/remove/update and historical catalogue reconstruction, duplicate labels and relevant profiles.
- [ ] Verify local storage and CSV export including special characters, timestamps, gaps, reboot and schema version; compare raw/derived counts.
- [ ] Test chronological replay against synthetic fixtures (future data leakage, unseen contexts, smoothing normalization, reciprocal ranks, fixed ties, candidate changes, failed selections, paired day bootstrap). Never label fixture results as real observations.
- [ ] Profile device memory (dumpsys meminfo), UID battery estimates (dumpsys batterystats), CPU and job/wakeup behavior; no arbitrary targets; report measurement limitations and vendor restrictions.
- [ ] Owner and independent review approve all gates, exclusions and unresolved implementation details before the 14-day clock begins.
