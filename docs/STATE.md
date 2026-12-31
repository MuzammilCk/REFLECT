# REFLECT — current state

## Active work · sole authorization record

**2026-12-31 · Build 005 implementation and supervised pre-experiment C12 validation authorized.** The owner confirmed the primary RMX2189 and expressly superseded the non-study-device restriction for this phase. Follow [plan §8](build005/PLAN.md#8-delivered-candidate-and-supervised-validation) on supervised USB only. Preserve Build 004, its data and permissions. No power button, reboot, OEM bypass or active Home teardown. No release, unsupervised trial or daily-driver acceptance implied.

**Implemented baseline under delegated authority.** Choose either Space, launch a placed app by one tap or browse Everything, return to unchanged seats. An unavailable target retains its seat and opens repair, with cancel, explicit replacement, removal and stock Settings exit. Both Spaces share these semantics and keep independent arrangements. Use the [plan](build005/PLAN.md) for subsequent incremental implementation. Reversible defaults include manual hand selection, global appearance and shared widget surface. No new usage observation or prediction.

**Build 004 complete. Experiment 001 READY, NOT STARTED.** No dates approved. Only separate explicit owner approval naming a future Asia/Kolkata midnight permits supervised setup and the verified private checkpoint under [spec §7.3](spec.md#73-collection-and-recovery-protocol). All Build 005 activity is development only. Before setup ensure product and test packages are absent from the study environment with owner-approved cleanup. Reconcile the catalogue. Apply §7.3 to exclude pre-cut and straddling targets, start with empty history and ignore every prior event originally before S, including later imports. No automatic start, trial or personal-data scoring.

| Track | Current scope | Next gate |
|---|---|---|
| Scientific tooling | Frozen collector and isolated Lab, generated fixtures only. | Only approved integrity checks on study exports during observation. Final reconciliation, owner quality review, dataset freeze and Lab parity before real scoring. |
| Design | ChatGPT leads CURRENT, Gemini leads STROKE. Claude optional. [Direction and brief](context.md#build-005-engineering-brief-for-the-design-team). | Complete launch and repair flows per Space. Decide first use, hands, editing, protected actions and widget residence. No default Space or production UI approved. |
| Engineering | Native candidate implemented under the [Build 005 plan](build005/PLAN.md). | Verify stock escape and safe wake on the C12 before installing. No product Home on the study phone during observation. |

Build 005 is the first complete personal daily driver with early explicit preference control. The [provisional Experiment 002 gate](context.md#after-build-005--provisional-experiment-002) evaluates live benefit before expanding into exploratory stages 4–7. No later study, sensor or intelligence mechanism is authorized.

## Build 005 · native validation candidate, 31 December 2026

- Lead Codex integrated the launcher, storage and tests with parallel contributors for Spaces, Android actions and widgets in `fe7d8ac`. Recovery corrections and host SQLite coverage in `04921bd` and `84d48f9`. See [first use and recovery](build005/PLAN.md#8-delivered-candidate-and-supervised-validation). Distinct application `com.reflect.home` 5/005, min API 30, target 35, no requested permissions, disabled backups. One shared widget surface and global theme. No default Space. No automatic layout changes or use of research data.
- Product APK `product/launcher/build/outputs/apk/debug/launcher-debug.apk`, 3,063,032 bytes, SHA-256 `e479e2281080abc38ea92a9e7b1c601a5b7aacce3951359247f92d29c047cecb`. Locally debug signed with one v2 signer. No release signing decision. Preserve the Build 004 APK separately.
- Separate Android test package in `674e5f5`, `product/launcher/build/outputs/apk/androidTest/debug/launcher-debug-androidTest.apk`, SHA-256 `d97b7ab55484a4111a91c256c7e72511f0baf630febe62a0344d3fba6f90df21`. Built, never executed. Read-only reviewer verified both signatures, archives, hashes, test isolation and stock-first procedure. The launcher APK stayed identical. Read-only copies of both APKs are in `~/.cache/reflect-build005/674e5f5/`. No emulator or system image in this SDK.
- Offline reproduction from root with the existing tool cache and Python 3. Run `export CACHE="$HOME/.cache/reflect-build001"`, then `export JAVA_HOME="$CACHE/jdk" ANDROID_HOME="$CACHE/sdk" GRADLE_USER_HOME="$CACHE/gradle-home"`, then `product/check.sh`. Assembly, manifest checks, APK signature and standalone synthetic suites passed. Lint had zero errors and eight warnings (platform attribute, programmatic Views, strings and physical left/right alignment). Host evidence includes 12,000 synthetic layout measurements, policy aliases, parsing, independent Space edits, codec/reopen, widget IDs and actual Store rollback under injected multi-row failure with Python SQLite and Android substitutes.
- Independent read-only review found recovery lockout, private query and share replay, stale selection, alternate target and missing-profile issues. Rechecked corrections, manifest, evidence and exact APK at `84d48f9`. Recommended supervised non-study validation after stock escape verification. External Android chooser, destination app and provider behaviour remain outside REFLECT control.
- Lead ran instrumented temporary HTML copies offline in headless Chrome 159.0.8154.6. Both restored the left-hand day-one preset on reopening and returned focus after the simulated phone launch. STROKE reported 15 pass, T13 failed at 320/360 widths with 135/170% text, one untested. It also aborted on denied storage and bridged the synthetic private Camera gap. CURRENT reported 15 pass, two untested and no bridge. No edits to the references. Browser counts are author smoke checks, separate from native geometry and Android runtime evidence.
- **Initial preflight at 7423b4b, since superseded.** Lead Codex rechecked both SHA-256 values, byte equality to the archived pair, matching v2 signer and empty permission lists with `sha256sum`, `cmp`, `apksigner` and `aapt2`. Host `adb devices -l` showed only RMX2189, matching the study C12 model. No command targeted the phone. No install, capture, measurement, role or settings change and nothing to restore.
- **Target validation authorized. HOLD for daily use.** No Android runtime evidence yet. Open work includes both Spaces and shared Core, privacy, real adapters, role recovery, accessibility and rendering, profiles, restart, performance, the 20-object audit, independent launcher research, stock comparison and personal acceptance. Optional gestures, locking permissions, continuity and prediction remain deferred.

## Build 005 planning evidence · 31 December 2026

Codex reconciled the supplied local handoff with the source and test records in plan `7699e64`. Independent read-only review found and rechecked the first-interaction approval dependency and safe shutdown wording. The 55+ launcher review, 20-object audit, browser cross-tests and native evidence remain open. DC-004B requests native results before native authorization. The subsequent delegation allows the staged approach in §7. Retain the open evidence before acceptance.

`sha256sum -c SHA256SUMS.txt` passed for all eight local inputs under `docs/design/` (supplied untracked folder, manifest SHA-256 `adee9bc08cb4b6d76fecfd66a40d594af8cc333442cfd3595882ab049a4492a4`). Checked local links, `git diff --check`, production source against `f006cd8`, unchanged app, Lab and spec against `55b0c08`, and both frozen APK and policy digests. No browser execution, build, device access or new product test result.

## Independent readiness review and responses

- **Frozen collector** — com.reflect.launcher 4/004, `f006cd8501de07c425dc91b01dd56d0cb2a1f120`. Read-only local copy at `~/.cache/reflect-build004/f006cd8501de07c425dc91b01dd56d0cb2a1f120/collector-004.apk`. SHA-256 `0a81e5a010b7ac98bc42416ff987d236e303784290d78750ccca65974a6b4561`. Preserve the reviewed binary. No rebuild, update or reinstall during observation.
- **Data** — five-stream schema/export v1. Always reconstruct [policy v2](spec.md#71-frozen-previous-app-policy-v2) offline. Raw v1 flags are retained. The legacy `unverifiedExclusions` token alone cannot exclude a visit. V2 corrected 15/47 development contexts. Both resolver checks agreed on all 47 identities and ages. No experimental results.
- **Evidence** — owner accepted physical validation, artifact, contract, monitored limits, storage, retention and supervision. Independent readiness review closed at `81447d8`, recorded at `a50b3d1`. Last confirmed C12 state was stock Home, REFLECT stopped, Usage access off. Use the [safety card](build004/agent4/TASK.md#safety-card-and-b03-12). No physical power button, reboot or OEM kill bypass.
- **Accepted limits** — controlled and natural restarts only. Abrupt kill blocked and reboot unsafe. Multi-boot recovery, rollback, over-24-hour coverage, some catalogue and CSV cases are synthetic only. Resource measurements include one matched pair and unpaired active B. Battery attribution, true peaks and isolated import cost remain uncertain. Alternate UI and failure triggers were incomplete. Monitor daily, preserve gaps and pause for material degradation, loss or privacy concerns. Unsynced local exports, owner-supervised USB transfers and verified private encrypted copies only.

## Synthetic Lab · 2026-12-27

Lead implemented `f61322c` on `d0714fe`. Independent review found cross-visit order contradictions, skipped replacement snapshots and invalid evidence. Corrected in `642f0bf` and `50f2ad9`. Lead and reviewer passed 25 tests, including an independent check of 24 four-visit permutations. The audit clarification and generated five-file digest checks are at `62b9ce2`. A second independent review identified U+0085 CSV quoting. The lead aligned the fixture writer with Kotlin at `3ad1739`. Lead and reviewer both passed all 28 tests on that candidate. The lead reproduced byte-identical draw and report files across two runs. No changes to the Android tree, v2 list, frozen maths or collection rules.

From the repository root, run the generated fixture and tests using the isolated environment. Recreate if needed with `uv venv --offline --python /usr/bin/python3 lab/.venv` then `uv pip install --offline --python lab/.venv/bin/python -r lab/requirements.txt`. Tested Python 3.15.2, Unicode 17.0.0, NumPy 2.5.5.

```sh
lab/.venv/bin/python -B -m unittest discover -s lab/tests
lab/.venv/bin/python -B -m lab
```

The CLI accepts no dataset path. Ignored `lab/output/` contains synthetic-days.npy (10,000 paired draws archived before replay) and synthetic-report.json (checksums, denominators, six model scores and contrasts). The synthetic fixture contains 33 visits and 29 eligible targets, one failure and three visits without a selection. These checks make no claim about actual predictive value.

## Historical evidence

The full pre-compaction state log, including Build 001–004 commands, independent reviews, C12 matrices, private evidence locations and dispositions, is preserved in Git. Read it without changing the checkout with `git show 6f46c70e56cd18e85168a0749c7a30e19e6d3fda:docs/STATE.md`. The accepted Build 004 record is also available at `git show d0714fe:docs/STATE.md`. Original assignments remain under [001](build001/), [002](build002/), [003](build003/) and [004](build004/). Historical instructions do not authorize work.
