# Neaux Status

Updated: 2026-12-02

## Build

| Item | Value |
|---|---|
| Package | `app.neaux.assistant` |
| Version | `0.3.0` (`versionCode 4`) |
| Launcher | `NeauxWorkstationActivity` |
| Debug APK | `build/neaux-debug.apk` (about 5.3 MB) |
| Release APK | `build/neaux-0.3.0-release.apk` (6.7 MB) |
| Release SHA-256 | `2b22a9687bf435a21483d071be005a5b875899cd063f525d2f9977aa092be24a` |
| Release signing | local `CN=Neaux` key, APK Signature Scheme v2, zipaligned |
| Release page | https://github.com/ones-is-lord/neaux/releases/tag/v0.3.0 |
| Build commands | `./tools/build-desktop.sh github` and `./gradlew :app:assembleGithubRelease` |
| Toolchain | OpenJDK 21, Android build-tools 16, platform android-36 |
| Result | Resources, link, javac, d8, package and sign all pass |

The debug APK is signed with the local key (`CN=Neaux`) using APK Signature Scheme v3 and is zipaligned. The release
APK is signed with the same local key using APK Signature Scheme v2 and is zipaligned. `aapt2 dump badging` reports the
expected package, version, permissions and launcher activity for both.

## Verified without a device

- `GgufMetadata` parses a synthetic GGUF v3 file: architecture, name, file type, context length, string array and license.
- `SkillManifest` / `SkillValidator` accept a valid skill and reject a bad version, path traversal and disallowed file type; dangerous command patterns raise warnings.
- `PromptRecord` / `PromptProfile` JSON round-trip preserves ids, layers, text, triggers, skills, parent and builtin state.
- APK signature verification and `zipalign -c 4` pass.
- `./gradlew :app:lintGithubDebug` passes with 0 errors (409 findings: 100 warnings and 309 notes, mostly hard-coded strings and unused upstream resources).
- `javac --release 8 -Xlint:all` reports 0 errors and no non-deprecation warnings; the remaining 54 warnings are
  deprecated Android APIs used by the upstream Buddy code.

## UI Design Implementation V2

- Reference palette and branding: background `#020402`, primary green `#00FF32`, green glitch accent, larger/bolder `NeauxWordmarkView` distressed/sliced wordmark and adaptive launcher icon. The mascot/character has been removed from the workstation and replaced with a generated ASCII core panel plus ASCII register/packet/thread filler panels.
- `NeauxFrameDrawable`: chamfered double-stroke panels, hazard tabs, corner ticks, scanlines and optional glow.
- `NeauxGridDrawable`: grid, scanlines and deterministic damaged-data flecks behind every screen.
- Workstation: reference-style header with large distressed wordmark, `AN AGENT FOR ANDROID / WITH ALL THE POWER OF THE ONE!` tagline, network/battery/clock cluster and segmented SYS/TOOLS/MCP/VIEW/HELP navigation. Icon rail: Home, Assistant, Terminal, Tools, MCP, Device, Settings. Tablet/wide layout uses the reference columns: ASCII core hero, terminal and sparkline system monitor on the left; assistant, MCP, activity log and ASCII filler panels on the right. Phone layout stacks the same panels under a compact ASCII hero. Panels are minimisable; coding agents and the dot-matrix network map remain available below the main grid.
- Model library: live Hugging Face GGUF search, optional token for gated repos, device-aware quant recommendation, direct Android download with resume + SHA-256 verification, on-device model list and engine controls.
- Diagnostics: self-check with safe repairs for Linux, engine, models, providers, backend, GitHub, MCP, accessibility, overlay, storage, memory and network.
- Setup and onboarding: permissions-first wizard (15 Android permissions/switches), backend download, browser account linking (GitHub device flow, Hugging Face token, OpenHands API key, OpenCode, Antigravity), then agent choice, background, safety and first run. Matrix grid backdrop and NEAUX wordmark on the Settings menu.
- Default theme: black surface and Matrix accent `#00FF32`.

## Implemented in this pass

- Package and class rename to `app.neaux.assistant`.
- Neaux Matrix launcher (`NeauxWorkstationActivity`) with SYS / TOOLS / MCP / VIEW / HELP menus, module cards, status strip, DGAF banner and bottom navigation.
- Matrix palette and defaults (`NeauxTheme`, Matrix accent, black surface, dark mode).
- DGAF screen: two warnings, 45-second enable lock, kill switch, pause/resume, task scope, capability readiness with Android settings intents, hash-chained audit view/export.
- Prompt stack: Global / System / Agent / DGAF / Project / Skills / User layers, specialist profiles, trigger routing, composition preview, guidance checks, JSON export/import. The DGAF layer carries the active task scope; the composed stack is written to `/root/.buddy/neaux-prompt.md` before each agent run.
- Enabled skills are copied to `/root/.buddy/neaux-skills/<id>/` and listed in the agent instructions; imported zip assets are validated and copied.
- Profile skill names are resolved to installed ids at compose time; missing skills are marked `(not installed)` and disabled ones `(installed, disabled)`.
- Model library: SAF GGUF import, copy + SHA-256, GGUF header/metadata parser, size/RAM/storage runability estimate, detail view, re-check and delete.
- Skills: new catalog screen with bundled/featured entries, zip or `SKILL.md` import, manifest validation, trust labels, explicit enable/disable, remove, and a **NEW SKILL** builder that writes `SKILL.md` + `skill.json`, validates the manifest, enables the skill and copies it into the agent runtime. The legacy Alpine skill editor remains available for upstream compatibility.
- MCP catalog: configured servers, featured remote endpoints, discovery sources, explicit add of remote HTTP endpoints.
- Console: shared tail of the Neaux event log with clear and export-safe behaviour.
- UI: Matrix grid background, system-bar/cutout insets on every Neaux screen, `adjustResize` on input screens, themed non-cancelable progress dialog, menu sheets dismiss before opening another screen.
- Data: model and skill deletion removes the index entry by id; zip skill imports keep their assets.
- Branding: launcher icon generated from `ui-references/reference-3-*.jpg`, 512 px asset at `assets/brand/neaux-icon-512.png`.
- Permissions for DGAF readiness: camera, contacts, SMS, all-files access and overlay.

## 0.3.0 fixes

- False "no available storage" fixed: free-space checks now use the app's existing files directory instead of a not-yet-created Linux root.
- Model downloads now run directly in Android with Range resume, Hugging Face bearer-token support and SHA-256 verification; they no longer depend on `onphone-get` inside Alpine.
- The llama.cpp engine now downloads and unpacks in Android too, in parallel with the model. The default fast track is Qwen2.5 0.5B (491 MB) plus the 68 MB engine, both verified against their published SHA-256.
- Storage is a shared `Neaux/models` folder when all-files access is granted, otherwise the app's external files folder. `Storage` also finds app-specific external volumes and raw removable/SD volumes; the model library shows the active volume, free space and a **SWITCH VOLUME** action.
- First-run permissions are requested before any download, and the wizard requires accessibility, overlay, notifications and unrestricted battery before continuing.
- The backend download is a visible wizard step with storage preflight, progress and retry. A background dependency gateway retries the engine and Alpine on an unmetered network after onboarding.
- GitHub, Hugging Face, OpenHands, OpenCode and Antigravity can all be linked from the wizard; Hugging Face and OpenHands tokens are stored in Android Keystore-backed `Secrets`.
- Workstation character art removed; ASCII core/register/packet/thread panels fill the space. NEAUX header is larger and heavier.
- UI V2 detail pass: chamfered frames now carry a two-layer soft shadow, top inner highlight, micro corner ticks and serial/status footers; cards use Android elevation for subtle depth.
- Built-in MCP gateway: accessibility device control, Chromium browser automation (Playwright-style tools) and durable `memory_save` / `memory_search` are exposed to every agent automatically, without a token or extra server.

## Not verified

- No Android device or emulator is available in this environment (`/dev/kvm` is absent), so there has been no runtime/UI smoke test.
- Android Studio/Gradle sync was not run; the desktop build and Gradle lint paths are verified.
- No instrumentation tests exist yet.

## Known gaps

See `TODO.md`.
