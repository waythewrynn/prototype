---
name: spec-check
description: >-
  Audit a Spec Studio project (`specs/*.yaml`, `entities/*.yaml`, `project.yaml`)
  for contradictions, functional gaps, entity/schema mismatches, and grammar or
  clarity issues, and write the findings to `spec-portal/.checks/<project>.json`
  so the warnings appear directly in Spec Studio's Check and Specs menus.
---

# Spec Check Skill (Consistency & Gap Audit)

Use this skill whenever the user asks to check, audit, or verify a Spec Studio project's specifications for contradictions, missing details, entity mismatches, or clarity issues.

## Audit Procedure

1. **Locate the project root** (the folder containing `project.yaml`, `specs/`, and `entities/`, e.g. `spec-portal/projects/forage/`).
   - Determine `<projectId>` from the folder name (e.g. `forage`) or `spec-portal/projects.json`.
2. **Read the full project context:**
   - `project.yaml` (modules, actors, glossary)
   - All `entities/*.yaml` (attributes, types, keys, relationships)
   - All `specs/*.yaml` (titles, descriptions, statuses, `businessRules`, `acceptanceCriteria`, `entities`, `dependencies`, `notes`)
3. **Audit across 4 strict categories:**
   - **`contradiction`** *(usually `error`)* — Two specs conflict on rules, workflow, terminology, or blocking conditions (e.g. one says ODS is mandatory while another says it's deferrable).
   - **`entity_mismatch`** *(usually `error` or `warning`)* — A spec references an entity not defined in `entities/*.yaml`, or describes fields/relations missing or typed differently in the entity schema, or links a non-existent dependency ID.
   - **`gap`** *(usually `warning`)* — Missing formula, undefined list/options (`à fournir`), missing `businessRules` or `acceptanceCriteria`, or missing dependency link between tightly coupled specs.
   - **`clarity`** *(usually `info` or `warning`)* — Title/description violates `spec-writing-standard` (overly long title, ambiguous wording, missing EARS phrasing).
4. **Be high-signal and practical:**
   - Focus on real issues that would confuse developers or QA. Avoid trivial nitpicks.
   - Every finding MUST include an actionable `suggestion` in the project's language (French for SGPF).

## Persisting Findings into Spec Studio (Required!)

Write the report JSON to **`<spec-portal-root>/.checks/<projectId>.json`** (e.g. `../../.checks/forage.json` relative to `projects/forage/`) using this **exact schema**:

```json
{
  "checkedAt": "2026-12-24 14:10",
  "summary": "Résumé synthétique de l'audit en 2 à 3 phrases.",
  "findings": [
    {
      "id": "chk-01",
      "specId": "PRJ-07",
      "severity": "warning",
      "category": "contradiction",
      "message": "PRJ-07 applique un gel partiel après le 1er RJ validé mais ne précise pas l'interaction avec l'ajout ultérieur d'un ODS différé (PRJ-06).",
      "suggestion": "Ajouter une règle explicite dans PRJ-07 confirmant que l'ajout d'un ODS reste autorisé après le 1er RJ validé.",
      "relatedSpecIds": ["PRJ-06"]
    }
  ]
}
```

### Field Constraints
- `severity`: STRICT ENUM `"error"` | `"warning"` | `"info"`
- `category`: STRICT ENUM `"contradiction"` | `"gap"` | `"entity_mismatch"` | `"clarity"`
- `specId`: exact spec ID from `specs/<ID>.yaml` (so Spec Studio attaches the `⚠` badge directly to that spec in the Specs menu).
- `id`: unique short ID (`chk-01`, `chk-02`, ...).
- **Do NOT commit `.checks/<projectId>.json`** — `.checks/` lives outside the project Git repository so audit reports never pollute spec commits.

## Final Output to User

After writing `.checks/<projectId>.json`, reply with a concise summary (counts by severity + top findings) and note that all warnings are now saved and visible in Spec Studio's **Check** and **Specs** menus (and can be exported to Markdown using the **Exporter (.md)** button or the **`spec-check-export`** skill).
