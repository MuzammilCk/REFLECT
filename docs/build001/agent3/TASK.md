# Build 001 · Agent 3 · Supervised C12 test and recovery plan

## Assignment

Read docs/STATE.md first, then AGENTS.md, docs/spec.md §§1–2.1 and docs/context.md. Only Home Probe is authorized. No future capabilities, permissions, network, external dependencies or device access.

Write the owner-facing procedure in this TASK.md only. Cover §2.1 prerequisites, actual OS/RAM/navigation, installation from app/build/outputs/apk/debug/app-debug.apk, package com.reflect.launcher, verifying stock component and external recovery before switching, scoped local-only capture, what to annotate, safe T01–T14 steps, restore/check after each session and stop conditions. Include receiver gaps (onCreate through onDestroy; process death), avoid assumptions, no screenshots or private content. No execution on a device, no raw traces or pass claims. Check scenario coverage and recovery order.

- Write only `docs/build001/agent3/TASK.md`. All other files read-only. No cross-worker imports.
- Base is the shared task-contract commit directly after d1e17da on main, initial HEAD of `reflect/build001/agent3`. Record its hash before edits.
- Verify with source or checklist review as above, `git diff --cached --check` and `git diff --cached` before commits. Codex runs Gradle and integrated checks after handoff. Physical checks remain pending.
- Deliver locally committed work and handoff here with commands, actual results, limitations, blockers and implementation hash (for procedure, commit procedure first). Mark ready for integration only. No merge or push.

## Progress

Assigned. Checks and handoff pending.
