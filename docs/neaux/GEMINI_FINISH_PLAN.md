# Neaux — Gemini Finish Plan (Detailed Handoff)

> **Purpose:** This is the execution contract for finishing Neaux. It is written for a free-tier / low-inference agent (Gemini) to pick up the repo, build it, verify it, and complete remaining work in small safe chunks.
> 
> **Repo:** `/sdcard/mr. Anderson/neaux` (local working copy)
> **Base:** Fork of `ghorbelhamdi/buddy-android` (Apache-2.0). Preserve LICENSE/NOTICE/attribution.
> **Current date in this handoff:** 2026-11-28

---

## 0. Non-negotiable rules

1. **No fake completion.** Do not claim something works unless built/tested/verified.
2. **No fake tests/data/placeholders presented as final.** Mark TODOs explicitly.
3. **Small verified chunks.** Do one subsystem/fix at a time, build/test, update docs.
4. **Preserve attribution.** Apache-2.0 license, NOTICE, third-party notices, upstream credit.
5. **DGAF is explicit opt-in.** Never silently grant permissions. Android cannot self-grant special/system permissions; DGAF means user pre-grants via wizard + in-app auto-approval for on-task actions.
6. **Do not auto-execute imported skills/MCP servers.** All registry/import flows require validation, trust labels, provenance, and explicit user confirmation.
7. **Undo is best-effort.** Never claim irreversible external actions can be undone.
8. **Update docs after every meaningful chunk:** `STATUS.md`, `TODO.md`, and this file's checklist/status section.

---

## 1. Current project state (what exists now)

### Implemented / scaffolded
- Neaux rebrand scaffolding, package/module skeletons, Matrix theme primitives.
- DGAF v1: warning flow, 45s timer, toggle/kill/readiness/audit/export basics; `Tools` auto-approval for guarded non-rule-run actions with audit/log.
- Console/log v0: `NeauxConsoleActivity`, `NeauxLogPanel`, `NeauxEventBus.postAndRecord()`.
- Model library v0: `NeauxModelsActivity`, `ModelCatalog`, `LocalGgufImport` SAF GGUF import + SHA-256.
- Prompt stack v0/v0.1: records/profiles/store/composer/guidance/export, builtin specialist profiles, prompt UI, session/profile binding, team-member profile binding, `neaux-prompt-stack.md` composition, `buddy-run` append.
- Workstation UI v8: `NeauxWorkstationActivity`, `NeauxWindowView`, summon/dismiss dock, menus/rail/status strip, window visibility/order/height/collapse/maximize persistence, terminal preview/log window.
- MCP registry discovery v0: `McpRegistry.java` searches official MCP Registry; `McpServersActivity` has Browse MCP Registry sheet that imports remote HTTP endpoints into existing MCP editor.
- Market/catalog scaffolding added in this pass: `app/src/main/assets/neaux/market/*.json`, sample bundled skill at `app/src/main/assets/neaux/skills/catalog/android-ui-debug/`, Java scaffolds `SkillRecord`, `SkillSourceAdapter`, `SkillCatalog`.

### Known gaps / likely broken
- **No Gradle build/lint/tests run in this Linux shell.** Expect compile/resource regressions from broad UI retrofit.
- `MonitorActivity` had duplicate bottom-nav refresh; reduce-motion stale view reference was patched but needs build verification.
- `McpServersActivity` editor was patched for registry-prefilled drafts; needs runtime verification.
- Workstation is summon/dismiss, not full freeform drag/drop canvas.
- Terminal window is preview/embed, not full PTY workstation parity.
- Skills/MCP "market" is scaffolded, not fully implemented.
- Model library lacks split GGUF, metadata parser, HF/Ollama/LM Studio/direct adapters, runability estimator, download manager.
- DGAF lacks full capability pre-grant wizard, tamper-evident audit, task-scope enforcement, panic/pause/quick revoke UI polish.
- Undo Last not wired to real action journal.
- IDE adapters/OpenHands cloud+bridge not implemented.

---

## 2. Build & verify first (Gemini do this before feature work)

### Environment
- Android Studio
- JDK 17
- Android SDK 36 / build tools matching `app/build.gradle.kts`
- Device/emulator for smoke tests

### Commands
```sh
cd "/sdcard/mr. Anderson/neaux"
./gradlew :app:assembleDebug
./gradlew :app:lint
./gradlew test
```

If SDK not found, set `local.properties` or `ANDROID_SDK_ROOT`.

### First compile-fix targets (high probability)
1. `app/src/main/java/app/neaux/assistant/Ui.java` - shared API/signature regressions.
2. `app/src/main/java/app/neaux/assistant/NeauxWorkstationActivity.java` - window wiring, imports, callbacks.
3. `app/src/main/java/app/neaux/ui/NeauxWindowView.java` - layout params/callback IDs.
4. `app/src/main/java/app/neaux/assistant/MonitorActivity.java` - bottom nav / pulse / reduce motion.
5. `app/src/main/java/app/neaux/assistant/McpServersActivity.java` - registry browse sheet, editor draft path.
6. Resource issues: missing drawables/strings/styles, Neaux color refs, old `Buddy` string IDs.
7. Any screen with duplicate `setContentView`, duplicate nav insertion, or stale imports after retheme.

### Smoke test checklist after build
- [ ] App launches to main/workstation screen.
- [ ] SYS/TOOLS/MCP/VIEW/HELP menus open and actions navigate.
- [ ] Window dock summon/dismiss works; state persists across reopen.
- [ ] Terminal window opens; fullscreen terminal works.
- [ ] Activity Log receives events.
- [ ] Setup > DGAF, Models, Prompts, MCP servers, Skills screens open.
- [ ] MCP browse registry search returns results and can prefill editor.
- [ ] No crash on rotation/portrait/landscape for workstation and setup screens.

---

## 3. Roadmap to "finished enough for release candidate"

## Phase A — Stabilize/build (P0)
**Goal:** app compiles, launches, major screens work.

- [ ] Fix all compile/resource errors.
- [ ] Fix lint errors that indicate real bugs; suppress only with justification.
- [ ] Run unit tests; fix regressions.
- [ ] Smoke test on phone/tablet or emulator form factors.
- [ ] Update `STATUS.md` with exact commands/results.

## Phase B — Skill/MCP market foundation (P0)
**Goal:** Neaux has a real, safe skill/MCP catalog/import model; not just placeholders.

### Research (must be captured in docs, no hallucinated APIs)
- [ ] Verify official MCP Registry API endpoints and response shape; record version/date.
- [ ] Verify Agent Skills / `SKILL.md` frontmatter expectations and `agentskills.io` references.
- [ ] Evaluate `skills.sh` as discovery only; confirm how to get actual skill files/provenance.
- [ ] Evaluate `anthropics/skills` license/structure for reference/import.
- [ ] Record legal/safety constraints: licenses, attribution, no auto-install, no auto-exec.

### Data model
- [ ] Finalize `SkillManifest` + `SkillRecord` schema. Add fields: `author`, `homepage`, `licenseSpdx`, `minNeauxVersion`, `sha256`, `installedAt`, `enabled`, `trustTier`, `permissions`, `riskNotes`.
- [ ] Add `McpCatalogRecord` for registry/package/reference entries separate from configured local server `McpServers.S`.
- [ ] Add `SourceProvenance` (source id, URL, fetchedAt, etag/hash, trust).

### Storage/catalog
- [ ] Implement skill install dir: `files/neaux/skills/<id>/SKILL.md`, `skill.json`, optional assets.
- [ ] Implement catalog index JSON + migration-safe loader.
- [ ] Implement bundled catalog loader from `assets/neaux/skills/catalog`.
- [ ] Implement featured/source index loader from `assets/neaux/market/*.json`.

### Validation/security
- [ ] `SkillValidator`: required fields, id/name/version format, path traversal, allowed file types, max size, permission labels, dangerous command warnings.
- [ ] `McpRegistryImporter`: allow only `https` remote endpoints by default; warn on non-local `http`; never import secrets; require save confirmation.
- [ ] Trust tiers: `verified`, `community-indexed`, `reference`, `user-unverified`, `blocked`.
- [ ] No auto-execution on install/import. User must explicitly enable.

### UI
- [ ] Add Skills screen sections: Installed, Bundled, Catalog/Discover, Import.
- [ ] Add MCP screen sections: Configured, Browse Registry, Featured/Reference, Import JSON.
- [ ] Detail sheet: description, source, license, trust, permissions, triggers, install/import button, remove/disable.
- [ ] Show provenance and warnings prominently.

### Runtime wiring
- [ ] Wire enabled skills into prompt/runtime selection; respect profile preferred skills.
- [ ] Add audit/log events for search/import/install/enable/disable/remove.

## Phase C — Model library completion (P0/P1)
- [ ] Split-GGUF import/grouping.
- [ ] GGUF metadata parser (arch, params, quant, context, tokenizer hints where available).
- [ ] Source adapters: Hugging Face, Ollama, LM Studio, direct URL; common `ModelSourceAdapter`.
- [ ] Runability estimator using device RAM/storage/CPU/GPU hints; verdict + reason.
- [ ] Download manager with resume/progress/cancel/checksum.
- [ ] Local model probe/inference smoke test.
- [ ] Onboarding recommended models by device tier.

## Phase D — DGAF hardening (P0)
- [ ] Capability pre-grant/readiness wizard: list Android-obtainable capabilities, status, rationale, action.
- [ ] Persistent tamper-evident audit chain (hash-chained entries or signed log segments).
- [ ] Panic/pause/quick revoke UI always reachable.
- [ ] Task-scope enforcement: auto-approval only when task/session is active and action is in-scope.
- [ ] Clear "not obtainable silently" messaging for special permissions.

## Phase E — Prompt stack crown jewel (P1)
- [ ] Project prompt editor.
- [ ] Prompt preview/diff/version history.
- [ ] Auto-routing confidence + manual override.
- [ ] Prompt hashes in audit/run metadata.
- [ ] Prompt wizard/test prompts/token-size preview.
- [ ] Rule that DGAF cannot override user/global safety constraints except explicitly allowed by code policy.

## Phase F — UX/runtime power features (P1)
- [ ] In-chat resizable split terminal/log pane.
- [ ] Undo Last action journal with best-effort rollback for file edits/settings changes; clear labels for irreversible actions.
- [ ] Device mapping/diagnostics/serial-USB scan.
- [ ] File upload/attach/management polish.
- [ ] Workstation polish: freeform drag optional, better PTY embedding, accessibility/reduced-motion/empty/loading/error states.

## Phase G — IDE/OpenHands/cloud (P2)
- [ ] AndroidIDE/Xed/Acode/Termux adapters with explicit capability toggles.
- [ ] OpenHands cloud adapter + web wrapper; local tool bridge explicit/default off.
- [ ] Clear security boundary docs.

## Phase H — Quality/release (P0 before release)
- [ ] Unit tests: policy, prompt composer, model parsing/runability, skill validation, MCP import.
- [ ] Instrumentation/UI smoke tests.
- [ ] Lint/static analysis/security review.
- [ ] Performance pass: startup, scrolling, log volume, model import/download.
- [ ] Android Studio compatibility check and release notes.

---

## 4. Skill/MCP market research — what Gemini should use

## MCP market/registry
| Source | Type | Trust | Use in Neaux | Caveats |
|---|---|---|---|---|
| Official MCP Registry `https://registry.modelcontextprotocol.io` | Public API/catalog | community-indexed | Primary discovery source. Already scaffolded in `McpRegistry.java`. | Registry metadata != ownership proof of remote URL. Verify endpoint/schema before expanding. |
| `modelcontextprotocol/registry` GitHub | OSS source/docs | reference | Understand schema, publishing, server.json, API behavior. | Check license/terms before copying code. |
| `modelcontextprotocol/servers` GitHub | Reference server implementations | reference | Curated examples/reference list; candidate quick picks after review. | Many are packages/runtimes not directly installable on Android without adapter/bridge. |
| User JSON/file/URL | Manual import | user-unverified | Power-user import path. | Validate strictly; confirm before save; no secrets in logs. |

### MCP integration rules
- Only import **remote HTTP/streamable HTTP** endpoints automatically in v0/v1.
- Package/stdio MCP servers are **reference metadata only** until Neaux has runtime install/sandbox UX.
- Show: name, description, source, version, transport, URL, trust, license/attribution, warnings.
- Require explicit "Save/Enable" action.
- Never pass secrets to model-visible logs.

## Skills market/registry
| Source | Type | Trust | Use in Neaux | Caveats |
|---|---|---|---|---|
| Bundled Neaux catalog (`assets/neaux/skills/catalog`) | Bundled | verified | Default safe skills shipped with app. | Must be audited and licensed compatibly. |
| `anthropics/skills` | GitHub examples | reference/mixed | Format/examples/inspiration; selective imports only. | Repo contains mixed licensing/content; preserve per-skill licenses/notices. |
| Agent Skills spec / `agentskills.io` | Spec | reference | Align `SKILL.md` frontmatter and discovery behavior. | Neaux extends with `skill.json`; keep compatibility layer. |
| `skills.sh` | Marketplace/discovery index | community-indexed | Discovery only; show source repo/provenance. | Do not auto-install from index; fetch from source repo and validate. |
| GitHub/local zip/folder/git URL | User import | user-unverified | Main power-user path. | Validate, scan, sandbox, show permissions/trust. |

### Skill integration rules
- Canonical Neaux format: `SKILL.md` + `skill.json`.
- Accept import from: folder, zip, `.skill`, raw `SKILL.md`, git URL (later), curated catalog.
- Validate before install: schema, required files, allowed paths, size limits, permissions.
- Install disabled by default unless bundled verified.
- "Enable skill" is explicit and audited.

---

## 5. Files Gemini should know

### Docs/status
- `STATUS.md` - current state; update every chunk.
- `TODO.md` - backlog; update every chunk.
- `docs/neaux/GEMINI_FINISH_PLAN.md` - this file; keep checklist current.
- `docs/neaux/PICKUP.md` - quick pickup.
- `docs/neaux/SKILLS.md` - skill format intent.
- `docs/neaux/MODEL_LIBRARY.md` - model library intent.
- `docs/neaux/ARCHITECTURE.md` - module map.

### Key code
- `app/src/main/java/app/neaux/assistant/Ui.java` - shared Neaux UI primitives; high regression risk.
- `app/src/main/java/app/neaux/assistant/NeauxWorkstationActivity.java` - workstation shell.
- `app/src/main/java/app/neaux/ui/NeauxWindowView.java` - modular window component.
- `app/src/main/java/app/neaux/assistant/SkillsActivity.java`, `Skills.java` - existing Buddy skill manager (Linux `~/.agents/skills`).
- `app/src/main/java/app/neaux/assistant/McpServersActivity.java`, `McpServers.java`, `McpRegistry.java` - MCP config + registry discovery.
- `app/src/main/java/app/neaux/assistant/NeauxModelsActivity.java`, `app/src/main/java/app/neaux/models/*` - model library.
- `app/src/main/java/app/neaux/assistant/NeauxPromptsActivity.java`, `app/src/main/java/app/neaux/prompts/*` - prompt stack.
- `app/src/main/java/app/neaux/dgaf/*`, `app/src/main/java/app/neaux/assistant/NeauxDgafActivity.java` - DGAF.
- `linux/buddy-run` - prompt stack injection into runtime.

### New scaffolding added for Gemini
- `app/src/main/assets/neaux/market/mcp_sources.json`
- `app/src/main/assets/neaux/market/featured_mcp_servers.json`
- `app/src/main/assets/neaux/market/skill_sources.json`
- `app/src/main/assets/neaux/market/featured_skills.json`
- `app/src/main/assets/neaux/skills/catalog/android-ui-debug/SKILL.md`
- `app/src/main/assets/neaux/skills/catalog/android-ui-debug/skill.json`
- `app/src/main/java/app/neaux/skills/SkillRecord.java`
- `app/src/main/java/app/neaux/skills/SkillSourceAdapter.java`
- `app/src/main/java/app/neaux/skills/catalog/SkillCatalog.java`

---

## 6. Suggested implementation order for Gemini

1. **Build fixes** until `:app:assembleDebug` passes.
2. **Smoke test + crash fixes** for workstation/setup/MCP/models/prompts.
3. **Skills catalog/import foundation** using existing `Skills.java` storage conventions where possible; add Neaux manifest validation/import UI.
4. **MCP catalog polish**: detail view, trust/provenance labels, featured/reference sources from assets, safe import rules.
5. **Model library adapters/runability/download manager**.
6. **DGAF hardening**.
7. **Prompt stack follow-ups**.
8. **Undo/device/IDE/OpenHands**.
9. **Tests/lint/security/perf/release docs**.

---

## 7. Definition of done

Neaux can be called "finished v0.1 RC" only when:
- [ ] Builds in Android Studio (JDK17/SDK36) with documented command results.
- [ ] Core screens launch without crashes; workstation windows summon/dismiss reliably.
- [ ] DGAF flow is explicit, audited, kill-switchable, and scope-limited.
- [ ] Prompt stack works end-to-end with profile binding and visible precedence.
- [ ] Skills: install/import/enable/disable/remove for local `SKILL.md`+`skill.json`; bundled catalog present; trust/provenance shown.
- [ ] MCP: local server config works; official registry browse/import works for remote HTTP servers; trust/provenance shown.
- [ ] Model library: GGUF import works; metadata shown; at least one discovery adapter and runability estimate implemented or clearly marked experimental.
- [ ] Undo Last exists with honest best-effort scope.
- [ ] Docs updated: README/status/todo/pickup/setup/security/attribution/release notes.
- [ ] No fake tests, no placeholder secrets, no silent dangerous auto-actions.

---

## 8. Handoff note to Gemini

Start by building. Do not add more UI until the app compiles. After build is green, implement skills/MCP market foundation before expanding model/provider features, because skills/MCP/prompt stack are Neaux's identity. Keep every change auditable and reversible where possible.
