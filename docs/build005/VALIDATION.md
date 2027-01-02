# Freebuff · Build 005 · Recents in app mode

**EXAMPLE ONLY · NOT ASSIGNED · NO DEVICE AUTHORIZATION.** The founder accepted the completed session. No test is scheduled. This example shows the information Freebuff receives in one file. For a future assignment Codex must issue the current reviewed handoff and record its scope in STATE. Never infer permission from an APK, prior approval or this example.

## 1. Question and candidate

When REFLECT runs as an ordinary app under stock Home, does entering Recents lose the card, terminate the process, or both? Previously the founder saw no card, Android retained task references and logged exit reason 13. That combination alone does not identify a crash or its cause. This case isolates normal masked navigation. It cannot establish authenticated preview safety or default-Home behavior.

- Source `e9612b0cb133f6538538df23b44d10ccd54d7e72`. STROKE only. Ordinary pages allow capture. Authenticated pages and widgets use separate secure windows. No task exclusion change. Test only the public surface.
- Product `com.reflect.home`, versionCode 5, versionName 005, Android 11+, debug APK, 3,121,285 bytes, one v2 signer. Exact path, file digest and certificate digest below. Required installed baseline is this same APK. No installation, downgrade, runner, data edits or role change in this case. A different installed build requires a new handoff.
- Codex ran `product/check.sh` offline. Both APKs built, 14 host groups and both compiled policy checks passed, lint 0 errors and 6 warnings. Independent `privacy_review` rechecked source, APKs, signer and tests. Reuse accepted C12 evidence for both fingerprint locks, reversible Settings privacy, the empty-search screenshot and widget ownership. Do not rebuild or repeat those tests.

## 2. Preflight and safety

Use a dedicated Bash shell on the founder’s laptop with Git, GNU coreutils, awk, Java and Android build tools. Device blocks assume the local platform tool `/usr/bin/adb` on PATH. Run blocks individually in order in the same shell. The first block is local only. Any failed assertion stops the case. Never pipe this Markdown to a shell.

```bash
set -euo pipefail
cd /home/muzammilck/Projects/reflect
candidate=e9612b0cb133f6538538df23b44d10ccd54d7e72
apk=/home/muzammilck/.cache/reflect-build005/e9612b0/REFLECT-005-validation.apk
digest=b93b003112e41cb1179f67d494bfc8b78451c2010a59537ecbe66edc33bc154d
cert=4183292da9bf709bdf36e8fa84cba853cf4f63b0373f89d4475b3b20c23c0862
bt="$HOME/.cache/reflect-build001/sdk/build-tools/34.0.0"
git cat-file -e "$candidate^{commit}"
git diff --exit-code --quiet "$candidate" -- product
test "$(stat -c %s "$apk")" = 3121285
printf '%s  %s\n' "$digest" "$apk" | sha256sum -c -
signature=$("$bt/apksigner" verify --verbose --print-certs "$apk")
grep -Eq '^Verified using v2 .*: true$' <<<"$signature"
grep -Fxq 'Number of signers: 1' <<<"$signature"
grep -Fxq "Signer #1 certificate SHA-256 digest: $cert" <<<"$signature"
"$bt/aapt2" dump badging "$apk" | grep "^package: name='com.reflect.home' versionCode='5' versionName='005'"
```

**Before any ADB** require current assignment, explicit founder approval for this case, no active study, USB supervision and an unlocked Realme C12 RMX2189. Founder confirms System Launcher is selected and visible, shade Settings, stock software lock, double-tap wake and credential fallback work. Keep hands off during automated steps. Never use the broken power button, reboot, kill a launcher, bypass Realme restrictions, grant permissions, clear data or touch collector state. No screenshots, UI dumps, credentials, app lists, private paths, serials or raw traces in reports. Keep only filtered summaries. No uploads.

Stop immediately on lost supervision, disconnect, mismatch, unexpected prompt, exposure, instability or owner request. Follow §4 even on failure. A transport change requires fresh confirmation. If Bash exits, restore stock manually first. Under confirmed supervision rerun the local block and load the following helpers through the closing brace of `reflect_baseline` for recovery checks only. Never rerun the launch block during recovery. The remaining blocks are **inactive** unless separately authorized.

```bash
reflect_transport() {
  adb devices -l | awk 'NR>1 && NF {n++}
    $2=="device" && / usb:/ && / model:RMX2189 / && / transport_id:[0-9]+$/ {
      id=$NF; sub(/^transport_id:/,"",id)
    } END {if(n!=1 || !id)exit 1; print id}'
}
transport=$(reflect_transport)
reflect_shell() {
  test "$(reflect_transport)" = "$transport" || return 1
  adb -t "$transport" shell "$@"
}
reflect_stock() {
  test "$(reflect_shell cmd package resolve-activity --brief --user 0 -a android.intent.action.MAIN -c android.intent.category.HOME | tail -1)" = com.oppo.launcher/.Launcher
}
reflect_idle() {
  reflect_shell "pidof $1 >/dev/null; echo status=\$?" | grep -Fxq status=1
}
reflect_baseline() {
  test "$(reflect_shell am get-current-user)" = 0
  test "$(reflect_shell getprop ro.build.version.sdk)" = 30
  reflect_stock; sleep 3; reflect_stock
  reflect_shell dumpsys window | awk '/mCurrentFocus=.*com[.]oppo[.]launcher\//{ok=1} END{exit !ok}'
  reflect_idle com.reflect.home
  reflect_idle com.reflect.launcher
  reflect_shell cmd appops get --user 0 com.reflect.launcher GET_USAGE_STATS | grep 'GET_USAGE_STATS: ignore' >/dev/null
  reflect_shell settings get secure enabled_accessibility_services |
    awk '/com[.]reflect[.]home\//{bad=1} !/^($|null$|[[:alnum:]_.]+\/)/{bad=1} END{exit (NR!=1 || bad)}'
  reflect_shell dumpsys device_policy |
    awk '/Enabled Device Admins/{ok=1} /com[.]reflect[.]home\//{bad=1} END{exit (!ok || bad)}'
  reflect_shell 'p=$(pm path --user 0 com.reflect.home | cut -d: -f2); test -f "$p" && sha256sum "$p"' |
    awk -v d="$digest" '$1==d{ok=1} END{exit (NR!=1 || !ok)}'
  echo 'Stock, idle processes, access and installed APK verified'
}
reflect_baseline
```

Expect one USB target, user 0, API 30, stock foreground and twice resolved, product and collector absent from running processes, collector Usage access ignored, product admin and accessibility lock off, identical signed APK. Otherwise BLOCKED. Do not fix a mismatch automatically.

## 3. Ordered checks and measurements

1. **Launch once.** No warm-up. Use the idle product under stock Home. Expect status ok, exact product activity and masked STROKE. Founder confirms usability without naming any app. Record Android launch state and TotalTime in ms separately from perceived readiness. If not COLD, omit the cold timing comparison.
2. **Establish a baseline** immediately before Recents using the snapshot below. Record PID locally for comparison, cumulative total/janky frames and latest exit timestamp/reason. Never report the PID or unrelated process details.

```bash
reflect_snapshot() {
  reflect_shell 'pidof com.reflect.home; echo status=$?'
  reflect_shell dumpsys gfxinfo com.reflect.home |
    awk '/^Total frames rendered:|^Janky frames:/{print}'
  reflect_shell dumpsys activity exit-info com.reflect.home |
    awk '/ApplicationExitInfo #/{n++} n==1 && /timestamp=|reason=/{print $1,$2}'
  reflect_shell dumpsys activity recents |
    awk '/Recent #[0-9]+:/{seen=1} /com[.]reflect[.]home[\/ }]/ {n++}
      END{print "Recents references", (seen ? n+0 : "unknown")}'
}
reflect_stock
reflect_shell am start -W --user 0 -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n com.reflect.home/.HomeActivity |
  awk '/^Status: ok/{ok=1} /^Activity: com[.]reflect[.]home\/[.]HomeActivity/{app=1}
    /^(Status|LaunchState|TotalTime):/{print} END{exit !(ok && app)}'
reflect_snapshot
```

3. **Founder only.** Open Recents once without swiping any card away or clearing apps. Report whether the REFLECT card exists and whether any protected information is visible. While Recents is open run `reflect_snapshot`. If the card exists and is safe, founder taps it once. Record whether STROKE returns usable and masked. Run `reflect_snapshot` again. If absent, skip the tap and recover. Do not force a relaunch or infer a crash from an absent card.
4. **Compare.** Report same/replaced/absent process and new exit timestamp/reason relative to baseline. Subtract frame counters only across a surviving PID and nondecreasing counters. Report janky/total deltas for that interval. Missing counters, zero frames or a restart invalidate that frame comparison. One navigation trial only characterizes this transition. No battery, throughput or speed claim.

## 4. Recovery and report

Founder returns to stock Home. If needed use shade → Settings → Default apps → Home app → System Launcher. Never select REFLECT Data Collector. On USB loss use this manual route and stop automation until supervision and the target are reconfirmed. Verify stock visually and run `reflect_stock; sleep 3; reflect_stock` before stopping anything. If REFLECT persists, have the founder use Settings → Apps → REFLECT → Force stop and return Home. Never stop an active Home. Run `reflect_baseline` again. Preserve installation, data, widget ownership and settings. Escalate incomplete recovery immediately. Do not claim safe closure while disconnected.

Grade launch, card visibility, preview privacy, return and recovery independently. **PASS** requires direct evidence of each expected result (usable masked STROKE, visible card, no protected preview, usable masked return, restored baseline respectively). **FAIL** means a directly observed violation. Report process loss separately from card behavior. **BLOCKED** means a prerequisite, safety stop or missing measurement prevented a verdict. A missing card fails visibility and blocks preview and return. **NOT TESTED** means deliberately omitted or outside scope. Give the reason. Distinguish founder reports, OS counters and reused evidence.

Return only this summary to Codex, who owns diagnosis and corrections.

```text
Handoff revision / candidate / APK SHA-256 / signing match / device and OS / Home role / approval scope
Case | verdict | expected | observed | source | reproduction or blocker
Activity ms and state | PID continuity | janky/total delta | new exit reason | limitations
Recovery | stock visual + two resolutions | processes | access | data | unresolved risks
```
