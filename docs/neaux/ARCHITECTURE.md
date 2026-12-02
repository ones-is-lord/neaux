# Neaux Architecture

## Overview
Neaux extends Buddy's Android + Accessibility + local MCP + Linux/proot + agent runtime foundation into a modular, policy-driven agent platform.

```text
+-----------------------------------------------------------------------------------+
|                                      Neaux UI                                     |
|  Chat/Agent Pane | Split Terminal/Log Pane | Settings | Model Library | Skills    |
|  DGAF banner + kill switch + undo last + device map + file manager               |
+-----------------------------------------------------------------------------------+
                 |                     |                          |
                 v                     v                          v
+------------------------+   +----------------------+   +---------------------------+
| Task/Agency Engine     |   | Prompt Stack Engine  |   | Skill/MCP Registry        |
| task scope, budgets,   |   | Global/System/Agent/ |   | SKILL.md + skill.json     |
| DGAF policy, audit     |   | Project/Skills/User  |   | MCP servers, trust tiers  |
+------------------------+   +----------------------+   +---------------------------+
                 |                     |                          |
                 +---------------------+--------------------------+
                                       v
+-----------------------------------------------------------------------------------+
|                               Unified AgentAdapter                                |
| Local GGUF Agent | OpenHands Cloud | BYOK Providers | CLI Agents | IDE Adapters   |
+-----------------------------------------------------------------------------------+
          |                    |                     |                    |
          v                    v                     v                    v
+------------------+  +------------------+  +------------------+  +----------------+
| llama.cpp/GGUF   |  | OpenHands API    |  | Buddy/Linux      |  | AndroidIDE/Xed |
| model runtime    |  | web wrapper      |  | proot bridges    |  | Acode/Termux   |
+------------------+  +------------------+  +------------------+  +----------------+
                                       |
                                       v
+-----------------------------------------------------------------------------------+
|                                   Tool Bus / MCP                                  |
| Accessibility tools | Files | USB/Serial | Model library | Shell | Network | IDE   |
+-----------------------------------------------------------------------------------+
                                       |
                                       v
+-----------------------------------------------------------------------------------+
|                           Policy, Audit, Secrets, Storage                         |
| DGAF pre-grant matrix | action journal/undo | encrypted vault | logs | backups    |
+-----------------------------------------------------------------------------------+
```

## Core Modules

| Module | Responsibility | Initial package |
|---|---|---|
| `core` | app wiring, config, feature flags, event bus | `app.neaux.core` |
| `dgaf` | experimental mode, capability matrix, warnings, policy, audit | `app.neaux.dgaf` |
| `models` | GGUF import, search adapters, downloads, cards, runability | `app.neaux.models` |
| `prompts` | Global/System/Agent/Project stack, composer, guidance | `app.neaux.prompts` |
| `skills` | SKILL.md+skill.json parsing, wizard, catalog, validation, source adapters | `app.neaux.skills` |
| `agents` | AgentAdapter interface and implementations | `app.neaux.agents` |
| `ide` | AndroidIDE/Xed/Acode/Termux adapters | `app.neaux.ide` |
| `files` | SAF/internal storage/upload/attach/manage/export | `app.neaux.files` |
| `device` | device map, USB/serial scan, capability detection | `app.neaux.device` |
| `undo` | action journal, snapshots, best-effort rollback | `app.neaux.undo` |
| `diag` | self-repair/diagnostics/setup/tweak | `app.neaux.diag` |
| `ui` | Matrix theme, customization, split panes, terminal/log | `app.neaux.ui` |

## Data Flow
1. User creates/selects task and prompt stack.
2. Agency engine resolves active policy (normal or DGAF experimental).
3. AgentAdapter receives task + prompt stack + available tools.
4. Tool calls pass through Policy Engine -> Audit Log -> Tool Bus.
5. Results/events stream to split terminal/log pane and chat pane.
6. Undo journal records reversible operations and restore points.

## Policy Model
- **Normal mode**: Buddy-style approvals and scoped permissions.
- **DGAF mode**: all obtainable capabilities pre-granted by user; in-app agent approvals auto-approved for on-task actions; all actions audited; kill switch always available.

## Storage
- Room/SQLite for metadata: models, skills, prompts, tasks, audit index, device profiles.
- Encrypted storage for secrets/API keys/tokens.
- Managed model/library files in app storage; optional user-visible exports/copies.
- Action journal snapshots in guarded local storage with retention limits.

## Android Studio / Gradle
- Keep Gradle/Kotlin/AGP compatible with Android Studio.
- Prefer modular packages now; consider Gradle feature modules later (`:core`, `:models`, `:dgaf`) when codebase grows.

> **Gemini handoff note (2026-11-28):** This doc is design intent. For current implementation status and exact next steps, use `STATUS.md`, `TODO.md`, and `docs/neaux/GEMINI_FINISH_PLAN.md`. Do not treat scaffolded market/catalog items as complete.
