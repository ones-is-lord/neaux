# Neaux

An Android AI companion forked from [ghorbelhamdi/buddy-android](https://github.com/ghorbelhamdi/buddy-android)
(Apache-2.0). Neaux keeps Buddy's accessibility service, local Linux bridge, MCP client and chat runtime, and adds a
Matrix-styled workstation with local models, a layered prompt stack, skills, an MCP catalog and the experimental DGAF
mode.

## Build

Verified path in this workspace:

```sh
./tools/build-desktop.sh github
```

Output: `build/neaux-debug.apk` (package `app.neaux.assistant`, version `0.3.0`).

Signed release:

```sh
NEAUX_KEYSTORE=/path/to/apps.jks \
NEAUX_KEYSTORE_PASSWORD=... \
NEAUX_KEY_ALIAS=neaux \
NEAUX_KEY_PASSWORD=... \
./gradlew :app:assembleGithubRelease
```

Output: `app/build/outputs/apk/github/release/app-github-release.apk`. The tested copy is
`build/neaux-0.3.0-release.apk`.

Android Studio: JDK 17, Android SDK 36, then `./gradlew :app:assembleDebug`. See `docs/neaux/ANDROID_STUDIO.md`.

## Screens

- Workstation: Matrix grid, ASCII wordmark, module cards, status strip, DGAF banner, SYS / TOOLS / MCP / VIEW / HELP menus and bottom navigation.
- Chat: chats, sessions and the agent runtime.
- Console: shared event log.
- Models: GGUF import, metadata, SHA-256 and a RAM/storage runability estimate; on-device llama.cpp engine plus a one-tap Qwen2.5 0.5B fast track, with shared or removable storage.
- Memory: durable `memory_save` / `memory_search` tools for agents, stored in the app and included in the next run's prompt.
- Prompts: Global / System / Agent / DGAF / Project / Skills / User layers, specialist profiles, composition preview and guidance.
- Skills: bundled, featured and imported skills with validation and trust labels.
- MCP: configured servers, featured remote endpoints and discovery sources.
- DGAF: two warnings, 45-second enable lock, kill switch, task scope, capability readiness and a hash-chained audit.

## Safety

DGAF is explicit opt-in and experimental. Android never lets an app grant itself special access; the readiness screen
opens the relevant Android setting and the user grants it. Imported skills and MCP servers never auto-run. Do not put
secrets or tokens in prompts, logs or exports.

## Docs

- `STATUS.md` — verified build/test results.
- `docs/neaux/RELEASE-0.3.0.md` — plain-language release notes and tester checklist.
- `TODO.md` — remaining work.
- `PROJECT_OUTLINE.md` — screens, packages and storage.
- `docs/neaux/` — architecture, DGAF, prompt stack, skills, model library and market notes.

## Attribution

Based on Buddy Android by ghorbelhamdi and contributors, licensed under Apache-2.0. See `LICENSE`, `NOTICE` and
`docs/neaux/ATTRIBUTION.md`. Neaux modifications are Copyright 2026 Neaux contributors.
