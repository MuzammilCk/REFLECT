# REFLECT — Experiment 001 and build specification

**Status:** Frozen Revision 5 + final owner amendments (2026-12-25). Stage authorization is recorded only in `STATE.md`; the build descriptions here are requirements, not authorization to implement them. Implementation details explicitly marked OPEN are not frozen and must be resolved before collection. This file is the sole normative experiment specification.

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
- Previous real app excludes REFLECT, stock launcher (including its Recents component), SystemUI and permission dialogs. Use verified package/component IDs. The last real app can persist across a lock/unlock; retain context age without using it as an initial model parameter. Unknown/missing context representation is OPEN until importer validation; never substitute Home or invent a previous app.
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

Ranking: descending probability; ties ascending case-insensitive historical application label, then package name, then component identifier where necessary. Exact stable identity and final disambiguation for profiles are OPEN in the data contract. Ensure deterministic numerical tie behavior (e.g. exact rational reference tests); do not invent a tolerance that changes rankings without review.

## 6. Frozen evaluation and selection

Replay chronologically in Python. At Home entry, predict from information available then. When the confirmed selection occurs, score the saved predictions, then update counts/recency from that selection. Neither its label nor intervening future events may influence its earlier prediction. Non-target usage history only informs previous-app context. All models evaluate identical eligible opportunities and candidate sets; no random row split. Never optimize parameters using final evaluation outcomes.

Primary metric HR@3 = fraction of scored opportunities whose target is in the first three recommendations. Also report HR@1, HR@5, MRR, coverage, daily scores, unseen-app rate, exclusions and collection gaps. Unseen eligible targets outside top k count as misses. Report sample size and uncertainty; no arbitrary accuracy threshold.

A more complex model wins only when the **lower bound of the paired 95% confidence interval for its HR@3 gain over the best simpler model is strictly above zero**, resampling whole days with replacement. Use the same sampled days for both models in each replicate, preserving their paired outcomes. Recompute the overall launch-weighted HR@3 difference from sampled opportunities (proposed explicit aggregation; confirm before results). When inconclusive prefer simpler. Between equally simple models, lower computational cost then secondary metrics as previously agreed. Exact deterministic baseline selection, bootstrap replicate count/seed, interval convention, day boundaries and handling zero-launch days/insufficient days must be finalized before seeing results. Do not substitute independent per-launch intervals for paired whole-day resampling.

Initial duration is 14 days; any collection interruption/extension or protocol change must be recorded and approved before using results. Report limitations of small single-user correlated samples and model selection. The published STAP study is motivation for strong baselines, not a Home-only benchmark: https://www.sciencedirect.com/science/article/pii/S095741742603174X

### Owner decisions on open analysis points · 2026-12-26

The owner approved the following clarifications to §§4–6 during supervised Build 004 validation, before experimental collection or scoring. They supersede the corresponding OPEN questions only.

- Use the first unambiguously ordered successful request per visit. Use the exact historical package, activity and profile for target identity. Apply the same exclusions for ambiguous targets or catalogues to all models. Treat unknown previous context as a single category.
- Use 14 full Asia/Kolkata calendar days. Include fully observed zero-launch days. Interruptions require owner review. Use 10,000 paired bootstrap draws of 14 whole days with replacement, PCG64 seed 1. Compute launch-weighted HR@3 and reselect the highest HR@3 among strictly simpler models in each draw. Take the paired difference and use linear 2.5th and 97.5th percentiles. Empty draws or fewer than two informative days make superiority inconclusive. Retain the strictly positive lower-bound rule.
- For equal complexity and equal HR@3 prefer lower computational cost (MFU first), then higher MRR, HR@1, HR@5 and finally ascending model ID.

This approval covers analysis decisions only. Implementation, dataset and collection protocol review and separate explicit start approval remain required.

## 7. Data contract — logical schema, NOT finalized physical schema

Build 001 requires only the probe log fields in section 2. The following is the agreed logical information for the collector build, not a migration or authorization to implement tables outside its gate. Final column names/types, nullability, app identity/profile representation, event ordering/deduplication keys, catalogue delta/snapshot format, export version and recovery semantics must be approved before collection. Preserve original event semantics and enough history to replay without future leakage.

| Export | Required logical information |
|---|---|
| usage_events.csv | Local event ID; event wall time ms; event type; package and activity class where available; timezone offset (or sufficient historical time-zone mapping); import batch and original ordering information |
| home_sessions.csv | Session ID; entry and exit time; termination reason; context linkage/previous app and age (or sufficient data to derive them); candidate catalogue linkage or reconstructable historical reference |
| launch_events.csv | Selection ID; session ID; timestamp; selected app/component/profile identity; launch request result; failure category if applicable |
| catalogue_history.csv | Effective time/order; app identity; historical label/package/component/profile; launchable membership changes or snapshots, including initial catalogue |
| import_log.csv | Batch ID; query interval; attempt time; success/failure; imported/deduplicated counts; known or suspected gaps |

Use both wall and monotonic time where directly observed; monotonic time is boot-relative. Do not fabricate monotonic timestamps for historical UsageEvents. Account for reboot, wall-clock changes, ordering ties, duplicate imports, clock/timezone changes and process death. Retain collection gaps rather than pretending completeness. Candidate availability/labels must be historical. Store data locally; manual export to owner, no automatic upload or private content. Keep actual exports out of Git and GitHub, including private repositories. Use `.gitignore` and review staged changes. Any periodic imports must be implemented only within the owner-authorized collector scope; scheduling remains OPEN. Design schema only at the appropriate gate.

## 8. Later validation checklist

- [ ] Confirm Home-origin tap logging, no double counts, correct failure handling; Recents and notification launches excluded from targets.
- [ ] Confirm unlock, repeated Home, rotation, interruption and process recovery session semantics using actual C12 traces.
- [ ] Verify previous-app exclusions and missing/stale context, usage import completeness and deduplication.
- [ ] Verify install/remove/update and historical catalogue reconstruction, duplicate labels and relevant profiles.
- [ ] Verify local storage and CSV export including special characters, timestamps, gaps, reboot and schema version; compare raw/derived counts.
- [ ] Test chronological replay against synthetic fixtures (future data leakage, unseen contexts, smoothing normalization, reciprocal ranks, fixed ties, candidate changes, failed selections, paired day bootstrap). Never label fixture results as real observations.
- [ ] Profile device memory (dumpsys meminfo), UID battery estimates (dumpsys batterystats), CPU and job/wakeup behavior; no arbitrary targets; report measurement limitations and vendor restrictions.
- [ ] Owner and independent review approve all gates, exclusions and unresolved implementation details before the 14-day clock begins.
