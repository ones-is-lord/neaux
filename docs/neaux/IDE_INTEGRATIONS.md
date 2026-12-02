# IDE Integrations (Planned)

Neaux does not ship IDE adapters yet. This page records the design direction only.

## Candidate order

1. AndroidIDE
2. Xed
3. Acode
4. Termux

## Possible modes

| Mode | Description |
|---|---|
| Intent/URI | Open files or projects in an IDE |
| Shared workspace | A project directory in app storage or SAF |
| Terminal bridge | Run build/test commands in the Neaux terminal or the IDE terminal |
| MCP bridge | Expose IDE/project tools as MCP tools |
| File watcher | Detect edits and build outputs for agent feedback |

## Requirements before implementation

- Per-IDE capability toggle and explicit user action.
- No automatic command execution from an imported project.
- Audit every bridge action.
- Keep DGAF scope and normal approvals intact; do not bypass the runtime policy path.
