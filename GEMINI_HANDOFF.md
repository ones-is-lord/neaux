# Neaux Handoff

1. Read `STATUS.md` and `TODO.md`.
2. Build with `./tools/build-desktop.sh github` (verified) or `./gradlew :app:assembleGithubDebug`.
3. Install `build/neaux-debug.apk` on an Android 11+ device and smoke test the workstation, DGAF, prompts, models,
   skills and MCP screens.
4. Work the top unchecked item in `TODO.md`.

Rules:

- Preserve `LICENSE`, `NOTICE`, third-party notices and upstream attribution.
- Do not claim a feature works without a build or device result.
- DGAF stays explicit opt-in: two warnings, 45-second lock, kill switch, scope, audit.
- Imported skills and MCP servers never auto-run; validate, label trust, and require an explicit enable.
- Do not put secrets or tokens in logs, prompts or exports.

Architecture and module details: `docs/neaux/ARCHITECTURE.md`, `docs/neaux/PROMPT_STACK.md`,
`docs/neaux/DGAF.md`, `docs/neaux/SKILLS.md`, `docs/neaux/MODEL_LIBRARY.md`.
