# Neaux Implementation Plan

This file replaces the earlier long handoff plan. The authoritative state is now `STATUS.md` and `TODO.md`.

## Verified

- `./tools/build-desktop.sh github` passes resources, link, javac, d8, package and sign.
- `build/neaux-debug.apk` is signed with APK Signature Scheme v3 and zipaligned.
- `javac --release 8 -Xlint:all` reports 0 errors and only deprecated-API warnings from upstream code.
- Unit-level checks pass for GGUF parsing, skill validation and prompt JSON round-trips.
- No device or emulator was available (`/dev/kvm` absent), so runtime smoke testing is still open.

## Implemented

- Package and class rename to `app.neaux.assistant`; launcher is `NeauxWorkstationActivity`.
- Matrix workstation with module cards, status strip, DGAF banner, grid background and bottom navigation.
- DGAF consent, 45-second lock, kill/pause/resume, task scope, capability readiness and hash-chained audit.
- Prompt layers, built-in specialist profiles, composition preview, guidance and JSON export/import.
- GGUF import, SHA-256, metadata parser, runability estimate, detail/re-check/delete.
- Skill import from zip or raw `SKILL.md`, validation, trust labels, enable/disable/remove and runtime copy.
- MCP catalog metadata plus explicit add of remote HTTP endpoints to the existing MCP editor.
- Console log, Matrix palette and launcher icon.

## Next work

1. Device smoke test every screen on Android 11+.
2. Run `./gradlew :app:lint` with JDK 17 and SDK 36; fix real findings.
3. Wire DGAF task scope into the runtime tool-policy path; keep the prompt layer advisory until then.
4. Add prompt hash to run metadata and DGAF audit entries.
5. Group split GGUF files; add a download manager and source adapters only behind explicit user action.
6. Add prompt version history/diff, Undo Last journal, IDE/OpenHands adapters and instrumentation tests.

## Rules

- Preserve `LICENSE`, `NOTICE`, third-party notices and upstream attribution.
- Do not claim a feature works without a build or device result.
- DGAF stays explicit opt-in; never silently grant permissions.
- Imported skills and MCP servers never auto-run.
- Keep secrets out of prompts, logs and exports.
