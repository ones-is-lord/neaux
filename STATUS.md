# Neaux Status

Updated: 2026-12-02

## Build

| Item | Value |
|---|---|
| Package | `app.neaux.assistant` |
| Version | `0.1.0` (`versionCode 1`) |
| Launcher | `NeauxWorkstationActivity` |
| APK | `build/neaux-debug.apk` |
| Build command | `./tools/build-desktop.sh github` |
| Toolchain | OpenJDK 21, Android build-tools 16, platform android-36 |
| Result | Resources, link, javac, d8, package and sign all pass |

The APK is signed with the local debug key (`CN=Neaux`) using APK Signature Scheme v3 and is zipaligned.
`aapt2 dump badging` reports the expected package, version, permissions and launcher activity.

## Verified without a device

- `GgufMetadata` parses a synthetic GGUF v3 file: architecture, name, file type, context length, string array and license.
- `SkillManifest` / `SkillValidator` accept a valid skill and reject a bad version, path traversal and disallowed file type; dangerous command patterns raise warnings.
- `PromptRecord` / `PromptProfile` JSON round-trip preserves ids, layers, text, triggers, skills, parent and builtin state.
- APK signature verification and `zipalign -c 4` pass.
- `./gradlew :app:lintGithubDebug` passes with 0 errors (360 warnings, mostly unused upstream resources).
- `javac --release 8 -Xlint:all` reports 0 errors and no non-deprecation warnings; the remaining 54 warnings are
  deprecated Android APIs used by the upstream Buddy code.

## Implemented in this pass

- Package and class rename to `app.neaux.assistant`.
- Neaux Matrix launcher (`NeauxWorkstationActivity`) with SYS / TOOLS / MCP / VIEW / HELP menus, module cards, status strip, DGAF banner and bottom navigation.
- Matrix palette and defaults (`NeauxTheme`, Matrix accent, black surface, dark mode).
- DGAF screen: two warnings, 45-second enable lock, kill switch, pause/resume, task scope, capability readiness with Android settings intents, hash-chained audit view/export.
- Prompt stack: Global / System / Agent / DGAF / Project / Skills / User layers, specialist profiles, trigger routing, composition preview, guidance checks, JSON export/import. The DGAF layer carries the active task scope; the composed stack is written to `/root/.buddy/neaux-prompt.md` before each agent run.
- Enabled skills are copied to `/root/.buddy/neaux-skills/<id>/` and listed in the agent instructions; imported zip assets are validated and copied.
- Profile skill names are resolved to installed ids at compose time; missing skills are marked `(not installed)` and disabled ones `(installed, disabled)`.
- Model library: SAF GGUF import, copy + SHA-256, GGUF header/metadata parser, size/RAM/storage runability estimate, detail view, re-check and delete.
- Skills: bundled catalog, featured/reference entries, zip or `SKILL.md` import, manifest validation, trust labels, explicit enable/disable, remove.
- MCP catalog: configured servers, featured remote endpoints, discovery sources, explicit add of remote HTTP endpoints.
- Console: shared tail of the Neaux event log with clear and export-safe behaviour.
- UI: Matrix grid background, system-bar/cutout insets on every Neaux screen, `adjustResize` on input screens, themed non-cancelable progress dialog, menu sheets dismiss before opening another screen.
- Data: model and skill deletion removes the index entry by id; zip skill imports keep their assets.
- Branding: launcher icon generated from `ui-references/reference-3-*.jpg`, 512 px asset at `assets/brand/neaux-icon-512.png`.
- Permissions for DGAF readiness: camera, contacts, SMS, all-files access and overlay.

## Not verified

- No Android device or emulator is available in this environment (`/dev/kvm` is absent), so there has been no runtime/UI smoke test.
- Android Studio/Gradle sync was not run; the desktop build and Gradle lint paths are verified.
- No instrumentation tests exist yet.

## Known gaps

See `TODO.md`.
