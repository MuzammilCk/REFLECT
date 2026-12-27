# Build 004 · Agent 4 · C12 validation, resource measurements and readiness

- Branch `reflect/build004/agent4` in `/home/muzammilck/Projects/reflect-worktrees/build004-agent4`.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md`, `docs/context.md` and this contract. Follow the shared Build 004 Gate A bounds, checks and return procedure.
- Base `3dfb375b4d8d1f3b160b865817fa141cfc65c920` plus the common coordination commit (initial worktree HEAD, pinned in the dispatch). No prerequisite worker. Verify branch, HEAD and clean status before starting.

## Objective and scope

Prepare and independently check the remaining supervised Realme C12 validation, resource measurements and collection-readiness checklist under spec §§1–4, 6–8. **Only `docs/build004/agent4/TASK.md` is writable.** Append the operator procedure and a concise evidence template here. No additional control file, source, tests or scripts. No device interaction, APK work, raw logs, CSVs or measurements in this handoff.

Read-only inputs include the actual Build 002 and Build 003 matrices and limitations in STATE, Build 002 agent 4 §5–6, Build 003 agent 4 Steps 1–8 and final status controls in HomeActivity, LauncherScreen, ProbeLog and CollectorCoordinator. Use existing recovery steps by reference. STATE's observed outcomes and later safety constraints supersede older pending tables or unsafe instructions. No dependency on other worker edits. Leave candidate, APK hash and all new physical results pending.

## Required operator deliverable

- Map each outstanding ID to an efficient grouped scenario, action, observable success/failure/inconclusive evidence, prerequisite, stop and restoration condition. Reuse prior evidence where valid. Distinguish physical, synthetic, missing and owner decisions. Include Build 002 evidence limits (loading/error, large text), C12-08–13 (repeat tap, safe failure, no selection, repeated Home/focus, lock/unlock both destinations, rotation), C12-14–17 (Recents, shade, benign notification if available, direct switch), C12-18/19 and safety skip C12-20. Cover F2/F3/F6/F7/F8. No new session rules without owner review of actual traces.
- Include B03-05 safe disposable install/label change/removal and profile failure controls, B03-06 identity limits, B03-08 verified OEM exclusion evidence and B03-10 quoting/round-trip gaps. Require local owner correlation of event times and actual components with controlled actions, retaining uncertainty and policy version until verified. Never guess or disclose personal identifiers. Mark absent disposable app, profile, trigger or permission evidence explicitly. No personal app changes, notification content or induced clock manipulation. Include tests of the changed Build 004 linkage and persistence, missing coverage and export parity. Account for retained development rows and a proposed owner-approved boundary isolating development data before collection. No clearing or migration during planning.
- C12 safety is binding. Verify a single authorized device, matching reviewed APK and proven external Home picker **before install**. Require stock visual plus repeated resolver checks because of OEM lag. Keep USB, reachable recovery and local-only private capture. Software lock and double-tap wake only. No reboot or physical power button. Realme denied the B03-11 kill. No bypass, privilege change, destructive kill or force-stop of active Home. Keep abrupt death blocked without safe new evidence. A supervised controlled restart with stock verified first remains separate. Provide stop, restore, exact remote shutdown evidence, settings rollback, private export handling (including Android mode limits) and disconnection recovery.
- For the same candidate, plan minimal paired idle and active intervals with durations, repetitions, timestamps, build, UID/PID changes, power/USB and workload recorded. Cover cold/warm Home, list/scroll, refresh, launch, import, reconciliation and export. Specify usable package/UID-filtered commands, safe fallbacks and calculations for CPU, PSS/RSS, battery estimates, jobs/wakeups, DB/WAL and CSV growth, latency and frame responsiveness. Distinguish API request time from render time. Note short samples, charging, cumulative counters, overhead, OEM denials and unknowns. No global resets, unrelated inventories, new services, background polling, invented thresholds or measurements.
- Define a go/hold checklist for owner review. Require reliable boot recovery, historical/temporal correctness, gap and exclusion accounting, process evidence, resource review, synthetic replay and clean physical recovery. Inventory open §4–7 decisions including identity, missing context, eligibility, ties, import cadence, interruption/extension, day boundaries, baseline comparisons, paired uncertainty and insufficient samples. Require resolution or explicit disposition of limitations, freeze of schema, protocol and implementation, fresh independent review, the additional Codex audit and separate final owner approval before any 14-day start. Never waive the mandatory catalogue correction.

## Checks and return

Cross-check coverage against the two recorded matrices and current controls. Syntax-check any fenced shell blocks individually with `bash -n` only, including failure branches. Report coverage counts, unrun work and unsafe or unsupported paths. Commit the procedure locally, then record its commit and checks in the handoff. No C12 commands or scenario execution.

## Progress

Lead completed the procedure below directly on main under the revised authorization. Inline Python matched all 20 C12 and 12 B03 IDs and passed each of four shell blocks separately through bash -n. Syntax and coverage only. No device commands, timing measurements or physical results.

## Supervised C12 procedure · revised for owner realignment

Lead completion on main after resumption. The earlier manual-only import and always-visible control assumptions are superseded. See STATE for actual physical results. Use the reconciled matrices in STATE and Build 002 agent 4 §§5–6 and Build 003 agent 4 Steps 1–8 by reference, with the safety and sequencing below. Never execute the old kill or reboot instructions.

### Safety card and B03-12

1. Require owner authorization for supervised testing and independent readiness review of exact integrated commit and SHA-256. Use Build 003 Step 2 audit commands only. Match hash, signer, v2, com.reflect.launcher 4/004, REFLECT Data Collector, API 30/35, only PACKAGE_USAGE_STATS and narrow MAIN+LAUNCHER queries, backup off, only exported singleTask MAIN+HOME+DEFAULT HomeActivity, no services/static receivers/providers. Use Step 1 to verify exactly one authorized device in `adb devices`, RMX2189, Android 11/API 30, UI version, RAM, USB, power, navigation, software lock and double-tap wake, original rotation/font/display, Usage access OFF. Keep USB connected and laptop authorized. No physical power button or reboot.
2. **Before install**, prove `adb shell am start -a android.settings.HOME_SETTINGS` opens the picker or `adb shell am start -a android.settings.SETTINGS` → Default apps → Home app. Explicitly select System Launcher, press Home and verify stock visually and via both checks below. Match original stock component exactly (previously com.oppo.launcher/.Launcher). On lag or disagreement reopen, reselect and repeat. Require confirmed shutdown below. Recheck hash immediately before Step 2 update with `adb install -r "$APK"`. Confirm installed version and stock again. Preserve prior rows and files. No clearing, migration, downgrade or uninstall of REFLECT.
3. Re-prove picker. In another terminal outside Git and sync use Step 4 with a fresh private build004 directory, umask 077 and only `adb logcat -v threadtime -s ReflectHome:I`. Mark old buffered lines and exclude them. Select verified REFLECT label in picker, press Home, verify visually and twice by resolver. Confirm responsive list, Tools, reachable recovery, fresh callbacks, schema v1/export v1 and writeErrors=0. Note retained development counts. Diagnostics must contain no app inventory, target package/class/label or profile serial. Known row tap has hasTarget=true.
4. **Stop and restore immediately** on crash, freeze, missing recovery, resolver disagreement, dropped capture, surprise permission, privacy issue, data loss, verification/write failure, false selection or USB loss. If disconnected use shade → Settings → Default apps → Home app, restore stock manually and reconnect/reauthorize before checking. Preserve evidence and keep supervised. No bypass or escalation.
5. **After every session or stop**, use proven picker, explicitly reselect stock, press Home, verify visually and twice. Only then check remote shutdown. If PID persists, wait and recheck. Only for owner-approved cleanup after reconfirming stock, use Step 8 Settings → Apps → REFLECT Data Collector → Force stop. Never force-stop active Home. Repeat shutdown checks. Require empty PID, remote status 1, completion marker, no errors and matching stock. Any missing evidence means unconfirmed. Stop filtered capture with Ctrl+C. Restore original navigation, rotation, font/display, fixture state and Usage access OFF. Confirm in UI and `adb shell cmd appops get com.reflect.launcher GET_USAGE_STATS`. Repeat visual, both resolver checks and shutdown, then restore USB debugging last.

```sh
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME &&
  sleep 3 &&
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

```sh
adb shell 'pidof com.reflect.launcher; rc=$?; echo "REMOTE_PIDOF_STATUS=$rc"; test "$rc" = 1' &&
  echo "ADB completed remote check" &&
  adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

### Grouped visits and evidence

Owner correlates private action windows, generic A/B targets, visible destination and callbacks with wall ms, zone/offset, boot-relative elapsed, PID/run, instance, session key, numeric selection and exported IDs. Log contradictions as FAIL, absent trigger, clock ambiguity or dropped evidence as INCONCLUSIVE. Record each branch separately. Require zero taps/results/launch rows outside deliberate live app clicks. Review actual focus, pause, stop, lock, configuration and gap evidence with owner before changing session rules. Reopen Tools to read fresh status after returns.

| Cases | Action and evidence |
|---|---|
| C12-01, C12-02, C12-03, B03-06 | Verify fixed populated alphabetical list. Compare three harmless rows over two launches. Match duplicate hints and selected package/class@uSerial locally. Keep @u_unknown, profileSerialUnknown, missingLabel and profile cases open if absent. No display hashes as durable IDs. |
| C12-04, C12-05, C12-06 · F6/F8 | Tools alone exposes notes, recovery and collector controls, including during loading and any natural error. Test both Settings routes, Back twice, scroll both ways in both orientations and reversible large font/display, then restore. Try obsolete harmless row only if visible during refresh. Require disabled stale rows, no duplicate bindings and reachable controls clear of insets. No forced loading failure. |
| C12-07, C12-08, C12-09 | From settled Home tap A, then try two quick intentional taps on another visit only if safe. Each registered click requires one distinct paired appTap → launchResult and one durable row after entry. Distinguish requested from visual open. Prevented second click remains untested. Only if a harmless unavailable test row exists, check failed plus fixed category, no exit from failure alone, feedback and valid retry with new ID. |
| C12-10, C12-11, C12-17 · F3 | Return from Settings, scroll down, invoke Home three times, observe focus flicker if present, switch via `adb shell am start -a android.settings.SETTINGS`, return. One retained zero-selection visit before departure. No split, extra automatic import or reset on repeated Home or focus alone. New visit starts at first row with Tools closed. Count lagged focus, unknown state or association. |
| C12-12, B03-08 · F4/F8 | Return from A, software lock on Home, double-tap wake, pause locked, unlock into Home. Repeat ending in Settings. Check one exit on lock vs prior stopped departure, shortcut interference, late flags, missed SCREEN_ON, no entry while locked or from USER_PRESENT alone. Direct Home unlock opens fresh session at top. Check genuine prior persists with increased age if no intervening real app. |
| C12-13 · F2/F5 | Rotate landscape → portrait → landscape, restore. Same PID and changed instance demonstrate recreation. Check changingConfigurations/isFinishing, no split solely for rotation. If non-config destroy without stop occurs, review provisional destroyedWithoutStop exit exactly once, no carried session. Otherwise branch untested. |
| C12-14, C12-15, C12-16 · F3 | From Home open Recents and dismiss, repeat selecting Settings. From Settings open Recents and return there without spurious Home entry. Expand/dismiss shade, repeat opening an available benign test notification only. No content inspection. Compare callbacks, visits and exclusions for interruption vs departure. |
| C12-19 | If reversible and supported re-prove external recovery, change gesture to 3-button, repeat C12-05/11/14/15/16, note differences, restore original and recheck recovery. |
| C12-18, B03-11, C12-20 | Abrupt death BLOCKED by Realme permission denial. No retry or bypass. Reboot SKIPPED for safety. Separately, with approval export, record P1/R1, perform full stock restoration and confirmed shutdown, re-prove preflight and reselect REFLECT with fresh capture. Require P2 and R2 both different, processStart, fresh entry, no invented prior exit, openAcrossProcessStart for old open rows. Select, import and export. Verify committed history, exits, cursor, sequence and unique IDs within each namespace across runs. Controlled restart does not demonstrate abrupt death or boot. |

### Collector checks during visits

- **B03-01, B03-02, B03-03.** Before granting, verify automatic permissionDenied attempt with zero counts and explicit gap, missingUsageAccess with blank context. Export before grant. Via Tools → Usage access settings grant manually only after acknowledging first incremental query without history requests all Android-retained usage. Confirm app-op. Before any manual action compare every fresh homeEntry to one automatic attempt, including picker/Settings returns. Controls, repeated Home, focus changes and scroll alone trigger none. Distinguish manual “Import usage events” and “Re-import last 1h” by notes. Verify incremental resumes at first hole without a 24h cap. Check recent overlap dedup positive if prior recent data, raw = inserted + deduplicated, per-batch usage counts, unique keys, original indices, multiplicities and absent historical elapsed. Denied/failed/partial attempts cannot advance coverage. Mark absent long interval, partial, permission and failure cases explicitly. No induced clock changes.
- **B03-07, B03-08.** Open A then B with Home returns, inspect automatic reconciliation before manual retry. Recompute latest genuine resumed event at/before entry and age. Require successful half-open query ranges continuously covering prior event through entry for resolved. Missing coverage stays pending with blank prior. Check noPriorRealApp, clockJump with blank age including dedup retry crossing L ≤ entry < H, same-ms order within batch, ambiguousUsageOrder across indistinguishable batches. Event timezone basis is import observation. Match actual exported package/class pairs privately with repeated isolated Recents, shade, benign permission dialog (if safely available, dismiss without grant) and plain-return controls. Exclude REFLECT and verified stock component including short/full forms. Retain policy v1 and unverifiedExclusions pending owner review. Missing, shared or uncertain components remain unverified. Quantify possible contamination, never guess IDs.
- **B03-04, B03-05.** Preserve INITIAL history. Compare settled unchanged scans. Only with approved disposable fixture absent originally, install, update same component with renamed label, then remove only that fixture. Re-enter and export after each step. Expect ADDED, UPDATED, REMOVED with launchability 0, old labels intact, no spurious sequence. On natural unreadable profiles/skipped entries require GAP and no false removals. Absent fixtures leave physical cases open.
- **Mandatory boot linkage.** From exports reconstruct whole batches on matching known boot with wall time ≤ entry and elapsed strictly earlier. Verify initial or complete replacement SNAPSHOT (completeSnapshot:N on all N rows), absent profiles replaced, subsequent deltas and exact historical labels. Unknown or pre-baseline gaps stay unlinked with catalogueTimeUncertain. A clean unchanged scan must restore later links without retroactive filling or redundant snapshots. Compare before/after reconciliation including rollback and tied times. Check actual cold/return evidence where present. Require synthetic multi-boot, unknown, partial → complete and altered suffix evidence. Never waive the correction.
- **B03-09, B03-10.** Use Tools → Export CSVs and fresh local-only SAF folder each time. EXTRA_LOCAL_ONLY is a hint. Cancel if provider/sync unclear. Require fresh lastExport=ok files=5 rows=… verified=true and zero write errors. Check all five v1 ordered headers/widths, strict UTF-8 RFC-4180 records, CRLF, empty unquoted nulls, Unicode and disposable comma/quote/embedded newline label if available. Compare counts, IDs, links and DB-stream read-back at snapshot time, allowing only traced later writes. Process gaps and metadata lack separate CSVs. Reconcile flags and counts separately and hold on material missing evidence. No spreadsheet opening. Keep originals local, Android modes may remain 770/660. Require owner acceptance of access and retention. Privately copy only these five over USB, match each SHA-256, enforce 700/600 laptop modes outside Git and sync. Never upload or share raw data.

On any detected wall reversal stop, restore stock and isolate affected evidence for review. A reversed query [high, low) in import_log marks [low, high) unusable even after a later success. Subtract each exported `clockJump:backfillMs=H>L` interval [L,H) too. New resumes from an overlap can precede the first observed rollback time. Split coverage there before checking the previous event through entry. No stale carry across the split. A wall-future change already observed in elapsed time must leave the entry unlinked until a new complete baseline. Check pre-change and post-recovery labels independently.

### Resource measurements on this exact build · F6

Use two matched 180-second pairs, idle → active then active → idle, after 30 seconds settled per window. Keep USB attached, matched charging, brightness, screen on, power mode, access grant, navigation and layout. Shorten both arms together if needed to avoid timeout and report actual duration. Idle is untouched Home. Active is two top-to-bottom scrolls and returns, Settings control → warm Home refresh, one harmless row launch → Home, automatic imports and reconciliation, one manual overlap and one verified local export. Wait for completion, record actual counts and picker time, rest for balance. Take a reference export before pairs. Separately time first cold startup after confirmed shutdown, and rapid selection and exit while a large import runs. Check whether queued events persist before the next export and across controlled restart. No unsafe process tests.

At both endpoints take one manual snapshot in the same order. Record wall and uptime seconds, candidate, UID, PID and process changes, power and workload. Use only supported scoped commands. Verify one process with matching UID and unchanged start time. If unsupported or denied, record unknown and move on. No polling, resets, global dumps, extra services or privilege changes.

```sh
pkg=com.reflect.launcher
adb shell date +%s
adb shell cat /proc/uptime
adb shell dumpsys package "$pkg" | grep -E '^[[:space:]]*(userId|versionCode|versionName)='
adb shell getconf CLK_TCK
pid=$(adb shell pidof "$pkg") &&
  if [[ "$pid" =~ ^[1-9][0-9]*$ ]]; then
    adb shell ps -p "$pid" -o PID,UID,RSS,TIME
    adb shell cat "/proc/$pid/stat"
    adb shell dumpsys meminfo "$pid"
    adb shell dumpsys gfxinfo "$pkg" framestats
    adb shell pidof "$pkg"
  else
    printf '%s\n' 'Discard uncertain PID sample' >&2
  fi
adb shell cat /proc/uptime
```

Use package-scoped batterystats and jobscheduler only if supported locally. Enter the verified primary app UID (e.g. 10123) and compact form (e.g. u0a123). Check the mapping and reject shared/ambiguous counters.

```sh
if [[ "$app_uid" =~ ^[0-9]+$ && "$uid_tag" =~ ^u[0-9]+a[0-9]+$ ]]; then
  adb shell "dumpsys batterystats --charged com.reflect.launcher | sed -n -E '/^[[:space:]]*Uid ($uid_tag|$app_uid):/p; /^[[:space:]]*($uid_tag|$app_uid):[[:space:]]*$/,/^[[:space:]]*(u[0-9]+[ais][0-9]+|[0-9]+):[[:space:]]*$/p'" |
    grep -Ei 'Uid |Total cpu|wake lock|wakeup|job |job completion|alarm'
  adb shell 'dumpsys jobscheduler com.reflect.launcher | grep -F "com.reflect.launcher/"'
else
  printf '%s\n' 'Skip UID measurements until identity is verified' >&2
fi
```

- CPU seconds = delta of process stat fields 14 + 15 divided by CLK_TCK, confirming field 22 unchanged. Use coarse TIME or scoped UID CPU time if needed. One-core percent = 100 × CPU seconds / actual duration. Record PSS/RSS level and change in reported units, optional matched midpoint sample. Sampled maxima may miss peaks.
- Compare same-basis cumulative UID mAh, job completion/time, wakeup alarms and partial wakelock count/duration deltas. Separate pending jobs from executions, wakelocks from wakeups. Short windows, charging, sampling overhead, batching, rounding and resets can preclude estimates. Missing output does not establish zero. Cross-check scheduling in source and manifest.
- Record logical DB size from meminfo. For confirmed user 0 only, if ordinary shell can read metadata use Bash `adb shell stat -c '%n %s' /data/user/0/com.reflect.launcher/databases/reflect_collector.db{,-wal,-shm}`. Record individual and combined byte changes when known, missing WAL/checkpoint uncertainty otherwise. No DB reads. Compare table counts and per-file/summed verified CSV byte differences using `wc -c` on private copies, distinguish full snapshot retention cost.
- Measure onCreate or warm resume → entry where present, API request time from tap → result elapsed ms. Stopwatch first usable list, refresh → enabled rows, click → visible destination, import → reconciled status and picker confirmation → verified export separately. Include observer resolution and status delay. No direct rendering or reconciliation-only timestamps. Compare janky/total frame deltas when valid or new deduplicated valid FrameCompleted minus IntendedVsync in ms from ns. Note refresh rate, truncation, reloads, freezes, and visually assessed responsiveness if unsupported. Report each pair and active minus idle rates. No absolute targets or extrapolated daily drain.

### Evidence and readiness

Private worksheet per case or interval — candidate/hash, device/settings, UID/PID/run, times, actions, expected and actual outcomes, counts, durations, resource units, ambiguity, stops and restoration. Share only aggregate counts, generic cases and PASS/FAIL/PARTIAL/BLOCKED/INCONCLUSIVE with evidence type. No raw logs, inventories, serials, screenshots, notification content, identifiers or CSVs. F7 remains explicit. Standalone JVM and host substitutes do not establish Android behavior. Gradle JUnit executes zero tests.

### Final readiness cross-check · 2026-12-27

The physical record in [STATE](../../STATE.md) supersedes the preflight assumptions above. The owner approved the analysis choices in [spec §6](../../spec.md) and the evidence-based §7.1 exclusion amendment. Use §7 for the single collection and quality protocol. The earlier v1 match check tests fidelity to the original APK only. Always recompute the v2 feature. Never relabel a v1 export.

For Lab reproducibility, before scoring pin the NumPy version and archive one Generator(PCG64(1)) int64 array of integers [0,14), shape (10000,14), in row order. Resample saved outcomes by entry day with multiplicity, never retrain in shuffled order. Apply §6 to the observed and sampled launch-weighted rates. Linear percentiles use fractional zero-based index (n−1)p. Count undefined draws without redraws and show descriptive intervals on defined draws only. Disclose small-sample, correlation and model-selection limits. Compare every more complex level against all strictly simpler models even if one failed to advance. Retain the simpler incumbent unless the strict lower-bound rule is met.

See [STATE](../../STATE.md#independent-readiness-review-and-responses) for independent review and owner acceptance of the physical limitations, protocol and artifact. An explicit future start cut is a separate gate. No trial, further device work or collection authorized by this record.
