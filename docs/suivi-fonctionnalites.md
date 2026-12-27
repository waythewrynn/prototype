# Suivi Exhaustif des Fonctionnalités — SGPF (DFH Forage)

- **Dernière mise à jour :** 18/12/2026 (suite à la réunion de revue du prototype)
- **Version Excel associée :** [`suivi-fonctionnalites.csv`](./suivi-fonctionnalites.csv) (UTF-8 BOM, séparateur `;`)

## Légende des statuts

- **État Prototype :** `Implémenté` | `À modifier` | `Nouveau` | `À abstraire / retirer`
- **Statut Métier :**
  - `Validé` — Besoin confirmé par le métier
  - `À spécifier` — En attente de détails, listes ou formules métier
  - `Proposition` — Suggestion technique/fonctionnelle soumise à arbitrage
  - `En attente de validation` — Existant au prototype (ou évoqué), à confirmer formellement

## Synthèse globale

| Module | Validé | À spécifier | Proposition | En attente de validation | Total |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Référentiels | 9 | 5 | 3 | 2 | **19** |
| Projets | 10 | 1 | 2 | 6 | **19** |
| RJ (Rapport Journalier) | 8 | 2 | 0 | 5 | **15** |
| Attachements & Facturation | 0 | 1 | 1 | 7 | **9** |
| Tableau de bord & BI | 0 | 0 | 1 | 7 | **8** |
| Transverses & Sécurité | 1 | 0 | 0 | 4 | **5** |
| **Total** | **28** | **9** | **7** | **31** | **75** |

---

## 1. Référentiels

| ID | Module | Sous-module | Fonctionnalité | État Prototype | Statut Métier | Commentaire / Action attendue |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| REF-01 | Référentiels | Clients | Menu et gestion complète (création, consultation, modification) du référentiel Clients pour sélection lors de la création d'un contrat | Nouveau | Validé | Nécessaire puisque la création des contrats se fait désormais dans SGPF (DFH Forage) |
| REF-02 | Référentiels | Contrats | Création et gestion des contrats directement côté DFH Forage (au lieu de l'import depuis Facturation) | À modifier | Validé | Inverser l'écran actuel Contrats (import externe → création locale) |
| REF-03 | Référentiels | Contrats | Paramètres détaillés du contrat (champs obligatoires, dates prévisionnelles, paramètres métier) | À modifier | À spécifier | Liste complète des champs d'un contrat à fournir par le métier DFH |
| REF-04 | Référentiels | Contrats | Paramétrage de la liste des NPT applicables par contrat | Nouveau | À spécifier | Dépend de la liste des champs contrat (REF-03) et de la taxonomie NPT (REF-17) |
| REF-05 | Référentiels | Contrats / Services | Gestion des services / prestations rattachés directement au contrat (tarifs, unités, forfait) | À modifier | Proposition | Lié à la suppression/abstraction de la couche Programme (REF-06) |
| REF-06 | Référentiels | Programmes | Abstraction de la notion de « Programme » et inversion du flux vers Facturation (création contrat + services dans SGPF, propagation automatique vers Facturation à la création d'un projet) | À abstraire / retirer | Proposition | La notion de Programme prête à confusion ; arbitrage métier attendu |
| REF-07 | Référentiels | Puits | Création, consultation et gestion des puits (nom, bassin, coordonnées lat/lon, profondeur cible) | Implémenté | Validé | Existant dans l'écran Puits |
| REF-08 | Référentiels | Puits | Enrichissement des paramètres de création d'un puits (région, wilaya et champs complémentaires) | À modifier | À spécifier | Liste complète des paramètres à saisir lors de la création d'un puits à fournir par le métier |
| REF-09 | Référentiels | Puits | Association d'un puits à un contrat | Nouveau | Validé | Permet le filtrage des puits par contrat lors de la création d'un projet (PRJ-01) |
| REF-10 | Référentiels | Puits | Consultation de la fiche lithologique depuis le menu Puits (comparaison lithologie actuelle vs prévisionnelle) | Nouveau | Validé | Accès direct depuis la liste/détail des puits |
| REF-11 | Référentiels | Appareils | Référentiel des appareils de forage (nom, type, statut disponible/affecté/maintenance) | Implémenté | Validé | Existant dans l'écran Appareils |
| REF-12 | Référentiels | Appareils | Affichage du lieu actuel de l'appareil et du projet auquel il est affecté | Nouveau | Validé | Visibilité opérationnelle immédiate dans la liste des appareils |
| REF-13 | Référentiels | Appareils | Historique des déplacements de l'appareil | Nouveau | Proposition | Traçabilité des affectations et mouvements successifs de chaque appareil |
| REF-14 | Référentiels | Appareils | Gestion du lieu d'un appareil lorsqu'il n'est affecté à aucun projet (ex. sélection/saisie de lieu ou trajet De → Vers enregistré) | Nouveau | À spécifier | Règle de gestion à définir avec le métier (liste de lieux fixes, saisie libre ou mouvements De → Vers) |
| REF-15 | Référentiels | Phases & Sous-phases | Écran dédié à la définition du référentiel des phases et de leurs sous-phases (manquant actuellement) | Nouveau | Validé | Distinct du menu Modèles de Phases qui regroupe des phases sous forme de gabarits |
| REF-16 | Référentiels | Modèles de phases | Création/gestion des modèles (gabarits) regroupant des phases et leurs sous-phases avec durées par défaut | À modifier | Validé | Existant pour les phases simples (écran Modèles de Phases), à étendre aux sous-phases |
| REF-17 | Référentiels | NPT & Entités responsables | Arborescence des causes NPT et référentiel des entités responsables structuré en hiérarchie Nature > Entité > NPT | À modifier | À spécifier | Liste complète structurée par Nature > Entité > NPT à transmettre par le métier |
| REF-18 | Référentiels | Opérations techniques | Référentiel des types d'opérations techniques (ex-opérations non facturables) et leurs paramètres dynamiques | Implémenté | En attente de validation | Aligner le libellé sur « Opérations techniques » et valider le catalogue existant |
| REF-19 | Référentiels | Lithologie | Liste des natures de roches (Sable, Argile, Calcaire, Sel, Grès, Marne, Dolomie, Anhydrite, Roche) et palette visuelle | Implémenté | En attente de validation | Confirmer l'exhaustivité des natures de roches et leurs couleurs |

---

## 2. Projets

| ID | Module | Sous-module | Fonctionnalité | État Prototype | Statut Métier | Commentaire / Action attendue |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| PRJ-01 | Projets | Création projet | Filtrage des puits par contrat sélectionné, en n'affichant que les puits non encore associés à un projet ; liaison automatique du puits au projet à la création | À modifier | Validé | Dépend de REF-09 (lien Puits–Contrat) |
| PRJ-02 | Projets | Création projet | Convention de nommage standardisée `<Année>_<Client>_<Nom du puits>` | À modifier | Validé | Génération automatique ou pré-remplissage du nom du projet |
| PRJ-03 | Projets | Création projet | Date prévisionnelle du projet reprise automatiquement depuis le contrat | À modifier | Validé | Dépend de REF-03 (dates dans le contrat) |
| PRJ-04 | Projets | Création projet | Typologie projet : Puits d'eau (1 phase / 2 phases) et Puits masse | Nouveau | Validé | Champ type de projet à ajouter dans le formulaire de création |
| PRJ-05 | Projets | Création projet | Typologie projet : Reprise avec champ sélection multiple + 1 dernier type manquant à préciser | Nouveau | À spécifier | Liste des options de sélection multiple Reprise et dernier type de projet à fournir par le métier |
| PRJ-06 | Projets | ODS | Création de l'ODS différable : possibilité de créer et démarrer un projet avant d'ajouter l'ODS | À modifier | Validé | Lever l'obligation d'avoir un ODS à la création/au démarrage du projet |
| PRJ-07 | Projets | Planification | Gestion des dates prévisionnelles, statuts du projet (Planifié, En cours, Terminé, Suspendu) et gel partiel après 1er RJ validé | Implémenté | En attente de validation | Vérifier la compatibilité des règles de gel avec la création différée d'ODS |
| PRJ-08 | Projets | Phases & Sous-phases | Initialisation des phases et sous-phases à partir d'un modèle de phases, avec possibilité d'ajouter manuellement des phases et sous-phases ensuite | À modifier | Validé | Dépend de REF-15 et REF-16 |
| PRJ-09 | Projets | Phases | Affichage de la liste des phases sélectionnables dans un ordre logique défini lors de l'ajout à un projet | À modifier | Validé | Ajouter un champ d'ordre logique dans le référentiel des phases (au lieu du tri alphabétique par code) |
| PRJ-10 | Projets | Phases | Association des services du contrat/devis aux phases (et sous-phases) | À modifier | En attente de validation | Étendre l'association phase → services au niveau des sous-phases |
| PRJ-11 | Projets | Appareils | Affectation d'un ou plusieurs appareils sur une période projet avec alerte de chevauchement (affectation parallèle autorisée avec alerte visuelle) | Implémenté | En attente de validation | Lier à la mise à jour du lieu actuel / historique des déplacements (REF-12, REF-13) |
| PRJ-12 | Projets | Devis & Avenants | Gestion des versions de devis et création d'avenants tarifaires à date d'effet | Implémenté | En attente de validation | À réévaluer selon la nouvelle architecture Contrat / Facturation (REF-02, REF-06) |
| PRJ-13 | Projets | Fiche technique prévisionnelle | Saisie manuelle et outils complets d'édition/modification de la fiche technique prévisionnelle | À modifier | Validé | Remplacer la génération purement automatique par un écran de saisie/édition complet |
| PRJ-14 | Projets | Fiche technique prévisionnelle | Aide à la création via comparaison optionnelle avec les puits comparables proches | À modifier | Proposition | Proposer les puits proches comme référence lors de la saisie prévisionnelle uniquement |
| PRJ-15 | Projets | Suivi lithologique projet | Comparaison pendant le projet de la fiche réelle/actuelle avec la fiche prévisionnelle (au lieu des puits proches) | À modifier | Validé | La comparaison puits proches est déplacée vers le volet BI (DSH-07) |
| PRJ-16 | Projets | Affichage lithologique | Fusion visuelle des étages de même nature avec fusion des commentaires / travaux, commentaire global par étage en prévisionnel, et mise en page : étage coloré à gauche, désignation au centre, travaux/commentaires à droite | À modifier | Validé | Évolution de la vue lithologique et de la saisie de la fiche prévisionnelle |
| PRJ-17 | Projets | Fiche technique finale | Génération de la fiche technique finale (formulaire MLSE-113) à partir des données réelles consolidées et validation/gel | Implémenté | En attente de validation | Confirmer le format final attendu (formulaire MLSE-113) |
| PRJ-18 | Projets | Propagation Facturation | Création/synchronisation automatique des données projet vers le module Facturation dès création du projet | Nouveau | Proposition | Contrepartie de l'abstraction du Programme (REF-06) |
| PRJ-19 | Projets | Audit projet | Historique d'audit par projet (création, avenants, déverrouillages RJ, validations) | Implémenté | En attente de validation | Confirmer les événements métier à tracer |

---

## 3. Rapport Journalier (RJ)

| ID | Module | Sous-module | Fonctionnalité | État Prototype | Statut Métier | Commentaire / Action attendue |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| RJ-01 | RJ | Saisie RJ | Création/édition d'un RJ par date (brouillon, soumission, validation/verrouillage par Super Intendant) | Implémenté | En attente de validation | Confirmer le circuit de validation (Chef de Chantier → Super Intendant) |
| RJ-02 | RJ | Contrôle fenêtre ODS | Adaptation du contrôle de date RJ lorsque l'ODS est créé ultérieurement (projet démarré avant ODS) | À modifier | Validé | Ne plus bloquer la saisie de RJ si l'ODS n'est pas encore renseigné (PRJ-06) |
| RJ-03 | RJ | Terminologie | Renommage de la section « Services facturables » en « Rapport quotidien » (suppression du terme « facturable » dans le RJ) | À modifier | Validé | Modification de libellé dans le formulaire RJ et l'export |
| RJ-04 | RJ | Terminologie | Renommage des « Opérations non facturables » en « Opérations techniques » | À modifier | Validé | Modification de libellé dans le formulaire RJ, le référentiel et l'export |
| RJ-05 | RJ | Rapport quotidien | Association des services au niveau de la sous-phase (quantités, unités, achèvement phase/sous-phase) | À modifier | Validé | Dépend de l'introduction des sous-phases (REF-15, PRJ-08) |
| RJ-06 | RJ | Rapport quotidien | Association des opérations techniques au niveau de la sous-phase (avec paramètres et commentaires) | À modifier | Validé | Permet le suivi complet des travaux réalisés par sous-phase |
| RJ-07 | RJ | Lithologie journalière | Saisie des intervalles de profondeur (De → À), continuité automatique de la profondeur de départ, étage, nature de roche et travaux/commentaires | Implémenté | Validé | Vérifier l'intégration avec la fusion des commentaires / travaux (PRJ-16) |
| RJ-08 | RJ | NPT | Saisie des arrêts NPT filtrés selon la liste de NPT du contrat et la hiérarchie Nature > Entité > NPT | À modifier | À spécifier | Dépend de REF-04 (NPT par contrat) et REF-17 (hiérarchie Nature > Entité > NPT) |
| RJ-09 | RJ | NPT | Option permettant de marquer un NPT comme facturable | Nouveau | Validé | Case à cocher / indicateur sur la ligne NPT du RJ |
| RJ-10 | RJ | NPT | Option permettant d'indiquer si un NPT impacte la durée du projet (extension date fin / calcul retard) | Nouveau | Validé | Alimente le calcul du retard net / date fin effective (DSH-03) |
| RJ-11 | RJ | NPT | Calcul automatique du prix/coût d'un NPT facturable | Nouveau | À spécifier | Formule de calcul du prix des NPT facturables à fournir par le métier / Facturation |
| RJ-12 | RJ | Imprévus / Stand-by | Saisie des imprévus (type, durée heures, jours d'impact délai, responsable, impact date fin ODS) | Implémenté | En attente de validation | Vérifier l'articulation / éventuel recouvrement avec les NPT impactant la durée (RJ-10) |
| RJ-13 | RJ | Clôture journalière | Type de clôture, motif et remarques générales du RJ | Implémenté | En attente de validation | Valider la liste des types de clôture |
| RJ-14 | RJ | Déverrouillage RJ | Déverrouillage d'un RJ validé par Super Intendant avec motif obligatoire tracé en audit et mode d'édition restreint si déjà facturé | Implémenté | En attente de validation | Confirmer les profils autorisés à déverrouiller |
| RJ-15 | RJ | Export RJ | Export imprimable / PDF en version Interne (complète avec NPT) et version Client (sans NPT internes), aligné sur la nouvelle terminologie | À modifier | En attente de validation | Mettre à jour les titres (« Rapport quotidien », « Opérations techniques ») et valider les règles d'exclusion NPT Client |

---

## 4. Attachements & Facturation

| ID | Module | Sous-module | Fonctionnalité | État Prototype | Statut Métier | Commentaire / Action attendue |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ATT-01 | Attachements | Génération d'attachements | Génération d'attachements mensuels ou finaux sur RJ validés uniquement, avec regroupement automatique des prestations par période et tarif unitaire (séparation des lignes en cas de changement de prix par avenant) | Implémenté | En attente de validation | Confirmer la règle de regroupement tarifaire et la périodicité |
| ATT-02 | Attachements | Règle 0 DA | Ne pas générer d'attachement si aucune prestation facturable validée sur la période (montant nul) | Implémenté | En attente de validation | Règle à valider avec le métier Facturation |
| ATT-03 | Attachements | Cycle de vie | Workflow Brouillon → Revu → Émis (figé définitivement) et alertes de complétude | Implémenté | En attente de validation | Valider les statuts et les rôles de validation |
| ATT-04 | Attachements | Recalcul | Détection « À recalculer » et recalcul d'un attachement brouillon/revu après modification d'un RJ | Implémenté | En attente de validation | Confirmer le comportement attendu après déverrouillage RJ |
| ATT-05 | Attachements | Annulation d'un attachement émis | Annulation avec motif obligatoire d'un attachement émis afin de corriger un RJ et générer une nouvelle révision | Implémenté | En attente de validation | Règle à valider avec le métier Facturation |
| ATT-06 | Attachements | Intégration NPT facturables | Inclusion des lignes de NPT marqués facturables dans le calcul de l'attachement selon la formule métier | Nouveau | À spécifier | Dépend de la formule de calcul des NPT facturables (RJ-11) |
| ATT-07 | Attachements | Abstraction Facturation | Périmètre exact du module Attachements dans SGPF vs export/propagation vers le système de Facturation externe | À modifier | Proposition | À confirmer en même temps que l'abstraction du Programme (REF-06) |
| ATT-08 | Attachements | Modes de facturation | Prise en charge des modes de facturation (Forfait / Bordereau unitaire / Mixte) et avenants tarifaires | Implémenté | En attente de validation | Vérifier la couverture de tous les types de contrats DFH |
| ATT-09 | Attachements | Confidentialité des prix | Masquage complet des prix et de l'accès aux Attachements pour le rôle Chef de Chantier | Implémenté | En attente de validation | Confirmer la matrice de visibilité des prix par rôle |

---

## 5. Tableau de bord & BI

| ID | Module | Sous-module | Fonctionnalité | État Prototype | Statut Métier | Commentaire / Action attendue |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| DSH-01 | Tableau de bord | Filtres globaux | Filtrage multi-critères par Projet, Contrat, Granularité (Mois/Jour) et plage de dates | Implémenté | En attente de validation | Ajouter éventuellement filtre Client / Type projet / Région une fois créés |
| DSH-02 | Tableau de bord | Indicateur Avancement pondéré | Calcul de l'avancement global pondéré par la durée des phases (et prise en compte des sous-phases si retenu) | À modifier | En attente de validation | Définir le poids des sous-phases dans le calcul d'avancement |
| DSH-03 | Tableau de bord | Indicateur Retard net vs ODS | Calcul du retard net par rapport à l'ODS après déduction des jours d'imprévus / NPT impactant la durée | À modifier | En attente de validation | Aligner la formule avec RJ-10 (NPT impactant la durée) et gérer l'absence d'ODS initial (PRJ-06) |
| DSH-04 | Tableau de bord | Indicateur Production & NPT | Métrage foré validé, total heures NPT (interne / facturable) et série temporelle d'activité | À modifier | En attente de validation | Distinguer heures NPT facturables vs internes si souhaité |
| DSH-05 | Tableau de bord | Indicateur Facturation | Montants émis et en attente (visibles uniquement pour les profils autorisés aux prix) | Implémenté | En attente de validation | Soumis à la règle de confidentialité des prix (ATT-09) |
| DSH-06 | Tableau de bord | Suivi détaillé par projet | Tableau synthétique des projets (statut, avancement, retard, métrage, NPT, RJ validés) | Implémenté | En attente de validation | Ajouter éventuellement l'appareil affecté et le type de projet |
| DSH-07 | Tableau de bord | Volet BI | Corrélation et comparaison des puits proches déplacée du détail projet vers un volet BI dédié dans le tableau de bord | Nouveau | Proposition | Déplace l'analyse multi-puits existante (vue lithologique) dans le module BI |
| DSH-08 | Tableau de bord | Visibilité par profil | Distinction vue consolidée (Directeur) vs vue opérationnelle (autres rôles) | Implémenté | En attente de validation | Valider les indicateurs visibles par profil |

---

## 6. Transverses & Sécurité

| ID | Module | Sous-module | Fonctionnalité | État Prototype | Statut Métier | Commentaire / Action attendue |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| TRV-01 | Transverses | Gestion des rôles (droits d'accès) | Matrice des droits (Chef de Chantier, Super Intendant, Chef de Groupe, Directeur) et confidentialité prix | Implémenté | En attente de validation | Confirmer la liste finale des rôles et permissions réelles (hors sélecteur démo) |
| TRV-02 | Transverses | Traçabilité & Audit | Journal d'audit global des actions sensibles (utilisateur, rôle, date, motif, détails) | Implémenté | En attente de validation | Valider la durée de conservation et les écrans de consultation |
| TRV-03 | Transverses | Outil de feedback prototype | Annotation d'écran (flèches, notes, repères, floutage), export PC / presse-papiers et journal de feedback avec export ZIP | Implémenté | Validé | En place pour la collecte des retours pendant la phase prototype |
| TRV-04 | Transverses | Persistance & Compatibilité Oracle | Modèle de données compatible Oracle (séquences, types, migration depuis la base de démonstration) | Implémenté | En attente de validation | Configuration cible Oracle déjà préparée pour la mise en production |
| TRV-05 | Transverses | Impression & Exports | Mise en page dédiée à l'impression pour les RJ et fiches | Implémenté | En attente de validation | Étendre à la fiche lithologique et aux états demandés par le métier |
