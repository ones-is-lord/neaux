# Neaux TODO

## P0 — verify on a device

- [ ] Install `build/neaux-debug.apk` on an Android 11+ phone and smoke test every screen.
- [ ] Check the launcher icon, status bar colours and back navigation on a real device.
- [x] Run `./gradlew :app:lint` with JDK 21 / SDK 36 and fix real findings (0 errors).
- [ ] Test DGAF enable/disable, the 45-second lock, kill switch and audit verification across process restarts.
- [ ] Test prompt compose with each builtin profile and with no profile bound.
- [ ] Test GGUF import with a small real model (for example a 1B Q4_K_M file) and confirm metadata and runability.
- [ ] Test skill import from a zip and from a raw `SKILL.md`.
- [ ] Test MCP endpoint add, tool discovery and removal against a public remote server.

## P1 — complete the modules

- [x] Wire the composed prompt stack and enabled skills into the agent runtime (`buddy-run` reads `/root/.buddy/neaux-prompt.md`).
- [x] Resolve profile preferred skills to installed skill ids; unknown names are marked `(not installed)`, disabled ids `(installed, disabled)`.
- [ ] Group split GGUF files (`-00001-of-000NNNNN`) as one model.
- [x] Add a model download manager with progress, cancel, resume and checksum verification (on-phone llama.cpp path).
- [ ] Add Hugging Face / Ollama / LM Studio / direct-URL source adapters behind an explicit user action.
- [ ] Add prompt version history and a diff view.
- [ ] Add prompt hash to run metadata and DGAF audit entries.
- [ ] Enforce task scope in the tool policy path, not only in the DGAF screen.
- [ ] Add an Undo Last action journal with honest best-effort rollback labels.
- [ ] Add a device map / USB-serial diagnostics screen.
- [ ] Add OpenHands cloud and IDE adapters with explicit, default-off capability toggles.

## P2 — quality and release

- [ ] Add unit tests for prompt composition, DGAF scope policy, model runability and MCP URL validation.
- [ ] Add instrumentation/UI smoke tests for the workstation and module screens.
- [ ] Performance pass: startup, log volume, model import progress and large prompt previews.
- [ ] Security review: secret handling, MCP credentials, imported skill content and exported logs.
- [ ] Update README with screenshots, build instructions and a clear DGAF warning.
- [ ] Prepare release notes and a signed release APK.

## Done

- [x] Rename package and public classes to `app.neaux.assistant`.
- [x] Build a signed debug APK with the desktop toolchain.
- [x] Matrix workstation launcher and module navigation.
- [x] DGAF warnings, timer, kill switch, readiness, scope and audit chain.
- [x] Prompt stack layers, profiles, composer, guidance and export/import.
- [x] GGUF import, metadata parser and runability estimate.
- [x] Skill catalog, validation, import and trust labels.
- [x] MCP catalog with featured endpoints and discovery sources.
- [x] Launcher icon from the supplied reference art.
- [x] Unit-level checks for GGUF parsing, skill validation and prompt JSON models.
- [x] Fix delete-by-id in the model and skill catalogs.
- [x] Copy skill assets from imported zips and validate their paths.
- [x] Add system-bar/cutout insets, a themed progress dialog and menu-dialog dismissal.
- [x] Wire the prompt stack and enabled skills into `buddy-run`.
- [x] UI Design Implementation V2: distressed wordmark, chamfered neon frames, grid/scanline backdrop, workstation panels, coding-agent panel, MCP panel, telemetry, dot-matrix network map, model library and diagnostics.
- [x] Add live Hugging Face GGUF search and verified on-device download.
- [x] Add a NEW SKILL builder to the Neaux skills catalog (writes SKILL.md + skill.json, validates and enables).
- [x] Expose the new skills catalog from Settings and the chat slash-skill empty state.
