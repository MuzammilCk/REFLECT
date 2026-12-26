# Build 004 · Agent 1 · Catalogue recovery and Build 004 identity

- Branch `reflect/build004/agent1` in `/home/muzammilck/Projects/reflect-worktrees/build004-agent1`.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md`, `docs/context.md` and this contract. Follow the shared Build 004 Gate A bounds, checks and return procedure.
- Base `3dfb375b4d8d1f3b160b865817fa141cfc65c920` plus the common coordination commit (initial worktree HEAD, pinned in the dispatch). No prerequisite worker. Verify branch, HEAD and clean status before starting.

## Objective and scope

Resolve the mandatory catalogue recovery blocker in production. Follow spec §§1, 3–4, 7–8 and the Build 003 final V02/V03/V07 evidence. The reviewed rollback protections must survive the correction. Give the validation artifact an unambiguous identity.

Writable paths only

- `app/src/main/java/com/reflect/launcher/{CatalogueLogic,CatalogueTracker,CollectorCoordinator}.kt` for catalogue scanning, boot cache and linkage only.
- `app/src/test/java/com/reflect/launcher/{CatalogueChecks,CollectorCoordinatorChecks,CatalogueRecoveryChecks}.kt` and optional `app/src/test/host/CatalogueRecoveryHost.java` for targeted checks.
- `app/build.gradle.kts` only for versionCode 4 and versionName "004". Keep the existing package, SDKs and toolchain.
- `docs/build004/agent1/TASK.md`.

Read-only dependencies include CollectorCoordinatorLogic, CollectorStore, CollectorSchema, CsvExporter, session observations, host stand-ins and Build 003 agent 3's tracker record. Preserve the existing diff, reconstruction, tracker, coordinator and store call contracts. Agent 2 owns persistence and usage resolution. Do not rework those paths.

## Required behavior

1. Demonstrate the failure in the current `diffCatalogue` / `reconstructForEntry` path. A wall-eligible old or null boot batch can veto every later link. A clean, unchanged scan on a new boot may emit no rows. A delta or partial snapshot alone cannot establish a new baseline.
2. Restore a **complete, export-reconstructable same-boot baseline** when reliable identity returns, even if membership and labels are unchanged. Use existing INITIAL/SNAPSHOT and gap semantics. Make a complete recovery distinguishable from a forced partial scan in exported evidence. Explain the exact eligibility and replacement rule, including profiles absent from the new baseline. Avoid redundant snapshots on subsequent healthy scans. Never erase prior history, mix epochs or lose durable sequence ordering.
3. Apply the same bounds to live entry and later reconciliation. A complete baseline and its applicable whole batches must be known by entry on both wall and monotonic clocks and comparable by boot. Older sessions retain defensible older links. A later scan cannot fill an earlier hole or change historical membership. Unknown, invalid, empty or incomparable evidence stays explicit with no invented link. A missing boot must not poison later entries once good observations return. Keep boot reads off the main thread and scan timestamps after enumeration.
4. Guard normal and forced scans against skipped entries, inaccessible or partially enumerated profiles, unknown identity and false removals. Keep truthful gaps. Cover deterministic duplicate labels, profile IDs, install, rename, removal, no-op, and label history through recovery. No change to candidate eligibility, session inference or Home behavior.

## Deliverable and checks

- Exercise boot A baseline → boot B first entry before scan → clean unchanged B scan → later B entry → B delta → reconciliation of both boots. Repeat with null baseline, intervening unknown identity, first failed/partial recovery then success, elapsed reset, wall rollback, multiple boots and tied boundary times. Assert exact candidate identities, sequence, timing gaps, no transient future membership and stable repeated recomputation.
- Retain the existing 100/100 → entry 200/200 → 150/300 rollback and A/C out-of-order checks. Run `CatalogueChecksKt`, `CollectorCoordinatorChecksKt` and the new checks. Exercise production diff → store → reconciliation → verified export using the existing host API and re-read the exported evidence. Record before/after behavior and commands to rerun. Synthetic only, no device reboot.
- Deliver the narrow correction, version change, tests and handoff. Report any case the existing contract cannot represent before proposing a schema change.

## Progress

Lead incorporated the uncommitted worker 1 draft at db5d343 and completed boot/recovery checks at 22131a9 and 129ffdd. The latter also repairs a wall rollback after a delta. See STATE for integrated evidence. No separate worker handoff or on-device proof.
