# Neaux Architecture

Neaux is an Android app forked from Buddy Android (Apache-2.0). It keeps Buddy's accessibility service, Linux/proot
bridge, MCP client and chat runtime, and adds a Matrix workstation plus four file-backed modules: local models,
a layered prompt stack, skills, and DGAF.

This page describes the code that exists today. Anything not listed under "Implemented" is still design intent.

## Runtime shape

```text
Launcher
  NeauxWorkstationActivity
    |-- MainActivity (chat) -------- Buddy chat + agent runtime
    |-- NeauxConsoleActivity ------- shared event log
    |-- NeauxModelsActivity -------- GGUF import and runability
    |-- NeauxPromptsActivity ------- prompt layers and profiles
    |-- NeauxSkillsActivity -------- install, validate, enable
    |-- NeauxMcpActivity ----------- featured endpoints and sources
    |-- NeauxDgafActivity ---------- consent, scope, readiness, audit
    |-- FilesActivity / TerminalActivity / SetupActivity (Buddy)

Agent run
  Helper.writePromptStack()
    -> PromptComposer.compose()
    -> copy enabled skills to /root/.buddy/neaux-skills/
    -> write /root/.buddy/neaux-prompt.md
  linux/buddy-run
    -> append /root/.buddy/neaux-prompt.md to the agent SYSTEM prompt
```

## Packages

| Package | Responsibility |
|---|---|
| `app.neaux.assistant` | Screens, `NeauxService`, `Helper`, `NeauxApp`, `BuildInfo`; Buddy-derived runtime and UI |
| `app.neaux.core` | `NeauxStore`: files, JSON, SHA-256, console log and formatting |
| `app.neaux.dgaf` | `DgafManager`: opt-in state, scope, capability readiness, hash-chained audit |
| `app.neaux.models` | `GgufMetadata`, `ModelRecord`, `ModelCatalog`, `Runability` |
| `app.neaux.prompts` | `PromptLayer`, `PromptRecord`, `PromptProfile`, `PromptStore`, `PromptComposer`, `PromptGuidance` |
| `app.neaux.skills` | `SkillManifest`, `SkillValidator`, `SkillRecord`, `SkillCatalog` |
| `app.neaux.mcp` | `McpCatalog`: featured endpoints and discovery-source metadata from assets |
| `app.neaux.ui` | `NeauxTheme` palette/helpers and `NeauxGridDrawable` |

## Data flow

1. A module screen reads and writes JSON through `NeauxStore`.
2. Every meaningful event is appended to `files/neaux/console.log`, which the Console screen tails.
3. Before an agent run, `Helper` composes the prompt stack, copies enabled skills into the Linux root, and writes the
   composed text to `/root/.buddy/neaux-prompt.md`.
4. `linux/buddy-run` appends that file to the agent system prompt for every backend it supports.
5. DGAF state is included as a prompt layer. DGAF does not yet intercept the runtime approval path; see
   `docs/neaux/DGAF.md`.

## Storage

App-private storage, under `files/neaux/`:

| Path | Contents |
|---|---|
| `console.log` | Shared event log, capped at 512 KiB |
| `dgaf/audit.jsonl` | Hash-chained DGAF audit entries |
| `prompts/records.json` | Prompt layer records |
| `prompts/profiles.json` | Specialist profiles |
| `prompts/bindings.json` | Default profile and other bindings |
| `models/index.json` | Imported model records |
| `models/*.gguf` | Imported model files |
| `skills/index.json` | Installed skill records |
| `skills/<id>/` | `SKILL.md`, `skill.json` and validated assets |

Linux-visible files:

| Path | Contents |
|---|---|
| `/root/.buddy/neaux-prompt.md` | Composed prompt stack for the next agent run |
| `/root/.buddy/neaux-skills/<id>/` | Enabled skills, refreshed before each run |

## Implemented

- Matrix workstation with module cards, status strip, DGAF banner and bottom navigation.
- Shared console log and export/clear controls.
- GGUF import from Android's document picker, SHA-256, metadata parsing and a RAM/storage runability estimate.
- Layered prompt records, built-in specialist profiles, composition preview, guidance and JSON export/import.
- Skill import from `.zip` or a raw `SKILL.md`, manifest validation, trust labels and explicit enable/disable.
- MCP catalog metadata for featured remote endpoints and discovery sources; remote HTTP endpoints can be added to
  Buddy's existing MCP server editor.
- DGAF opt-in with two warnings, a 45-second lock, kill switch, pause/resume, task scope, capability readiness and a
  hash-chained audit view.
- Matrix palette, grid background and launcher icon.

## Not implemented

- Room/SQLite storage; Neaux uses JSON files.
- Encrypted secret vault.
- Undo journal or rollback for agent actions.
- Model download manager, Hugging Face/Ollama/LM Studio adapters, or split-GGUF grouping.
- Live MCP registry search; the catalog is bundled JSON plus the existing MCP editor.
- Code-level DGAF auto-approval and task-scope enforcement in the tool policy path.
- Agent/IDE adapters and instrumentation tests.

See `STATUS.md` for verified build results and `TODO.md` for the remaining work.
