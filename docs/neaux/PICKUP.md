# Neaux Pickup Guide

## Fast start

1. Read `STATUS.md`, `TODO.md` and `PROJECT_OUTLINE.md`.
2. Check `git log --oneline -5` and `git status`.
3. Build with `./tools/build-desktop.sh github` (verified here) or `./gradlew :app:assembleGithubDebug` in Android
   Studio with JDK 17 and SDK 36.
4. Install `build/neaux-debug.apk` on an Android 11+ device and work the top unchecked item in `TODO.md`.

## Where things are

| Area | Path |
|---|---|
| Buddy-derived app and screens | `app/src/main/java/app/neaux/assistant/` |
| Core storage/logging | `app/src/main/java/app/neaux/core/` |
| DGAF | `app/src/main/java/app/neaux/dgaf/` |
| Models | `app/src/main/java/app/neaux/models/` |
| Prompts | `app/src/main/java/app/neaux/prompts/` |
| Skills | `app/src/main/java/app/neaux/skills/` |
| MCP catalog | `app/src/main/java/app/neaux/mcp/` |
| Theme | `app/src/main/java/app/neaux/ui/` |
| Docs | `docs/neaux/` |
| Brand assets | `assets/brand/` |

## Current state

Build, javac, dex, package and sign pass. Device smoke testing and Gradle lint are still open. DGAF has consent,
state, scope, readiness and audit, but its task-scope enforcement is not yet wired into the runtime approval path.
See `STATUS.md` for the exact verified list and `TODO.md` for priorities.

## Rules

- Preserve Apache-2.0, NOTICE and upstream attribution.
- Do not claim a feature works without a build or device result.
- DGAF stays explicit opt-in with warnings, a 45-second lock, a kill switch and an audit chain.
- Imported skills and MCP servers never auto-run.
- Keep secrets out of prompts, logs and exports.
