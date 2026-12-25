# Build 001 · Agent 3 · Supervised C12 test and recovery plan

## Assignment

Read docs/STATE.md first, then AGENTS.md, docs/spec.md §§1–2.1 and docs/context.md. Only Home Probe is authorized. No future capabilities, permissions, network, external dependencies or device access.

Write the owner-facing procedure in this TASK.md only. Cover §2.1 prerequisites, actual OS/RAM/navigation, installation from app/build/outputs/apk/debug/app-debug.apk, package com.reflect.launcher, verifying stock component and external recovery before switching, scoped local-only capture, what to annotate, safe T01–T14 steps, restore/check after each session and stop conditions. Include receiver gaps (onCreate through onDestroy; process death), avoid assumptions, no screenshots or private content. No execution on a device, no raw traces or pass claims. Check scenario coverage and recovery order.

- Write only `docs/build001/agent3/TASK.md`. All other files read-only. No cross-worker imports.
- Base is the shared task-contract commit directly after d1e17da on main, initial HEAD of `reflect/build001/agent3`. Record its hash before edits.
- Verify with source or checklist review as above, `git diff --cached --check` and `git diff --cached` before commits. Codex runs Gradle and integrated checks after handoff. Physical checks remain pending.
- Deliver locally committed work and handoff here with commands, actual results, limitations, blockers and implementation hash (for procedure, commit procedure first). Mark ready for integration only. No merge or push.

## Progress

Integrated by Codex in `a02db3a`. Verified for supervised testing at `741a3ba`. Physical checks remain pending.

- Ready for integration from baseline dc3aa26895ae600ca3321db055c7795b2280b12c. Procedure committed as 8f9ff865a8dd0a2d7d048d00f8673884cb00ab42.
- Reviewed the checklist against §2.1. Inline Python assertions matched all 14 scenario IDs and checked the order of stock identification, recovery, capture, switch and restoration. All four shell blocks passed `bash -n` syntax checks. Reviewed `git diff --cached` and passed `git diff --cached --check`.
- No assignment blockers. Codex handles integrated build and review. No device or ADB commands run. Installation, recovery and T01–T14 await the owner with an authorized C12.

## Owner procedure · Build 001 only

All C12 tests are **pending**. Use the reviewed debug APK on the owner's authorized C12 under continuous supervision. Keep the laptop and USB cable connected. Save open work before restart tests. Never leave the probe as the everyday Home.

### 1. Identify the device and stock Home

Enable USB debugging and authorize this laptop on the unlocked phone. Run from the integration project root. After the first command, continue only with exactly one attached device, the C12, marked `device`.

```sh
adb devices
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell getprop ro.build.version.sdk
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

Check the actual model against RMX2189 and record Android release, API level (minimum 30), Realme UI version and RAM from About phone, current button/gesture mode and auto-rotate setting. Record the exact stock Home component locally before installing. Confirm in Settings that stock Home is selected. Stop if the component is ambiguous, a chooser appears or stock Home cannot be identified. Do not save device serials.

### 2. Install and prove external recovery

```sh
adb install app/build/outputs/apk/debug/app-debug.apk
adb shell am start -a android.settings.HOME_SETTINGS
```

Require successful installation. Stop for any conflict with an existing package. Visually confirm that the second command opens the Home picker with stock Home available. If it fails or lands elsewhere, run the fallback and find the default Home app through Settings.

```sh
adb shell am start -a android.settings.SETTINGS
```

Record the working command and exact taps. Leave stock selected, invoke Home and repeat the resolver command from step 1 to confirm the component. **Do not switch unless this external route works.** If the probe crashes, controls fail, or testing stops unexpectedly, use that command from the laptop immediately and follow step 5. If USB drops, reconnect and reauthorize or use system Settings via the shade to restore stock Home.

### 3. Capture and switch

Use a separate laptop terminal. Keep the capture directory private, local and outside all repositories and sync services. Repeat this block for each capture segment.

```sh
umask 077
trace_dir=$(mktemp -d "$HOME/reflect-probe.XXXXXXXX") && echo "$trace_dir" &&
  adb logcat -v threadtime -s ReflectHome:I > "$trace_dir/reflect-home-probe.log"
```

In the first terminal, use the proven command to open Home settings. Manually select **REFLECT Home Probe**, invoke Home and verify the resolver now names `com.reflect.launcher`. Check that Back leaves recovery controls reachable, system Settings opens, and the Home control reaches the picker or usable Settings fallback. Leave the probe selected only for these tests. Check the local log for new records with event, wall and elapsedRealtime milliseconds, PID, Activity instance ID, window focus, interactive, keyguard locked and device locked fields. Flag missing or unavailable values. Stop and restore if the probe is unusable or logging fails.

### 4. Exercise and annotate

For each attempt, note the scenario ID, action times, navigation mode, starting and ending screen types, action sequence, observed callback/broadcast order, state changes, PID/instance changes and gaps in private local notes. Separate any old buffered lines from current actions. Repeat ambiguous cases. Mark unperformed or inconclusive cases with reasons. Never record screenshots, notification contents or private app content.

| ID | Supervised action and observation |
|---|---|
| T01 | From Settings invoke Home once. Note when the probe appears. |
| T02 | Invoke Home again while the probe is visible. Record each press or gesture separately. |
| T03 | Lock from the probe. Note screen-off and actual lock separately if delayed. |
| T04 | Wake and unlock after T03. Check whether Home actually returns. |
| T05 | Open Settings, lock, wake and unlock. Check whether Settings returns. |
| T06 | From Home open Recents and dismiss back to Home. |
| T07 | From Settings open Recents. Pause before selecting anything. |
| T08 | Select a harmless existing task such as Settings from Recents. Note the destination type. |
| T09 | On Home expand the shade fully and dismiss without selecting anything. |
| T10 | From Home open the shade and tap a benign test notification that opens an app. Skip if unavailable. |
| T11 | Rotate Home to landscape and back with auto-rotate enabled. Check whether the Activity instance changed. Record blocked rotation or lack of recreation. |
| T12 | If supported, switch navigation mode in Settings. Verify recovery again and repeat T01–T11 in the other mode. Note any OEM restrictions. |
| T13 | Open Settings so the probe is behind it. Run `adb shell pidof com.reflect.launcher`, then `adb shell am kill com.reflect.launcher`. Invoke Home, recheck PID and inspect startup events. If a restart cannot be shown, mark inconclusive. Do not force-stop for this test or while REFLECT is Home. |
| T14 | With recovery still verified and unlock credentials available, restart via the power menu. Unlock, check which Home appears, reconnect ADB, restart capture in a new segment, rerun the resolver and verify the external recovery route. Note the capture gap and restore stock immediately. |

The receiver observes only while registered between Activity creation and destruction. Recreation, failed registration, process death and reboot can leave gaps. Logcat is finite and may lose or replay entries. Elapsed time restarts at boot. Do not infer sessions or guaranteed callback order from these observations.

### 5. Restore after every test session

Use the verified external route to select the recorded stock Home. Restore the original navigation and rotation settings. Press Home and visually confirm the stock launcher, then rerun the step 1 resolver and compare the exact component. Resolve any mismatch before normal use.

Switching launchers and stopping laptop capture do not guarantee the receiver has stopped. **Only after confirming stock Home**, run `adb shell pidof com.reflect.launcher`. If it returns a PID, use system Settings → Apps → REFLECT Home Probe → Force stop to end the probe. Check again for no PID and verify Home still returns to the stock launcher. If you cannot confirm shutdown, keep the phone under supervision and resolve it before ordinary use. Stop capture with Ctrl+C and restore prior USB debugging preferences once recovery is confirmed.

Record installation, recovery, restoration and outstanding checks in a non-sensitive summary. Keep raw logs and personal notes local, never commit, upload or send them to external agents. Reserve trace review for the owner and authorized local review. Stop at the Build 001 gate pending independent review and owner approval. Collection remains off.
