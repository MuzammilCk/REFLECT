# REFLECT — current state

## Active work · sole authorization record

**2026-12-27 · Build 004 complete. Experiment 001 READY, NOT STARTED.** No approved start or end date. Only separate explicit owner approval naming a future Asia/Kolkata midnight permits supervised setup and the verified private checkpoint under [spec §7.3](spec.md#73-collection-and-recovery-protocol). No automatic start, trial, model scoring on personal data or access to the device in the current work.

The owner authorized parallel development after the Product Manager audit was written. Its assessment supports readiness. The later owner direction controls timing. These tracks can progress independently.

| Track | Authorized now | Next gate |
|---|---|---|
| Scientific tooling | Python Lab using generated data only. Exact models, chronology, statistical analysis and regressions. | During observation only approved integrity checks may inspect study exports. Require final reconciliation, owner quality review, dataset freeze and Lab parity before any real scoring. |
| Design | ChatGPT, Gemini and Claude define interactions, presentation and visual identity. [Engineering brief and questions](context.md#build-005-engineering-brief-for-the-design-team). | Request one launch and one recovery flow with states, cancellation, fallbacks and observable checks. No mockup or gesture is approved. |
| Engineering | Lead assessed Android foundations. Preserve separate application identity, storage and outputs. No product Android changes yet. | Implement the corresponding Build 005 slice once its interactions have owner approval. Visual work can continue alongside it. Keep product builds off the study phone during observation. |

Build 005 is the first complete personal daily driver with early explicit preference control. The [provisional Experiment 002 gate](context.md#after-build-005--provisional-experiment-002) evaluates live benefit before expanding into exploratory stages 4–7. No later study, sensor or intelligence mechanism is authorized.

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
