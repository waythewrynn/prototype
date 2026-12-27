---
name: spec-writing-standard
description: >-
  Grammar, title convention, and writing templates for functional specifications
  in Spec Studio. Use whenever writing, reviewing, or rewriting spec titles,
  descriptions, business rules, or acceptance criteria so every spec is concise,
  unambiguous, and consistent across the project.
---

# Spec Writing Standard (Grammar & Templates)

Follow this standard strictly whenever authoring or refining any specification in `specs/<ID>.yaml` so titles are immediately scannable and descriptions leave zero ambiguity for both business stakeholders and developers.

## 1. Spec Title Grammar (Short & Scannable)

- **Length:** 4 to 9 words max (never put a multi-clause paragraph in `title`).
- **Structure:** Start with an **infinitive action verb** (or clear action noun) + **domain object** + optional context:
  - `<Verbe à l'infinitif> <Objet métier> [contexte court]`
- **Good examples:**
  - `Filtrer et lier un puits par contrat`
  - `Créer et gérer les contrats côté DFH`
  - `Autoriser le démarrage projet sans ODS`
  - `Marquer un arrêt NPT comme facturable`
- **Bad examples (avoid):**
  - `Filtrage des puits par contrat sélectionné, en n'affichant que les puits non encore associés à un projet ; liaison automatique...` *(too long — details belong in `description` and `businessRules`)*

## 2. Description Grammar (EARS — Easy Approach to Requirements Syntax)

Write `description` using one of these **4 formal, unambiguous sentence templates** (in French by default, or English if the project is in English):

1. **Ubiquitous (always available capability):**
   - `Le système doit permettre à <Acteur> de <Action précise> afin de <Objectif métier>.`
   - *(EN: `The system shall allow <Actor> to <Action> in order to <Goal>.`)*
2. **Event-Driven (triggered by an action/event):**
   - `Lorsque <Événement / Contexte>, le système doit <Comportement précis>.`
   - *Example:* `Lors de la création d'un projet, après sélection du contrat, le système doit afficher uniquement les puits rattachés à ce contrat et non encore affectés à un projet, puis lier automatiquement le puits sélectionné au projet créé.`
3. **State-Driven (while in a specific state):**
   - `Tant que <État du système>, le système doit <Comportement>.`
   - *Example:* `Tant qu'aucun ODS n'est renseigné sur un projet actif, le système doit autoriser la saisie des Rapports Journaliers sans blocage sur la fenêtre de dates ODS.`
4. **Conditional / Guard (exception or restriction):**
   - `Si <Condition>, le système doit <Action / Restriction>.`
   - *Example:* `Si l'utilisateur a le rôle Chef de Chantier, le système doit masquer tous les prix unitaires, montants et écrans d'attachement.`

## 3. Business Rules (`businessRules`) — The Invariants / Laws

- Prefix every rule with `RG-<CODE>-<NN> :` (e.g., `RG-PRJ-01 :`).
- State a **single verifiable law, formula, or constraint** that must always hold (UI, API, and DB):
  - `RG-PRJ-01 : Un puits n'est sélectionnable que si puits.contratId == projet.contratId ET puits.projetId == null.`
  - `RG-PRJ-02 : Un puits ne peut être rattaché qu'à un seul projet à la fois.`

## 4. Acceptance Criteria (`acceptanceCriteria`) — The Pass/Fail Tests

- Always use **`Étant donné ... , lorsque ... , alors ...`** (*Given / When / Then*).
- Use concrete values so a tester or developer can turn each line directly into a test case:
  - `Étant donné un contrat C1 ayant 3 puits dont 1 déjà affecté, lorsque l'utilisateur sélectionne C1 à la création d'un projet, alors seuls les 2 puits disponibles sont affichés.`

## 5. Quality Checklist Before Saving

- [ ] `title` is concise (4–9 words) and starts with a clear action verb.
- [ ] `description` follows an EARS template (`Le système doit...` / `Lorsque...` / `Si...` / `Tant que...`).
- [ ] Every constraint/formula is extracted into `businessRules[]`, not buried in prose.
- [ ] Every verifiable behavior has at least one `Étant donné / Lorsque / Alors` test in `acceptanceCriteria[]`.
- [ ] Referenced entities match exact filenames in `entities/*.yaml` and dependencies match `specs/*.yaml`.
