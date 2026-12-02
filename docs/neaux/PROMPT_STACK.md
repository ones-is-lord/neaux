# Neaux Prompt Stack & Agent Guidance System

> Crown jewel: turn Neaux from a generalist assistant into a controllable, auditable system for building hyper-specialist agent instances and teams.

## Precise Goal

Build Neaux’s **Prompt Agent Guidance System** so any chat/agent instance can be shaped from a generalist into a hyper-specialist through a clear, auditable, file-backed prompt stack.

**The system must:**
1. **Compose prompts by precedence**: `Global > System > Agent > Project > Skills/Runtime > User`. Higher layers win on conflicts unless code explicitly allows an override.
2. **Support per-instance specialist profiles**: each profile is a reusable prompt/config instance (agent layer, optional system specialization, triggers, preferred skills/tools, model hint, inheritance). Profiles are persisted as app data and can be exported/imported as JSON.
3. **Bind profiles at the right scope**: user can bind a profile to a specific chat/agent instance; team members can have their own profile; global default binding is supported; when no explicit binding exists, trigger-based suggestion may auto-select a profile (marked as auto-suggested in composed prompt).
4. **Guide the user automatically**: explain the active stack, detect gaps/conflicts (missing global/project/profile, conflicting style directives, missing secret-handling guidance, weak routing triggers), and suggest relevant specialist profiles.
5. **Be auditable and runtime-wired**: every run composes the effective stack, writes `linux/alpine/root/.buddy/sessions/<sid>/neaux-prompt-stack.md`, and `linux/buddy-run` appends it to the agent `SYSTEM` prompt. Composition output includes active profile and auto-selection note.
6. **Remain enforceable in code**: DGAF/security/task-scope/approval guards are enforced by code, not by prompt text alone. Prompt guidance must not claim prompt-only enforcement.

## Current Wiring Status (verified by code inspection; build/runtime verification still required)

| Area | Status | Wiring |
|---|---|---|
| Data model | Implemented v0 | `PromptLayer`, `PromptRecord`, `PromptProfile`, `PromptStack` in `app/src/main/java/app/neaux/prompts/`. |
| Persistence | Implemented v0 | `PromptStore` file-backed JSON in `files/neaux/prompts/{records,profiles,bindings}.json`; built-in profiles seeded. |
| Composition | Implemented v0.1 | `PromptComposer.compose()` resolves Global/System/Agent/Project/Skills-Runtime, profile binding/inheritance, auto-suggestion fallback, renders `[NEAUX PROMPT STACK]`. |
| Guidance | Implemented v0 | `PromptGuidance.analyze/explain/suggestProfiles` used by Neaux Prompts UI. |
| Export/import | Implemented v0 | `PromptExport` JSON export/import; UI in `NeauxPromptsActivity`. |
| Prompts UI | Implemented v0 | `NeauxPromptsActivity`: edit Global/System-default/Agent-default records, create/edit profiles, explain stack, export/import. Registered in manifest, linked from Setup. |
| Chat binding | Implemented v0 | `ChatActivity` chat-options row/sheet binds `Sessions.Session.neauxProfile`; `ChatHub.setNeauxProfile()` persists and clears resolved profile. |
| Team binding | Implemented v0 | `Team.Member.profile`, `TeamUi` profile picker per member, `Team.startChat()` copies member profile to child session. |
| Runtime injection | Implemented v0 | `ChatHub.send()` composes stack before helper run, writes `neaux-prompt-stack.md`, stores `neauxResolvedProfile`; `linux/buddy-run` appends stack file into `SYSTEM`. |
| Project prompt editor | TODO | No dedicated project-scope editor/preview/diff/version history UI yet. |
| Prompt hashes/audit | TODO | Composition not yet hashed into DGAF/run audit metadata. |
| Auto-routing confidence/UI | TODO | Trigger suggestion exists; no user-facing confidence setting or explicit “apply suggested profile” flow. |

## Goals
- **Generalist to hyper-specialist**: users start with a broad default agent, then create/select specialist profiles with strong domain prompts, skills, tool preferences, and model hints.
- **Per-instance prompt files**: every agent/profile instance has its own persisted prompt record/file (JSON in app storage now; export/import supported). Chats/team members bind to a profile instance.
- **Team of specialists**: team members can have different profiles; leader can route/delegate to the right specialist. Triggers suggest or select profiles.
- **Prompt auto-guidance**: explain stack, detect gaps/conflicts, suggest profiles, and generate starter templates/wizards.
- **Auditability**: composed prompt has explicit layer markers and can be logged with hashes/IDs (TODO: add hash/record IDs in run metadata).

## Precedence (highest to lowest)
1. **Global** - app-wide rules, safety, DGAF/task constraints, style, privacy/redaction defaults.
2. **System** - case-by-case system instructions for current mode/task type (rule run, coding, research, device op, etc.).
3. **Agent** - selected specialist profile/agent instance: demeanor, capabilities, preferred tools, verbosity, domain expertise.
4. **Project** - project scope, goals, constraints, deliverables, repo/app context, definition of done.
5. **Skills/Runtime** - loaded skill instructions, MCP/tool guidance, runtime constraints, model/tool availability.
6. **User** - current request/message. User intent is honored within higher-layer constraints.

### Conflict rules
- Higher layers win on conflicts unless code explicitly allows override.
- DGAF and security/policy guards are enforced in code, not only prompts.
- Profile/system may specialize behavior, but cannot override Global safety/integrity rules in DGAF-off mode; in DGAF mode, only on-task, explicitly enabled capabilities are auto-approved.
- Prompt guidance flags potential conflicts (e.g. Global "never" vs Agent "ignore/override", concise vs verbose, secret handling gaps).

## Data Model

### PromptRecord (`app.neaux.prompts.PromptRecord`)
Versioned prompt text for a layer/scope.
- `id`, `layer` (`PromptLayer`), `scope`, `title`, `text`
- `version`, `createdAt`, `updatedAt`, `author`, `notes`
- Scopes: `global`, `system:<id>`, `agent:<id>`, `project:<id/path>`, `chat:<id>` (reserved), custom.

### PromptProfile (`app.neaux.prompts.PromptProfile`)
Reusable hyper-specialist agent instance/profile.
- Identity: `id` slug, `name`, `description`, `builtin`, `version`, `updatedAt`
- Layers: `agentLayer`, optional `systemLayer`
- Routing: `triggers` keywords/intent hints, `skills`, `tools/capabilities`
- Model: `modelHint`
- Inheritance: `parentId` (parent then child composition; max depth guard)
- Future: permissions/capability labels, default model/service, temperature/effort, tool allow/deny, team role, tests/evals.

### Bindings (`PromptStore.bindings.json`)
- `global.profile_default` - default profile for chats with no explicit binding.
- `global.system_default` - default system prompt scope.
- `chat:<sessionId>.profile` - per-chat/instance profile binding.
- `chat:<sessionId>.system` - per-chat system prompt scope.
- `chat:<sessionId>.project` - per-chat project prompt scope (fallback: `project:<folder>`).

### PromptStack (`app.neaux.prompts.PromptStack`)
Composes active layer texts into a final block for audit/preview. `PromptComposer` renders `[NEAUX PROMPT STACK]` with precedence header and active profile.

## Composition & Runtime Integration

### Current v0 integration
- `PromptComposer.compose(Context, Sessions.Session, userText)` resolves Global/System/Agent/Project/Skills-runtime.
- `ChatHub` composes before helper run and writes `root/.buddy/sessions/<sid>/neaux-prompt-stack.md`.
- `linux/buddy-run` appends `neaux-prompt-stack.md` to `SYSTEM` when present, so all backends receive it.
- `Sessions.Session.neauxProfile` persists the bound profile id.
- Setup has **Prompt stack & agent profiles** entry (`NeauxPromptsActivity`).

### Resolution order for Agent/Profile
1. `session.neauxProfile` (explicit per-instance binding)
2. `chat:<id>.profile` binding
3. `global.profile_default`
4. Auto-suggestion by trigger/skill keyword score from `PromptGuidance.suggestProfiles(..., minScore=3)` (only when no explicit binding; requires at least one trigger match to avoid weak skill-only flips)
5. `agent:default` PromptRecord fallback

When auto-suggested, `PromptComposer` marks the composed stack with `[auto-suggested by trigger match; no explicit binding]` and sets `Result.profileAutoSelected=true`.

### Project resolution
1. `chat:<id>.project` binding
2. `project:<session.folder>` if folder set
3. none

## Specialist Profile / Team Design

### Per-instance prompt file
- Each profile is a stored instance with its own prompt fields and metadata.
- Export/import as JSON allows sharing profile "prompt files".
- Future: also emit `profiles/<id>/PROFILE.md` + `profile.json` in managed storage for easy external editing/sync.

### Generalist -> Hyper-specialist progression
- Start with `Generalist Operator` builtin.
- User clones/customizes into domain specialist (e.g., Android Operator, Repo Engineer, Model Librarian, Prompt Architect).
- Add triggers, preferred skills, tool groups, model hint, and system specialization.
- Bind profile to a chat or team member; optionally set as global default.

### Team profiles
- Team member = existing agent instance/chat slot (`Sessions.Session.member`, `Team.Member`).
- Each member gets `neauxProfile` binding and optional model/backend.
- Leader prompt includes team roster, member profile summaries, and delegation rules.
- Trigger engine can suggest which member/profile should handle a subtask.

### Trigger/activation engine (planned)
- Inputs: user message, active app/context, project files, tool failures, explicit `/profile` or "use X specialist".
- Score: trigger keywords, skill tags, tool/capability fit, model availability, recent success.
- Output: suggested profile(s); auto-select only when confidence high and user enabled auto-routing.
- Safety: never auto-route into profiles with capabilities not granted or outside task scope.

## Auto Prompt Guidance / Builder

### Current
- `PromptGuidance.analyze` flags empty layers, missing profile, conflicts, secret-handling gap.
- `PromptGuidance.explain` renders precedence + issues.
- `PromptGuidance.suggestProfiles` keyword scoring.
- UI: "Explain this stack" dialog in NeauxPromptsActivity.

### Planned wizard
- "Create specialist" wizard: name, domain, mission, do/don't, tools, skills, triggers, model hint, test prompts.
- "Prompt doctor": lint conflicts, missing constraints, unsafe instructions, overbroad permissions.
- "Generate from goal": draft Global/System/Agent/Project prompts from user objective and project context.
- "Preview composed prompt": show final stack with layer hashes and token estimate.
- "A/B compare": run same task against two profiles and record outcome/metrics.

## Storage & File Layout
Current app-private storage:
- `files/neaux/prompts/records.json`
- `files/neaux/prompts/profiles.json`
- `files/neaux/prompts/bindings.json`
- session runtime: `linux/alpine/root/.buddy/sessions/<id>/neaux-prompt-stack.md`

Planned exports/mirrors:
- `profiles/<id>/PROFILE.md` - human prompt file.
- `profiles/<id>/profile.json` - manifest/metadata.
- `prompts/global.md`, `prompts/system/*.md`, `prompts/projects/*.md`.
- Version history snapshots and diff metadata.

## UI/UX Plan
- **Prompt Stack screen**: tabs Global/System/Agent/Project; per-layer editor, preview, variables, versions.
- **Profile library**: search, tags, builtin/custom, clone, export, test, bind default.
- **Profile editor**: agent/system prompts, triggers, skills, tools, model hint, inheritance, permissions.
- **Chat binding**: pick active profile per chat; show active profile chip.
- **Team builder**: assign profile per member; routing map; "who handles what".
- **Guidance panel**: conflicts, missing fields, suggested improvements, test prompt results.

## Safety / DGAF Interaction
- Global prompt can include DGAF/task boundaries; code remains source of truth.
- Profile prompts cannot silently expand granted Android capabilities.
- DGAF auto-approval only applies where policy allows and action is on-task.
- Audit log should capture profile id/version/hash used for a run.

## TODO
- [ ] Add prompt record/profile hashes and include in audit/run metadata.
- [ ] Add per-chat profile picker UI and team-member profile binding.
- [ ] Add prompt stack preview/token estimate and layer diff/version history.
- [ ] Add project prompt editor bound to `session.folder`.
- [ ] Add auto-routing confidence threshold + user setting.
- [ ] Add profile import/export as `PROFILE.md` + `profile.json`.
- [ ] Add prompt doctor/generation wizard and test prompts.
- [ ] Add unit tests for composition precedence, inheritance, trigger routing, bindings.
