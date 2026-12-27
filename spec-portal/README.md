# Spec Studio v2 — Portail de Spécification Git-Native

Application autonome de spécification fonctionnelle et de modélisation structurelle (Entités) avec **versioning Git natif**, **comparateur side-by-side façon IntelliJ IDEA**, **assistant IA inline** et **skills Antigravity** pour l'édition directe dans les docs.

## Démarrage rapide

### Application Desktop Native (Rust + Tauri v2)

```powershell
cd spec-portal
npm install
npm run tauri:dev
```

Pour générer l'exécutable Windows autonome (`.exe` / `.msi`) :

```powershell
npm run tauri:build
```

### Mode Navigateur (optionnel)

```powershell
npm run dev
```

Ouvrez ensuite `http://localhost:5175`.

## Skills intégrés (`skills/`)

Les skills IA vivent dans `spec-portal/skills/` (`spec-author`, `entity-studio`, `spec-git-release`). Chaque projet créé, cloné ou attaché reçoit automatiquement un `.agents/skills.json` pointant vers ce dossier parent `skills/`.

## Architecture Git-Native Multi-Projets

Chaque projet enregistré est un dépôt Git autonome (cloné, attaché localement ou initialisé) contenant **une seule vérité courante** :

```text
spec-portal/projects/<projet>/
├── project.yaml          # Métadonnées, modules, acteurs, glossaire
├── entities/             # 1 fichier YAML par entité (Client.yaml, Contrat.yaml...)
└── specs/                # 1 fichier YAML par spec (REF-01.yaml, PRJ-01.yaml...)
```

- **Versioning sans friction** : modifiez vos specs/entités dans l'app ou dans votre IDE/chat, puis cliquez sur **Commit & Push** (avec tag optionnel `v0.3.0`).
- **Comparaison Side-by-Side (IntelliJ)** : comparez deux commits, deux tags (`v0.1.0` vs `v0.2.0`) ou le `Working Copy` vs `HEAD` sans jamais toucher votre dossier de travail (lecture mémoire via `git show`).
- **Cycle de statut unique (1 tag par spec)** : `New` → `Validated` → `Implemented` → `Tested` → `Released`, et `Under Review` dès qu'une spec est modifiée et doit être revalidée.
- **Navigation Dépendances avec Retour** : cliquer une dépendance (`→ REF-09`) affiche un fil d'Ariane et un bouton **← Retour** pour ne jamais se perdre.
- **Assistant IA Inline & Skills Workspace** : configurez votre clé Gemini ou OpenAI/Ollama via l'icône **⚙ IA** du rail gauche, ou utilisez les skills `.agents/skills/spec-author`, `entity-studio` et `spec-git-release` directement dans le chat.
