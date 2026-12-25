# Build 001 · Agent 1 · Raw Logcat diagnostics

## Assignment

Read docs/STATE.md first, then AGENTS.md, docs/spec.md §§1–2.1 and docs/context.md. Only Home Probe is authorized. No future capabilities, permissions, network, external dependencies or device access.

Implement internal class ProbeLog(private val activity: Activity) in com.reflect.launcher. Codex constructs one per Activity in onCreate. Provide fun record(event: String, value: Boolean? = null), fun register(), fun unregister(). Codex passes only literal callback names, value only for focus/top-resumed, registers after onCreate record and unregisters in onDestroy. No intent input.
Emit every §2 field on every line under ReflectHome at INFO, including event=... and a per-instance identifier. Allowlist the three broadcast actions and emit their short names. Handle system state failures honestly, keep registration safe through stop until destruction and document unavailable intervals. Avoid disk work, sensitive content, service or inferred semantics. Check field coverage, action allowlist, API 30/35 compatibility and cleanup.

- Write only `app/src/main/java/com/reflect/launcher/ProbeLog.kt` and `docs/build001/agent1/TASK.md`. All other files read-only. No cross-worker imports.
- Base is the shared task-contract commit directly after d1e17da on main, initial HEAD of `reflect/build001/agent1`. Record its hash before edits.
- Verify with source or checklist review as above, `git diff --cached --check` and `git diff --cached` before commits. Codex runs Gradle and integrated checks after handoff. Physical checks remain pending.
- Deliver locally committed work and handoff here with commands, actual results, limitations, blockers and implementation hash (for procedure, commit procedure first). Mark ready for integration only. No merge or push.

## Progress

Integrated by Codex in `cbd87dd`. Verified for supervised testing at `741a3ba`. Physical checks remain pending.

Ready for integration. Base `dc3aa26895ae600ca3321db055c7795b2280b12c`, implementation `c798c5d7b386382bc16eabb2c7ccc4b465380039`. No worker blockers.

- ProbeLog emits one INFO snapshot per record. Pair process-local instanceId with PID. Boolean callback arguments use value. A failed or unavailable state read yields unknown. Registration and cleanup exceptions emit fixed diagnostic events.
- Keep registration across pause and stop. Broadcast visibility is unavailable before successful registration, after unregistration, while the process is dead and during any gap in recreation. Delivery can be delayed or missed and Logcat can lose records.
- Ran `python3 -` source assertions on tag, all nine keys, three-action filter and dispatch, action-only intent access, registration guards and cleanup. Passed. Reviewed both receiver branches (API 33+ non-exported flag, older system-only action filter) and snapshot failure paths. `git diff --cached --check` passed and staged diffs inspected with `git diff --cached`.
- Static checks only. Codex to wire callbacks and run integrated Gradle checks. Device behavior, log contents and recovery still require supervised C12 checks.
