# REFLECT — agent rules and orchestration

Read `STATE.md` first, then the relevant sections of `spec.md` and `context.md`. `STATE.md` alone authorizes the active build and gate; `spec.md` defines requirements, not authorization. Context is reference material. The owner resolves conflicts and authorizes stage transitions.

## Non-negotiable rules

- Implement only the authorized scope. No future-engine scaffolding, speculative architecture, unnecessary dependencies or automatic advancement. Do not start the experiment without owner approval.
- Preserve the frozen experiment: no silent changes to definitions, metrics, model parameters, collection rules or acceptance criteria. Report conflicts and proposed amendments. Never tune on final evaluation results.
- Do not infer session boundaries before the owner reviews actual C12 traces. Emulator results cannot establish Realme UI behavior. Keep Home responsive and recoverable; no slow I/O on the UI thread.
- No background work, network access, telemetry, broad package visibility or sensitive observation permissions without explicit approval. No screen captures, accessibility monitoring, notification content or private app content in Experiment 001.
- Never fabricate build, test, device or measurement evidence. Distinguish executed checks, synthetic fixtures and pending physical-device tests. Keep raw device traces and personal datasets local; never commit, force-add, push, upload or pass them to external agents. Check staged changes, including task notes. Use non-sensitive summaries and synthetic fixtures instead.
- Preserve existing work and the four permanent Markdown files. No new permanent control document without demonstrated need and owner approval. Build-specific task records below are authorized coordination artifacts, not new specifications.

## Execution and accountability

The owner controls build transitions, scientific amendments, supervised device work and the separate start of collection. Codex may plan, implement, test and integrate directly within the authorized build. Record who authored changes and what was actually tested. Only the lead updates shared state. Keep useful existing worktrees, handoffs, history and reviewed artifacts. Do not push, discard changes, clean up worktrees or commit unrelated work without approval.

### Parallel work

- Use the active block at the top of STATE. Scientific tooling, product engineering and design can progress independently. Approval of one track never starts observation, unlocks real-data analysis or approves another track's interface.
- Preserve the reviewed Build 004 Android tree, APK digest, export contract and v2 list. Run Lab in its own Python environment with generated data. Never place a real export in a checkout, test, report, design brief or external agent session. Keep scientific outcomes hidden until the authorized quality and analysis gates.
- Develop approved product slices separately from the collector with a distinct application ID, storage and build outputs. Never update the collector with a product APK, add a product Home to the study device during observation, or share its database. For RCL-001 follow the [register amendment](docs/design/03_Design_Decision_Register_v4.md) and [active gate](docs/STATE.md). STROKE is the sole spatial foundation. Preserve legacy CURRENT data and the reviewed rollback artifact. A design objective alone never authorizes production edits, a build or migration.
- The independent Innovation Lab may explore interactions and visual direction in parallel. The founder decides the experience. The lead assesses feasibility and implements only authorized work. Treat illustrative screens as proposals. Share non-sensitive constraints, decisions and synthetic scenarios only. Keep the brief in context and the current handoff in STATE.

### Review and release

- Inspect Git, the current build record, active assignments and prior evidence first. Prefer the smallest change that addresses demonstrated risk. Reuse unchanged evidence and run targeted regression checks plus the relevant integrated checks. Keep production paths covered. Never claim a fixture proves OEM behavior.
- Delegate when independent work materially helps. Use separate branches or worktrees for concurrent writers where useful, agree nonoverlapping paths and interfaces, and review actual diffs. Reuse existing task records for significant handoffs. No fixed worker count, blanket handoff stop or mandatory new coordination cycle. Preserve partial work, record provenance and take over explicitly when necessary. Do not claim an absent worker report.
- Before local commits inspect staged paths and contents, including notes, check whitespace and privacy. Record candidate commit, artifact digest when available, relevant commands, results, exceptions, remaining risks and next gate concisely in docs/STATE.md. Keep raw evidence outside Git.
- Judge defects by impact on observed contexts, missingness, historical availability, temporal leakage, model comparisons, safety, privacy and recoverability. Repair material bias or silent corruption. Quantify detectable uncertainty and seek explicit disposition for remaining limitations. No invented error budget. Optimize measured costs on the C12.
- **Require a fresh independent read-only verifier who did not author the candidate.** Delegate adversarial review of the exact candidate, artifact and evidence before physical testing. Require severity, file/line, reproduction, limitations and readiness recommendation. Correct material findings and independently recheck affected paths. A recommendation grants no owner approval.
- Before any physical operation require explicit owner authorization and a reviewed recovery procedure. Keep the C12 supervised, stock Home restorable and USB connected. No physical power button, reboot, unsafe kill or OEM bypass. Restore stock, verify shutdown and undo settings after every test.
- Freeze the reviewed implementation, export contract, eligibility and method decisions and protocol before collection. Require independent and owner review of validation and unresolved limits. Trials are development only and need separate authorization. Never begin the 14 days without explicit final owner approval. Keep future product ideas out of the instrument.
