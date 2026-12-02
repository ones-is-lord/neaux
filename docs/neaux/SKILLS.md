# Neaux Skills

A Neaux skill is a folder of instructions and optional metadata. Skills are prompt content, not programs. Neaux
never executes a skill on import or enable; it validates the files and lists the skill for the agent.

## Layout

```text
my-skill/
  SKILL.md      required; frontmatter name + description, then instructions
  skill.json    optional; structured Neaux metadata
  assets...     optional; md, json, txt, yaml, csv, png, jpg, webp, svg
```

`skill.json`:

```json
{
  "id": "my-skill",
  "name": "My skill",
  "version": "1.0.0",
  "description": "What this skill helps with.",
  "author": "You",
  "homepage": "https://example.com",
  "licenseSpdx": "Apache-2.0",
  "minNeauxVersion": "0.1.0",
  "permissions": ["files"],
  "triggers": ["example", "task"],
  "riskNotes": "What could go wrong."
}
```

`SKILL.md`:

```markdown
---
name: My skill
description: What this skill helps with.
---

Instructions for the agent go here.
```

If `skill.json` is absent, the name and description come from the frontmatter and the id is derived from the name.
A missing version becomes `0.0.1`.

## Validation

`SkillValidator` checks:

- id is a lowercase slug, 1-64 characters
- name is present
- version looks like `1.0.0`
- description is at least 8 characters
- archive paths are relative and do not traverse (`../`, leading `/`)
- file extensions are in the allow-list
- the whole skill is at most 5 MB
- `SKILL.md` has instructions

It also warns on unknown permission labels, dangerous shell patterns (`curl | sh`, `rm -rf /`, `sudo`, and similar)
and text that tries to override higher prompt layers. Warnings do not block install; errors do.

## Import

`NeauxSkillsActivity` imports from Android's document picker:

- a `.zip` archive containing `SKILL.md` and optional `skill.json` and assets
- a raw `SKILL.md`

Imported skills are installed disabled. Their trust tier is `user-unverified`; bundled skills are `verified`.
Featured/reference entries are metadata only and are not downloaded or installed by Neaux.

The validator is a guard rail, not a sandbox. Read a skill before enabling it.

## Storage and runtime

| Path | Contents |
|---|---|
| `files/neaux/skills/index.json` | Installed records, trust tier, enabled flag, SHA-256 |
| `files/neaux/skills/<id>/SKILL.md` | Instructions |
| `files/neaux/skills/<id>/skill.json` | Normalised metadata |
| `files/neaux/skills/<id>/...` | Validated assets |
| `/root/.buddy/neaux-skills/<id>/` | Copy of each enabled skill, refreshed before every agent run |

`Helper.writePromptStack()` copies only enabled skills and appends an `## INSTALLED SKILLS` list to
`/root/.buddy/neaux-prompt.md`. The agent is told to read a skill's `SKILL.md` before using it.

Removing a skill deletes its record and its `files/neaux/skills/<id>/` tree. The next run also removes its Linux
copy.

## Trust labels

| Tier | Meaning |
|---|---|
| `verified` | Shipped in the bundled catalog and reviewed with the app |
| `community-indexed` | Found in a public index; not reviewed by Neaux |
| `reference` | Metadata only; fetch and inspect it yourself |
| `blocked` | Do not install |
| `user-unverified` | Imported by the user; inspect before enabling |

## Bundled catalog

The current bundled skill is `android-ui-debug` under
`app/src/main/assets/neaux/skills/catalog/android-ui-debug/`. Featured and reference metadata lives in
`app/src/main/assets/neaux/market/featured_skills.json`.
