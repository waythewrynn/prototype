---
name: spec-author
description: >-
  Create, edit, or enrich functional specifications in Spec Studio projects
  (`spec-portal/projects/<project>/specs/<ID>.yaml`). Use whenever the user asks
  to add a new feature spec, update behavior/rules/acceptance criteria, update
  the spec lifecycle status, or link entities and dependencies in docs directly.
---

# Spec Author Skill

Use this skill whenever authoring or updating functional specifications inside a Spec Studio project repository (e.g. `spec-portal/projects/forage/`).

## File Location & Naming

- One YAML file per specification: `spec-portal/projects/<project>/specs/<ID>.yaml`
- Check `project.yaml` for valid `modules[].id` and `code` prefixes (e.g. `REF`, `PRJ`, `RJ`, `ATT`, `DSH`, `TRV`).
- Pick the next sequential ID for new specs (e.g. `REF-20`, `PRJ-20`).

## Required YAML Schema

```yaml
id: "PRJ-20"
moduleId: "projets"
subModule: "Création projet"
title: "Intitulé concis de la fonctionnalité"
description: "Description claire de ce que fait le système et comment il se comporte."
status: "New"             # Single lifecycle tag: New | Validated | Under Review | Implemented | Tested | Released
businessRules:
  - "RG-PRJ-20 : Règle métier précise..."
acceptanceCriteria:
  - "Étant donné ..., lorsque ..., alors ..."
entities:
  - "Projet"
  - "Contrat"
dependencies:
  - "REF-02"
notes: "Précision complémentaire optionnelle"
```

## Strict Single-Tag Lifecycle Rules

Each spec has **exactly one `status` tag**:

- Normal progression: **`New` → `Validated` → `Implemented` → `Tested` → `Released`**
- Change / revalidation state: **`Under Review`**
  - **MUST be set automatically whenever you modify the behavior, description, or business rules of a spec that was already `Validated`, `Implemented`, `Tested`, or `Released`**, so it never carries a stale delivery/validation tag until revalidated by the client.

## Authoring Checklist

1. Read `spec-writing-standard` skill (`../spec-writing-standard/SKILL.md`) and strictly apply its **short action-verb title** + **EARS description grammar** (`Lorsque..., le système doit...` / `Le système doit permettre à...`), **`RG-` business rules**, and **`Étant donné / Lorsque / Alors` acceptance criteria**.
2. Read `project.yaml` and list `entities/*.yaml` so `moduleId`, `entities[]`, and `dependencies[]` reference real IDs.
3. Focus strictly on **what the system does and how it behaves**.
4. Keep `specs/<ID>.yaml` clean and valid YAML so Spec Studio's IntelliJ-style Git diff stays crisp.
5. Do **not** commit automatically unless the user asks (or invoke the `spec-git-release` skill when asked to publish a version).
