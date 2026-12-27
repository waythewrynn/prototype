---
name: entity-studio
description: >-
  Create or evolve structural domain entities in Spec Studio projects
  (`spec-portal/projects/<project>/entities/<EntityName>.yaml`). Use when defining
  what an entity (e.g. Client, Contrat, Puits, Projet) is composed of, adding
  attributes, data types, keys, or relationships, and propagating schema impacts
  to referencing specs.
---

# Entity Studio Skill

Use this skill whenever defining or modifying structural domain entities inside a Spec Studio project repository (e.g. `spec-portal/projects/forage/entities/`).

## File Location & Naming

- One YAML file per entity in **PascalCase**: `spec-portal/projects/<project>/entities/<EntityName>.yaml` (e.g. `Client.yaml`, `Contrat.yaml`, `Puits.yaml`).

## Required YAML Schema

```yaml
name: "Contrat"
category: "Référentiels"
description: "Description structurelle de l'entité et de son rôle métier."
fields:
  - name: "id"
    type: "UUID"
    required: true
    key: "PK"           # PK | FK | UQ | ""
    description: "Identifiant technique"
  - name: "clientId"
    type: "Ref<Client>"
    required: true
    key: "FK"
    description: "Client associé"
relations:
  - target: "Client"
    cardinality: "*..1" # 1..1 | 1..* | *..1 | *..* | 1..0..1
    label: "conclu avec"
```

## Impact Propagation Procedure

1. Read existing `entities/*.yaml` to keep types, foreign keys (`Ref<Target>`), and bidirectional relations consistent.
2. When adding/changing/removing fields on an entity, scan `specs/*.yaml` for specs listing that entity in `entities:`.
3. Report the list of potentially impacted specs to the user and ask (or update if instructed) whether any spec whose behavior changed should be flipped to `status: "Under Review"`.
