# Neaux Market / Registry Research Notes

> Research snapshot: 2026-11-28. Verify endpoints/licenses before shipping; web ecosystems change.

## MCP registries/sources

### 1. Official MCP Registry (primary)
- **Repo:** https://github.com/modelcontextprotocol/registry
- **Docs:** https://modelcontextprotocol.io/ and repo docs
- **API base observed:** `https://registry.modelcontextprotocol.io`
- **Observed endpoint:** `GET /v0/servers?search=<q>&limit=<n>` returns `servers[]` with `server.name/title/description/version/remotes/packages...`
- **Neaux status:** v0 implemented in `McpRegistry.java` + `McpServersActivity` browse/import.
- **Use:** discovery/browse/import for remote streamable HTTP servers.
- **Caveats:** metadata does not prove remote endpoint ownership; package/stdio servers need install/runtime UX; validate schema and trust labels.

### 2. MCP reference servers repo
- **Repo:** https://github.com/modelcontextprotocol/servers
- **Use:** curated reference candidates, examples, quick picks after security review.
- **Caveats:** many are package/stdio; not directly auto-installable on Android.

### 3. Manual JSON/file/URL import
- **Use:** power users and private registries.
- **Caveats:** strict validation, explicit confirmation, no secret logging.

## Skill registries/sources

### 1. Neaux bundled catalog (primary trusted)
- **Path:** `app/src/main/assets/neaux/skills/catalog/`
- **Trust:** verified (after audit).
- **Use:** ship safe default skills.

### 2. Anthropic skills repo
- **Repo:** https://github.com/anthropics/skills
- **Use:** reference for `SKILL.md` format, examples, selective imports.
- **Caveats:** check per-skill/license content; do not bulk-import blindly.

### 3. Agent Skills spec/ecosystem
- **Spec:** https://agentskills.io (and linked spec repo)
- **Use:** compatibility target for `SKILL.md` discovery/frontmatter.
- **Caveats:** Neaux adds `skill.json`; maintain compatibility/import mapping.

### 4. skills.sh
- **Site:** https://skills.sh
- **Use:** discovery/index only.
- **Caveats:** not an authoritative install source; fetch actual skill from source repo, verify license/provenance, validate manifest, require explicit user install/enable.

### 5. GitHub/local import
- **Use:** local folder/zip/.skill/SKILL.md/git URL.
- **Caveats:** unverified by default; static validation; permission/risk labels; no auto-exec.

## Integration design for Neaux

- **Source adapters** implement common interface: `search/fetch/install/import`.
- **Catalog records** are separate from installed/enabled records.
- **Provenance required**: source id, URL/repo, fetched at, hash/etag if available, license, trust tier.
- **Trust tiers**: verified, community-indexed, reference, user-unverified, blocked.
- **Security gate**: validate manifest/schema, path traversal, file types/sizes, permission labels, dangerous commands, remote URL scheme. No auto-enable.
- **UX**: Installed / Discover / Import tabs; detail view with warnings and explicit Install/Enable.

## Immediate Gemini implementation target

1. Make `McpRegistry.java` robust (paging/error/model fields) and add detail view/import provenance.
2. Create `SkillCatalogActivity` / integrate into Setup + Workstation MCP/Tools window.
3. Implement `SkillValidator` + local import (`folder/zip/SKILL.md+skill.json`) into app files.
4. Load featured sources from `assets/neaux/market/*.json`.
5. Wire enabled skills into `PromptComposer`/runtime selection with audit events.
