# Market and Registry Metadata

Neaux ships a small, static market catalog. It is discovery metadata, not a package manager: nothing is downloaded
or executed automatically.

## MCP catalog

`McpCatalog` reads two bundled JSON arrays:

| Asset | Contents |
|---|---|
| `app/src/main/assets/neaux/market/featured_mcp_servers.json` | Remote endpoints with name, description, URL, transport, trust tier, license, source and notes |
| `app/src/main/assets/neaux/market/mcp_sources.json` | Discovery sources and reference indexes |

`NeauxMcpActivity` shows configured servers from Buddy's existing MCP editor, the featured endpoints and the
discovery sources. A featured endpoint can be added only when its URL is `https://`, `http://127.0.0.1` or
`http://localhost`; the user must confirm the action. Adding an endpoint writes it to the existing MCP server store
and enables it. Neaux does not connect to or trust its tools automatically.

## Skill catalog

`SkillCatalog.bundled()` reads `app/src/main/assets/neaux/skills/catalog/<id>/`. Bundled skills are installed only
when the user taps install, and they are installed disabled. The featured/reference list lives in
`app/src/main/assets/neaux/market/featured_skills.json`; reference entries are not installed or fetched.

## What is not implemented

- Live search against the official MCP Registry or any other network registry.
- Automatic download of remote skill archives.
- Package or stdio MCP server installation.
- Signature or publisher verification beyond the trust label in the bundled metadata.
- Automatic updates for installed skills or MCP endpoints.

## Trust rules

- `verified`: shipped in the bundled catalog.
- `community-indexed`: public metadata; not reviewed by Neaux.
- `reference`: read-only pointer; fetch and inspect it yourself.
- `blocked`: do not install.
- `user-unverified`: imported by the user; inspect before enabling.

Always check the endpoint owner, terms and license before enabling a server or skill. A catalog entry is not an
endorsement.
