# Read this first

Neaux is a Buddy Android fork with a Matrix workstation and four new modules: models, prompts, skills and DGAF.

## Build

```sh
./tools/build-desktop.sh github
```

This path is verified in the current Linux environment and produces `build/neaux-debug.apk`.
For Android Studio, use JDK 17, SDK 36 and `./gradlew :app:assembleGithubDebug`.

## Current state

- `STATUS.md` — what was built and what was actually tested.
- `TODO.md` — the remaining work, in priority order.
- `PROJECT_OUTLINE.md` — screens, packages and storage.
- `docs/neaux/ARCHITECTURE.md` — actual runtime and module layout.
- `docs/neaux/PROMPT_STACK.md` — prompt layers, profiles and runtime wiring.
- `docs/neaux/DGAF.md` — consent, scope, readiness and audit.
- `docs/neaux/SKILLS.md`, `MODEL_LIBRARY.md`, `MARKET_REGISTRIES.md` — module details.

## Smoke test

Install `build/neaux-debug.apk` and open the launcher. The workstation cards and bottom navigation should reach
Chat, Console, Models, Prompts, Skills, MCP, DGAF, Files, Terminal and Setup.

## Non-negotiables

- Preserve Apache-2.0, NOTICE and upstream attribution.
- DGAF is explicit opt-in with two warnings, a 45-second lock, a kill switch, task scope and an audit chain.
- Imported skills and MCP servers never auto-run; require validation, trust labels and explicit enable.
- No fake completion and no secrets in logs.
