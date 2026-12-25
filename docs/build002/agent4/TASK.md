# Build 002 · Agent 4 · Independent acceptance tests and C12 recovery

## Assignment

- Status at dispatch is assigned for wave 1. The owner dispatches manually.
- Work only in `/home/muzammilck/Projects/reflect-worktrees/build002-agent4` on `reflect/build002/agent4`.
- Prerequisite is accepted Build 001 with authorization at `9a69a85` and owner rules at `b365f8297154d9966b5e41a658645883fe3156b9`. Base is the single direct child of that rules commit adding these four contracts on main. Match initial HEAD to the full dispatch SHA, check branch and clean status and record that SHA before edits. No other wave 1 contribution is required.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md` §§1–4 and relevant parts of §§7–8, `docs/context.md` and this contract. Use only the recorded C12 summary and synthetic cases. The archived procedure in `docs/build001/agent3/TASK.md` is reference only.
- Write only the following repository paths in your worktree. All other paths, including shared controls, other tasks and other branches, are read-only.

- `docs/build002/agent4/TASK.md` (test procedure and progress below)

## Objective and interfaces

Independently design reproducible acceptance tests for the owner and review the three contracts for missing cases or incompatible assumptions. This assignment is procedure and test design only. The fresh verifier will review the actual candidate later. Read the three sibling contracts, the existing probe and archived safety procedure without changing them. Put the owner procedure, synthetic cases and traceability matrix in this task only. No test programs, separate files, raw traces or device execution.

## Deliverables and checks

- Map §3 Build 002, §4 and the relevant §8 checks to specific steps, expected observations, failure conditions and inconclusive outcomes. Distinguish frozen expectations from unresolved C12 behavior. Compare the planned LauncherScreen callback, ProbeLog.currentSessionId, AppLaunch.select and diagnostic fields across the three contracts. Report inconsistencies for Codex to resolve. No edits to other assignments.
- Supply independently reasoned synthetic event sequences and expected counts or invariants for Home entries and exits, IDs, entry versus tap times, tap/result pairs, unsuccessful requests and gaps. Cover the five STATE observations, repeated Home and scroll, departure and return, no selection, lock, unlock Home versus elsewhere, recreation, interrupted Home, varying callback orders, unknown state and lost process continuity. Include negative cases and identify which cannot be decided by prior evidence.
- Provide supervised C12 tests for alphabetic stability, duplicates, profiles if available, empty/error or synthetic substitutes, refresh, usable recovery, Back, layout, repeated taps, correct chosen target, failure then retry, Recents, shade, notifications, direct switches and recovery actions. Distinguish request success from visible launch. Include safe alternatives or pending cases when forcing failures would be destructive. Do not prescribe changing personal apps or collecting private content.
- Include exact owner-only commands for identifying the authorized device and current stock Home, checking the reviewed APK and safe install/update from Build 001, proving external ADB Home settings and Settings fallback before switching, filtered local diagnostics outside Git, stopping on trouble, restoring and verifying stock Home after each session, then confirming REFLECT shutdown. Never force-stop the active Home. Include navigation/OS/RAM notes, log gaps, privacy and minimal non-sensitive reporting. No reboot stress campaign, collector or collection.
- Review coverage and safety order, syntax-check the proposed shell blocks with `bash -n` without executing them, and document actual results. Report any contract or evidence gaps with task/section, consequence and test case. Leave each physical result pending. A complete procedure is the deliverable, never a pass claim.

## Limits and handoff

Build 002 only. No device access, raw data, personal logs, screenshots, private content, network, new permissions, broad visibility, telemetry, persistent or scheduled work, dependencies, usage access, storage, historical catalogue, export, model inference, adaptive features, experiment collection or later scaffolding. No production code in docs. Stop and report any contract conflict, missing path or needed amendment before expanding scope.

Before each local commit stage only assigned files, inspect `git diff --cached --name-only` and `git diff --cached` including notes for privacy and scope, and run `git diff --cached --check`. Commit the procedure and test matrix first. Separately commit progress here with the first commit ID, baseline, changes, exact commands and actual outcomes, unrun checks, assumptions, blockers and handoff notes. Mark at most ready for integration. Return both hashes, branch, base, changed paths, evidence summary and final `git status --short --branch`. Report failed or blocked work honestly. Leave the worktree intact. No merging, pushing, integration edits, verifier claims or stage changes.

## Test procedure and matrix

Pending worker preparation. All device checks are unrun.

## Progress

Assigned. No worker results recorded.
