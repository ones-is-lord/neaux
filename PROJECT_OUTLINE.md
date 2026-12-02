# Neaux Project Outline

Neaux is an Android AI companion forked from `ghorbelhamdi/buddy-android` (Apache-2.0). It keeps Buddy's
accessibility service, local Linux bridge, MCP client and chat runtime, and adds a Matrix-styled workstation with
local model, prompt, skill, MCP and DGAF modules.

## Screens

| Screen | Class | Purpose |
|---|---|---|
| Workstation | `NeauxWorkstationActivity` | Launcher, menus, module cards, status strip, DGAF banner |
| Chat | `MainActivity` | Buddy chat, sessions and agent runtime |
| Console | `NeauxConsoleActivity` | Shared Neaux event log |
| Models | `NeauxModelsActivity` | GGUF import, metadata, hash, runability |
| Prompts | `NeauxPromptsActivity` | Prompt layers, profiles, composition, guidance |
| Skills | `NeauxSkillsActivity` | Installed, bundled and featured skills |
| MCP | `NeauxMcpActivity` | Configured servers, featured endpoints, sources |
| DGAF | `NeauxDgafActivity` | Warnings, enable lock, scope, readiness, audit |
| Setup | `SetupActivity` | Buddy agents, access and settings |
| Terminal / Files | `TerminalActivity`, `FilesActivity` | Buddy Linux terminal and file browser |

## Packages

| Package | Contents |
|---|---|
| `app.neaux.assistant` | Screens and Buddy-derived runtime |
| `app.neaux.core` | `NeauxStore` file/JSON/log helpers |
| `app.neaux.dgaf` | `DgafManager` state, scope, readiness, audit chain |
| `app.neaux.models` | GGUF parser, model records, catalog, runability |
| `app.neaux.prompts` | Layers, records, profiles, store, composer, guidance |
| `app.neaux.skills` | Manifest, validator, records, catalog/import |
| `app.neaux.mcp` | Featured MCP endpoints and discovery-source metadata |
| `app.neaux.ui` | Matrix palette and drawing helpers |

## Storage

All Neaux module data lives under the app's private `files/neaux/` directory:

- `console.log` — shared event log (append, bounded tail).
- `dgaf/audit.jsonl` — hash-chained DGAF audit log.
- `prompts/records.json`, `prompts/profiles.json`, `prompts/bindings.json`.
- `models/index.json` and imported `.gguf` files.
- `skills/index.json` and `skills/<id>/SKILL.md` + `skill.json`.

Runtime files in the Linux root:

- `/root/.buddy/neaux-prompt.md` — composed prompt stack for the next agent run.
- `/root/.buddy/neaux-skills/<id>/` — enabled skills copied before each run.

## Build

```sh
./tools/build-desktop.sh github
```

Produces `build/neaux-debug.apk`. The Android Studio path is documented in `docs/neaux/ANDROID_STUDIO.md`.

## Status

See `STATUS.md` for verified results and `TODO.md` for remaining work.
