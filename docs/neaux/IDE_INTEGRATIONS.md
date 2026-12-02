# IDE Integrations

## Priority
1. AndroidIDE
2. Xed
3. Acode
4. Termux

## Integration Modes
| Mode | Description |
|---|---|
| Intent/URI | Open files/projects in IDE via Android intents |
| Shared workspace | Common project directory in app storage/SAF |
| Terminal bridge | Run build/test commands in Neaux terminal or IDE terminal |
| MCP bridge | Expose IDE/project tools as MCP tools to agents |
| File watcher/events | Detect edits/build outputs for agent feedback |

## AndroidIDE Adapter (first)
- Detect/install/open AndroidIDE.
- Open project path.
- Trigger build actions via supported intents/commands where available.
- Read build logs/artifacts from shared workspace.
- Provide "Fix build error" agent flow.

## Xed / Acode / Termux
- Xed: open files/projects, lightweight editing handoff.
- Acode: web/dev file editing, project folder handoff.
- Termux: command execution, package installs, git, ssh, runtime tools.

## Security
- Per-IDE capability toggle.
- DGAF may auto-approve IDE actions on-task; normal mode asks.
- Audit all command/file bridge actions.
