# Neaux Pickup Guide

## Fast pickup
1. Read `TODO.md`, `STATUS.md`, `PROJECT_OUTLINE.md`.
2. Check `git log --oneline -5` and `git status`.
3. Build in Android Studio (JDK 17, Android SDK 36): `./gradlew :app:assembleDebug`.
4. Fix compile issues first, then continue top TODO item.

## Where things are
- **Base app (Buddy-derived)**: `app/src/main/java/app/neaux/assistant/`
- **New Neaux modules**: `app/src/main/java/app/neaux/{core,dgaf,models,prompts,skills,agents,ide,files,device,undo,diag,ui}/`
- **Docs**: `docs/neaux/`
- **Brand assets inbox**: `assets/brand/inbox/` (drop PNG/SVG here)
- **Icons wired**: `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml`

## Current priorities
1. **Build first:** `./gradlew :app:assembleDebug` in Android Studio (JDK17/SDK36), fix compile/resource regressions.
2. **Read detailed plan:** `docs/neaux/GEMINI_FINISH_PLAN.md` and `docs/neaux/MARKET_REGISTRIES.md`.
3. **Skills/MCP market foundation:** skill manifest validator/import/catalog UI, MCP registry detail/provenance/trust labels, source adapters from `assets/neaux/market/*.json`.
4. **Prompt stack follow-ups:** project prompt editor, preview/diff/version history, routing confidence, prompt hashes in audit metadata.
5. **DGAF hardening:** capability pre-grant/readiness wizard, tamper-evident audit, panic/pause/quick revoke, task-scope enforcement.
6. **Model library:** split GGUF, metadata parser, HF/Ollama/LM Studio/direct adapters, runability estimator, download manager.
7. **Runtime completion:** Undo Last action journal, device mapping/diagnostics/serial scan, IDE adapters, OpenHands cloud+bridge.

## Rules
- Preserve Apache-2.0/NOTICE/attribution.
- No fake tests or fake “complete” claims.
- Mark risky/incomplete areas with TODOs.
- DGAF must remain explicit opt-in with warnings, 45s timer, audit, kill switch.
- Skills/MCP market/catalog: discovery/import only with explicit user action, trust/provenance labels, manifest/schema validation, and no auto-execution.

## Gemini handoff files
- `GEMINI_HANDOFF.md` (repo root) — quick pointer.
- `docs/neaux/README_GEMINI_START_HERE.md` — read-first checklist.
- `docs/neaux/GEMINI_FINISH_PLAN.md` — detailed phased plan and definition of done.
- `docs/neaux/MARKET_REGISTRIES.md` — MCP/skills registry research and safety rules.
- `/sdcard/mr. Anderson/NEAUX_GEMINI_START_HERE.md` — parent-folder pointer.
