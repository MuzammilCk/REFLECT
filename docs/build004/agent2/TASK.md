# Build 004 · Agent 2 · Event ordering, persistence and recovery

- Branch `reflect/build004/agent2` in `/home/muzammilck/Projects/reflect-worktrees/build004-agent2`.
- Read `docs/STATE.md` first, then `AGENTS.md`, `docs/spec.md`, `docs/context.md` and this contract. Follow the shared Build 004 Gate A bounds, checks and return procedure.
- Base `3dfb375b4d8d1f3b160b865817fa141cfc65c920` plus the common coordination commit (initial worktree HEAD, pinned in the dispatch). No prerequisite worker. Verify branch, HEAD and clean status before starting.

## Objective and scope

Validate and correct demonstrated persistence, import ordering and previous-app defects under spec §§1, 3–4, 7–8. Start with the documented same-millisecond cross-batch ambiguity and interrupted writes/reconciliation. See Build 003 agents 1–3, final V01/V04/V05/V08/V09 evidence and B03-11. Keep changes proportional to reproductions.

Writable paths only

- `app/src/main/java/com/reflect/launcher/{CollectorStore,UsageImportLogic,UsageImporter}.kt` and `app/src/main/java/com/reflect/launcher/CollectorCoordinatorLogic.kt` (usage ordering, context mapping, import windows and related gap propagation only).
- `app/src/test/java/com/reflect/launcher/{CollectorPersistenceChecks,CollectorStorageChecks,UsageImportChecks,PersistenceRecoveryChecks}.kt`.
- `app/src/test/host/CollectorPersistenceHost.java` and `app/src/test/host/android/database/sqlite/{SQLiteDatabase,SQLiteOpenHelper}.java` for isolated host testing only.
- `docs/build004/agent2/TASK.md`.

Read-only dependencies include CollectorCoordinator, CatalogueLogic, CollectorSchema, CsvExporter, HomeSession, ProbeLog and the integration fixture. Preserve constructors, row types, existing method call shapes and the host's default isolated in-memory behavior for agents 1 and 3. No catalogue policy changes. Report any cross-file need to Codex.

## Required behavior and adversarial checks

1. Follow both production entry and reconciliation from SQLite to CSV. Check identical timestamps within and across imports (including sequence 2 vs 10, different process IDs, reversed read order, differing original indices, duplicates and partial retries). Lexical batch IDs and order of arrival alone cannot establish physical chronology. Keep original stream order within a batch. Require deterministic replay from exported evidence, preserving ambiguity with a gap where order cannot be known. Document any provisional tie convention and seek owner resolution of eligibility questions. Do not weaken existing explicit-order tests.
2. Exercise sessions with stale resolved, missing, pending and no-prior context, future events, rollback, lock persistence, absent classes and verified short/full exclusion forms. Synthetic OEM policy inputs only. Never add guessed real IDs or turn a UsageEvent into a selection. Preserve the split-batch 300 → 150 clock evidence at entry 200, unrelated entry 310, dedup counts, null historical elapsed time, timezone basis and gap flags. Probe overlap boundaries, invalid ranges, failed, denied and partial imports, success-only cursor, long gaps and recovery after clock changes.
3. Use the actual CollectorStore with disposable synthetic SQLite. Test durable close/reopen across fresh instances, interrupted transaction rollback, committed import before interrupted reconciliation, retry/idempotence, counts, sequence metadata, unique IDs, stale open sessions and simultaneous queued exit/gap updates. Replay verified exports after recovery. No invented exit or silent loss. Use isolated temporary host storage only if needed and clean only your generated data. Distinguish injected failure, orderly reopen and abrupt process loss. No claims about physical Android death.
4. Check first-open initialization and writer serialization, including the earlier summary-first harness limitation. Keep SQLite mutations off the UI thread on the existing writer. Do not deadlock worker or flush paths. Check write failure visibility, consistency of all five files and rejection of damaged/incomplete exports. Flag any essential gap or recovery evidence missing from CSV. Preserve Schema v1, current headers, privacy and the non-destructive upgrade boundary.

## Deliverable and checks

Run `UsageImportChecksKt`, `CollectorStorageChecksKt`, `CollectorCoordinatorChecksKt`, `CollectorPersistenceHost` and new cases per the shared instructions. Give reproducible failures, narrow fixes where demonstrated, exact exported decisions and host commands. Leave unproven concerns as explicit findings. Report remaining assumptions about timing, gaps and ordering for the owner. No synthetic check closes C12-18 or B03-11.

## Progress

Lead incorporated the uncommitted worker 2 draft at db5d343. Direct continuation at 22131a9 and 129ffdd changed import cadence, coverage and rollback handling and added persistence tests. See STATE for integrated evidence. No separate worker handoff or abrupt-death proof.
