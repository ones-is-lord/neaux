# Neaux Prompt Stack

The prompt stack turns one generalist agent into a configurable specialist. It is file-backed, inspectable and
composed before every agent run. It is not an enforcement layer: safety and approval rules still live in code.

## Layers

`PromptLayer` is ordered highest precedence first.

| Layer | Source | Purpose |
|---|---|---|
| `Global` | `prompts/records.json`, scope `global` | Safety, privacy, style and redaction rules |
| `System` | profile `systemLayer`, else `system:default` | Mode or task-type instructions |
| `Agent` | selected profile chain, else `agent:default` | Specialist behaviour and domain expertise |
| `DGAF` | `DgafManager` state | Active/paused state, objective, domains, stop conditions, budget |
| `Project` | preview field or `project:default` | Project scope, deliverables and definition of done |
| `Skills` | profile preferred skills, resolved to installed ids | Skill hints; missing and disabled skills are labelled |
| `User` | the current request | The request itself, honoured within higher layers |

On conflict, higher layers win. A profile may specialise behaviour, but it cannot override Global safety rules in
the composed prompt. Real policy enforcement is still code-level work.

## Data model

`PromptRecord` (`app.neaux.prompts.PromptRecord`)

- `id`, `layer`, `scope`, `title`, `text`, `version`, `updatedAt`
- Scopes used today: `global`, `system:default`, `agent:default`, `project:default`

`PromptProfile` (`app.neaux.prompts.PromptProfile`)

- Identity: `id`, `name`, `description`, `builtin`
- Layers: `agentLayer`, optional `systemLayer`
- Routing and hints: `triggers`, `skills`, `modelHint`
- Inheritance: `parentId`; the composer follows at most four parents, oldest first, so the child wins

`PromptComposer.Result`

- `text`, `profileId`, `profileName`, `autoSelected`, `hash`, `tokenEstimate`

## Storage

All files live under `files/neaux/prompts/`:

| File | Contents |
|---|---|
| `records.json` | Layer records |
| `profiles.json` | Built-in and user profiles |
| `bindings.json` | `global.profile_default` and other bindings |

The store seeds one Global record, one System default, one Agent default, five built-in profiles and the
`generalist-operator` default binding on first use.

## Composition

`PromptComposer.compose(Context, requestedProfile, projectText, userText)`:

1. Use the requested profile, else `bindings.json` `global.profile_default`, else trigger suggestion.
2. A suggestion needs at least one trigger match and a score of 3; the result is marked auto-selected.
3. Resolve the profile chain (parent first) for the Agent layer.
4. Read Global, System and Project records.
5. Add the DGAF block when DGAF is enabled.
6. Resolve profile skill names to installed skill ids:
   - unknown names become `name (not installed)`
   - disabled skills become `id (installed, disabled)`
7. Append the User text and hash the result with SHA-256.

The output starts with `[NEAUX PROMPT STACK]`, states the precedence order and the active profile, then emits each
non-empty layer as `## LAYER`.

## Runtime wiring

Before each agent run, `Helper.writePromptStack()`:

1. Composes the default stack.
2. Deletes and recreates `/root/.buddy/neaux-skills/`.
3. Copies every enabled skill into that folder.
4. Appends an `## INSTALLED SKILLS` list with paths.
5. Writes the result to `/root/.buddy/neaux-prompt.md`.

`linux/buddy-run` appends `/root/.buddy/neaux-prompt.md` to the agent `SYSTEM` prompt for every backend it supports,
so the stack applies to Codex, Claude, Copilot and the other adapters.

## UI

`NeauxPromptsActivity` provides:

- a layer list with Global, System and Agent editors
- profile create/edit/clone/delete
- default-profile binding
- a composition preview with profile, hash and token estimate
- guidance checks for empty layers, missing secret handling and conflicting instructions
- JSON export/import

## Known gaps

- No dedicated project-layer editor or prompt diff/version history.
- Prompt hashes are shown in the preview but not yet written to DGAF audit entries or run metadata.
- Trigger suggestion exists in the composer but has no user-facing confidence control.
- DGAF text is advisory; code-level task-scope enforcement is still open.
