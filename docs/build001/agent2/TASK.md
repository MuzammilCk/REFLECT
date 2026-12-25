# Build 001 · Agent 2 · Recovery screen

## Assignment

Read docs/STATE.md first, then AGENTS.md, docs/spec.md §§1–2.1 and docs/context.md. Only Home Probe is authorized. No future capabilities, permissions, network, external dependencies or device access.

Implement internal fun Activity.showProbeScreen() in com.reflect.launcher, called once by Codex in onCreate. Set native Views as content with a concise supervised-test warning, a clear way to change Home and open system Settings. Handle missing or blocked actions gracefully with Settings fallback and helpful recovery text. Use platform APIs, keep controls reachable in landscape and with large fonts, account for system bars. No intent logging, app list, role change, Back/lifecycle overrides or device commands. Check both action paths, errors and layout manually by source inspection.

- Write only `app/src/main/java/com/reflect/launcher/ProbeScreen.kt` and `docs/build001/agent2/TASK.md`. All other files read-only. No cross-worker imports.
- Base is the shared task-contract commit directly after d1e17da on main, initial HEAD of `reflect/build001/agent2`. Record its hash before edits.
- Verify with source or checklist review as above, `git diff --cached --check` and `git diff --cached` before commits. Codex runs Gradle and integrated checks after handoff. Physical checks remain pending.
- Deliver locally committed work and handoff here with commands, actual results, limitations, blockers and implementation hash (for procedure, commit procedure first). Mark ready for integration only. No merge or push.

## Progress

Integrated by Codex in `bcc0941`. Verified for supervised testing at `741a3ba`. Physical checks remain pending.

In progress. Verified base `dc3aa26895ae600ca3321db055c7795b2280b12c` and clean branch `reflect/build001/agent2` before edits.

Ready for integration. Implementation `b5b4a7fddeb8b20da8b9534ed4cb80ff7bcb48c8`. Codex should call `showProbeScreen()` once in HomeActivity.onCreate and handle Back separately.

- `git diff --cached --check` passed. Manually reviewed `git diff --cached` for source and task changes.
- Source inspection found the Home button tries Home settings first, falls back to system Settings on missing or blocked actions, and stops at first successful launch request. The Settings button tries system Settings directly. Failure displays a toast and the screen includes ADB recovery guidance. A scrollable panel uses system bar and cutout insets, wrapping controls and scalable text.
- No worker blockers. No Gradle or device checks run in this slice. Integrated compilation, actual C12 Settings resolution, Home selection/restoration, Back behavior, landscape and large-font usability remain unverified.
