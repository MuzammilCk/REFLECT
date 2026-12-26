# Build 004 · Agent 3 · Synthetic export and chronological replay

- Branch `reflect/build004/agent3` in `/home/muzammilck/Projects/reflect-worktrees/build004-agent3`.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md`, `docs/context.md` and this contract. Follow the shared Build 004 Gate A bounds, checks and return procedure.
- Base `3dfb375b4d8d1f3b160b865817fa141cfc65c920` plus the common coordination commit (initial worktree HEAD, pinned in the dispatch). No prerequisite worker. Verify branch, HEAD and clean status before starting.

## Objective and scope

Provide an independent synthetic end-to-end test of exported experimental evidence and chronological replay under spec §§1, 3–8, particularly the §8 fixture checklist. Use the existing provisional five-file contract and test harness. This assignment is limited to a test oracle in the JVM test tree. No production or REFLECT Lab engine, personal data, evaluation run or parameter decisions.

Writable paths only

- `app/src/test/java/com/reflect/launcher/{ExportReplayChecks,ReplayReferenceChecks}.kt`.
- `app/src/test/host/ExportReplayHost.java`.
- `docs/build004/agent3/TASK.md`.

All other code and records are read-only. Use CollectorSchema, CsvExporter, CollectorStore, CatalogueLogic, UsageImportLogic, the existing host stand-ins, CollectorIntegrationChecks and CollectorPersistenceChecks as references. Build against their current signatures. No dependency on unmerged symbols, changes to shared helpers, real data reader CLI or checked-in datasets.

## Deliverable and checks

1. Generate a compact synthetic multi-day sequence through the production persistence → context reconciliation → verified five-stream export path. Use the existing host API with distinct synthetic sessions, taps, import logs and catalogue batches. Parse actual closed CSV output in memory. Independently check expected headers, version evidence, RFC-4180 counts, Unicode and comma/quote/CRLF label round trips, nulls, identity and referential integrity, totals vs source, gaps and tamper detection. Identify missing information honestly. Include negative fixtures for invalid chronology, duplicate IDs, corrupted records and unresolved links.
2. Reconstruct the candidate set, historical labels, prior context and age at each entry **from the five files**. Compare with hand-derived expectations independent of production resolver output. Include add/update/remove and profiles, earlier vs later scans, wall rollback, incomparable clocks, unlinked entry, overlapping imports, same-ms cases with known order and gaps. No later app, label or selection may change an earlier prediction. Mutate the future suffix to prove prefix invariance. Reuse Build 003 checks by reference rather than reproducing their entire suite. Agent 1 owns the specific new cross-boot recovery regression, agent 2 the storage fault cases.
3. Freeze predictions at Home entry, score a confirmed eligible selection before updating counts, never train on usage, failed requests, interruptions, direct switches or zero-selection visits. Retain and account for exclusions and ambiguous/mismatched records without silently resolving OPEN policies. Include unseen targets, cold and empty sets, prior app still eligible, changing K, all local block boundaries and identical eligible rows across all six frozen §5 distributions. Check normalization, the K=30 example, reciprocal distinct recency, unseen contexts, equal mixture, deterministic historical tie order and numerical equality against exact small examples.
4. Check known HR@1/3/5, MRR, coverage, daily denominators, unseen and exclusion counts. Use hand-specified whole-day paired resamples with identical indices across models, unequal day sizes, zero-launch days, and the strict lower-bound rule including zero. Clearly label illustrative aggregation and unresolved bootstrap, tie and eligibility choices. No final seed, thresholds, tuning or real results.
5. Compile and run the new standalone reference checks and `ExportReplayHost` per the shared instructions. Document invocation, expected vs observed synthetic totals, deliberate negative controls, limitations and issues by file/line. The oracle must run on the common baseline. Keep any demonstrated production discrepancies visible for integration, never weaken expectations to force a pass. Codex will rerun on merged code.

## Progress

Lead incorporated the uncommitted worker 3 draft at db5d343, completed the replay host and corrected the hand-computed historical rank in 22131a9. See STATE for exact synthetic evidence. No separate worker handoff or experimental analysis.
