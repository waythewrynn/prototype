import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORTAL_ROOT = path.resolve(__dirname, '..');
const REPO_DIR = path.join(PORTAL_ROOT, 'projects', 'forage');
const MD_PATH = path.resolve(PORTAL_ROOT, '..', 'docs', 'suivi-fonctionnalites.md');

function git(args) {
  execFileSync('git', args, { cwd: REPO_DIR, stdio: 'pipe', windowsHide: true });
}

function writeYaml(relPath, data) {
  const full = path.join(REPO_DIR, relPath);
  fs.mkdirSync(path.dirname(full), { recursive: true });
  fs.writeFileSync(
    full,
    yaml.dump(data, { lineWidth: 120, noRefs: true, quotingType: '"' }),
    'utf8'
  );
}

// Reset forage repo cleanly if re-seeding
if (fs.existsSync(REPO_DIR)) {
  fs.rmSync(REPO_DIR, { recursive: true, force: true });
}
fs.mkdirSync(REPO_DIR, { recursive: true });
git(['init']);
git(['config', 'user.name', 'Équipe Projet SGPF']);
git(['config', 'user.email', 'sgpf@enageo.dz']);

const md = fs.readFileSync(MD_PATH, 'utf8');
const moduleMap = {
  'Référentiels': 'referentiels',
  'Projets': 'projets',
  'RJ': 'rj',
  'Attachements': 'attachements',
  'Tableau de bord': 'dashboard',
  'Transverses': 'transverses',
};

const modules = [
  { id: 'referentiels', code: 'REF', name: 'Référentiels', description: 'Clients, Contrats, Puits, Appareils, Phases & Sous-phases, NPT, Opérations techniques et Lithologie.' },
  { id: 'projets', code: 'PRJ', name: 'Projets & Préparation Forage', description: 'Création projet, ODS différable, phases/sous-phases, appareils, devis et suivi lithologique.' },
  { id: 'rj', code: 'RJ', name: 'Rapport Journalier (RJ)', description: 'Saisie quotidienne chantier : rapport quotidien, opérations techniques, lithologie, NPT et validation.' },
  { id: 'attachements', code: 'ATT', name: 'Attachements & Facturation', description: 'Consolidation tarifaire sur RJ validés, NPT facturables, cycle de vie et confidentialité prix.' },
  { id: 'dashboard', code: 'DSH', name: 'Tableau de bord & BI', description: 'Pilotage opérationnel et direction : avancement, retard net vs ODS, production, NPT et BI multi-puits.' },
  { id: 'transverses', code: 'TRV', name: 'Transverses & Sécurité', description: 'RBAC, confidentialité des prix, journal d’audit, compatibilité Oracle et exports imprimables.' },
];

const actors = [
  {
    id: 'chef-chantier',
    name: 'Chef de Chantier',
    role: 'Exploitation terrain',
    responsibilities: [
      'Saisit quotidiennement le Rapport Journalier (RJ) : services, opérations techniques, lithologie et NPT.',
      'Soumet le RJ pour validation au Super Intendant.',
      'Aucun accès aux prix ni au module Attachements.',
    ],
  },
  {
    id: 'super-intendant',
    name: 'Super Intendant',
    role: 'Supervision opérationnelle',
    responsibilities: [
      'Contrôle, valide et verrouille les Rapports Journaliers.',
      'Peut déverrouiller un RJ validé avec motif obligatoire tracé en audit.',
    ],
  },
  {
    id: 'chef-groupe',
    name: 'Chef de Groupe / DFH',
    role: 'Gestion contrats & projets',
    responsibilities: [
      'Crée et paramètre les Clients, Contrats, Puits et Projets côté DFH Forage.',
      'Affecte les appareils, gère phases/sous-phases et prépare les attachements.',
    ],
  },
  {
    id: 'directeur',
    name: 'Directeur DFH',
    role: 'Pilotage stratégique & BI',
    responsibilities: [
      'Consulte la vue consolidée du Tableau de bord et le volet BI multi-puits.',
    ],
  },
];

// Infer linked domain entities from text
function inferEntities(subModule, text) {
  const hay = `${subModule} ${text}`.toLowerCase();
  const res = [];
  if (hay.includes('client')) res.push('Client');
  if (hay.includes('contrat') || hay.includes('service') || hay.includes('devis')) res.push('Contrat');
  if (hay.includes('puits') || hay.includes('litholog')) res.push('Puits');
  if (hay.includes('projet') || hay.includes('ods')) res.push('Projet');
  if (hay.includes('appareil')) res.push('Appareil');
  if (hay.includes('sous-phase')) res.push('SousPhase');
  if (hay.includes('phase')) res.push('Phase');
  if (hay.includes('rj') || hay.includes('rapport journalier') || hay.includes('rapport quotidien')) res.push('RapportJournalier');
  if (hay.includes('npt') || hay.includes('entité')) res.push('NPT');
  if (hay.includes('attachement') || hay.includes('factur')) res.push('Attachement');
  return [...new Set(res)];
}

// Parse 75 specs from suivi-fonctionnalites.md
const rawRows = [];
for (const line of md.split(/\r?\n/)) {
  const m = line.match(/^\|\s*([A-Z]{2,3}-\d{2})\s*\|\s*([^|]+)\|\s*([^|]+)\|\s*([^|]+)\|\s*([^|]+)\|\s*([^|]+)\|\s*([^|]+)\|$/);
  if (!m) continue;
  const [, id, modRaw, subModule, title, protoStatus, bizStatus, comment] = m.map((s) => s.trim());
  rawRows.push({
    id,
    moduleId: moduleMap[modRaw] || 'transverses',
    subModule,
    title,
    protoStatus,
    bizStatus,
    comment,
  });
}

// Pre-meeting overrides for Commit 1 (v0.1.0)
const preMeetingOverrides = {
  'REF-02': { title: 'Consultation des contrats importés depuis Facturation', description: 'Les contrats sont créés côté Facturation puis importés en lecture seule dans SGPF.' },
  'REF-03': { title: 'Paramètres de base du contrat (référence, client texte, montant)', description: 'Champs contractuels minimaux issus de l’import Facturation.' },
  'REF-05': { title: 'Services et prestations rattachés via la couche Programme', description: 'Les prestations tarifaires sont liées au Programme avant affectation au projet.' },
  'REF-06': { title: 'Gestion de la couche « Programme » synchronisée depuis Facturation', description: 'Entité intermédiaire Programme regroupant contrats et prestations.' },
  'REF-08': { title: 'Création de puits avec attributs géographiques de base', description: 'Nom, bassin, coordonnées lat/lon et profondeur cible.' },
  'REF-16': { title: 'Modèles de phases simples (sans sous-phases)', description: 'Gabarits regroupant uniquement des phases de niveau 1.' },
  'REF-17': { title: 'Liste plate des causes NPT et entités responsables', description: 'Référentiel NPT simple sans hiérarchie Nature > Entité > NPT.' },
  'PRJ-01': { title: 'Sélection libre d’un puits parmi l’ensemble du référentiel', description: 'Tous les puits du référentiel sont affichés sans filtrage par contrat.' },
  'PRJ-02': { title: 'Saisie libre du nom du projet', description: 'Champ texte libre sans convention imposée.' },
  'PRJ-03': { title: 'Saisie manuelle de la date prévisionnelle du projet', description: 'Date prévisionnelle renseignée à la main indépendamment du contrat.' },
  'PRJ-06': { title: 'ODS obligatoire avant démarrage du projet et saisie des RJ', description: 'Le démarrage projet exige la création préalable d’un ODS.' },
  'PRJ-08': { title: 'Initialisation des phases (niveau 1 uniquement) à partir d’un modèle', description: 'Création des phases projet sans sous-phases.' },
  'PRJ-09': { title: 'Liste des phases sélectionnables triée par ordre alphabétique de code', description: 'Tri alphabétique par défaut.' },
  'PRJ-13': { title: 'Génération automatique initiale de la fiche technique prévisionnelle', description: 'Édition manuelle limitée.' },
  'PRJ-15': { title: 'Comparaison pendant le projet de la fiche réelle avec les puits proches', description: 'L’écran de suivi lithologique projet compare le forage aux puits proches.' },
  'PRJ-16': { title: 'Affichage lithologique standard par intervalles bruts', description: 'Affichage ligne par ligne sans fusion automatique des commentaires.' },
  'RJ-02': { title: 'Contrôle strict de la date RJ dans la fenêtre ODS', description: 'La saisie d’un RJ est bloquée hors fenêtre ODS ou si ODS absent.' },
  'RJ-03': { title: 'Section « Services facturables » dans le formulaire RJ', description: 'Libellé initial dans le formulaire RJ.' },
  'RJ-04': { title: 'Section « Opérations non facturables » dans le formulaire RJ', description: 'Libellé initial dans le formulaire RJ.' },
  'RJ-05': { title: 'Association des services au niveau de la phase uniquement', description: 'Granularité phase de niveau 1.' },
  'RJ-06': { title: 'Association des opérations non facturables au niveau de la phase', description: 'Granularité phase globale.' },
  'RJ-08': { title: 'Saisie des arrêts NPT sur liste globale non filtrée par contrat', description: 'Tous les codes NPT sont disponibles quel que soit le contrat.' },
};

// Entities v0.1.0
const entitiesV1 = [
  {
    name: 'Contrat',
    category: 'Référentiels',
    description: 'Contrat importé depuis le système Facturation (avant refonte DFH).',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'reference', type: 'String(50)', required: true, key: 'UQ', description: 'Numéro de contrat' },
      { name: 'clientNom', type: 'String(120)', required: true, key: '', description: 'Nom client (texte libre)' },
      { name: 'programmeId', type: 'Ref<Programme>', required: true, key: 'FK', description: 'Couche Programme externe' },
    ],
    relations: [{ target: 'Projet', cardinality: '1..*', label: 'déclenche' }],
  },
  {
    name: 'Puits',
    category: 'Référentiels',
    description: 'Puits de forage avec coordonnées géographiques et profondeur cible.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'nom', type: 'String(80)', required: true, key: 'UQ', description: 'Désignation du puits' },
      { name: 'bassin', type: 'String(60)', required: true, key: '', description: 'Bassin géologique' },
      { name: 'latitude', type: 'Decimal(9,6)', required: false, key: '', description: 'Latitude GPS' },
      { name: 'longitude', type: 'Decimal(9,6)', required: false, key: '', description: 'Longitude GPS' },
      { name: 'profondeurCible', type: 'Number(m)', required: true, key: '', description: 'Profondeur cible en mètres' },
    ],
    relations: [{ target: 'Projet', cardinality: '1..0..1', label: 'foré par' }],
  },
  {
    name: 'Projet',
    category: 'Opérations',
    description: 'Projet de forage avec ODS obligatoire au démarrage et planification de phases.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'nom', type: 'String(120)', required: true, key: '', description: 'Nom saisi librement' },
      { name: 'contratId', type: 'Ref<Contrat>', required: true, key: 'FK', description: 'Contrat associé' },
      { name: 'puitsId', type: 'Ref<Puits>', required: true, key: 'FK', description: 'Puits associé' },
      { name: 'odsDateDebut', type: 'Date', required: true, key: '', description: 'Date ODS obligatoire' },
      { name: 'statut', type: 'Enum(Planifié|EnCours|Terminé|Suspendu)', required: true, key: '', description: 'Statut du projet' },
    ],
    relations: [
      { target: 'Contrat', cardinality: '*..1', label: 'appartient à' },
      { target: 'Puits', cardinality: '1..1', label: 'concerne' },
      { target: 'Phase', cardinality: '1..*', label: 'composé de' },
      { target: 'RapportJournalier', cardinality: '1..*', label: 'suivi par' },
    ],
  },
  {
    name: 'Appareil',
    category: 'Référentiels',
    description: 'Appareil de forage (rig) affectable à un projet.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'code', type: 'String(40)', required: true, key: 'UQ', description: 'Code appareil' },
      { name: 'type', type: 'String(60)', required: true, key: '', description: 'Type / capacité' },
      { name: 'statut', type: 'Enum(Disponible|Affecté|Maintenance)', required: true, key: '', description: 'Disponibilité' },
    ],
    relations: [{ target: 'Projet', cardinality: '*..*', label: 'affecté à' }],
  },
  {
    name: 'Phase',
    category: 'Référentiels',
    description: 'Phase de forage de niveau 1.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'code', type: 'String(20)', required: true, key: 'UQ', description: 'Code phase' },
      { name: 'libelle', type: 'String(100)', required: true, key: '', description: 'Nom de la phase' },
      { name: 'dureeDefautJours', type: 'Integer', required: true, key: '', description: 'Durée estimée en jours' },
    ],
    relations: [{ target: 'Projet', cardinality: '*..1', label: 'planifiée dans' }],
  },
  {
    name: 'RapportJournalier',
    category: 'Opérations',
    description: 'Rapport journalier saisi sur chantier et validé par le Super Intendant.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'projetId', type: 'Ref<Projet>', required: true, key: 'FK', description: 'Projet concerné' },
      { name: 'dateRj', type: 'Date', required: true, key: '', description: 'Date d’exploitation' },
      { name: 'statut', type: 'Enum(Brouillon|Soumis|Validé)', required: true, key: '', description: 'Circuit de validation' },
      { name: 'metrageFore', type: 'Decimal(8,2)', required: true, key: '', description: 'Avancement métrage du jour' },
    ],
    relations: [
      { target: 'Projet', cardinality: '*..1', label: 'rattachement' },
      { target: 'NPT', cardinality: '1..*', label: 'déclare' },
      { target: 'Attachement', cardinality: '*..1', label: 'consolidé dans' },
    ],
  },
  {
    name: 'NPT',
    category: 'Référentiels',
    description: 'Temps non productif (liste plate dans v0.1).',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'code', type: 'String(30)', required: true, key: 'UQ', description: 'Code arrêt NPT' },
      { name: 'libelle', type: 'String(120)', required: true, key: '', description: 'Description de la cause' },
      { name: 'entiteResponsable', type: 'String(80)', required: true, key: '', description: 'Entité imputée' },
    ],
    relations: [{ target: 'RapportJournalier', cardinality: '*..*', label: 'imputé sur' }],
  },
  {
    name: 'Attachement',
    category: 'Facturation',
    description: 'Consolidation tarifaire mensuelle ou finale basée sur les RJ validés.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'projetId', type: 'Ref<Projet>', required: true, key: 'FK', description: 'Projet concerné' },
      { name: 'periodeDebut', type: 'Date', required: true, key: '', description: 'Début période' },
      { name: 'periodeFin', type: 'Date', required: true, key: '', description: 'Fin période' },
      { name: 'statut', type: 'Enum(Brouillon|Revu|Émis|Annulé)', required: true, key: '', description: 'Cycle de vie' },
      { name: 'montantTotalDA', type: 'Decimal(14,2)', required: true, key: '', description: 'Masqué au Chef de Chantier' },
    ],
    relations: [{ target: 'Projet', cardinality: '*..1', label: 'facture' }],
  },
];

// ---- COMMIT 1: v0.1.0 ----
fs.mkdirSync(path.join(REPO_DIR, '.agents'), { recursive: true });
fs.writeFileSync(
  path.join(REPO_DIR, '.agents', 'skills.json'),
  JSON.stringify({ entries: [{ path: '../../skills' }] }, null, 2) + '\n',
  'utf8'
);
fs.writeFileSync(
  path.join(REPO_DIR, 'AGENTS.md'),
  `# Spec Studio Project Agent Instructions\n\nThis project's authoring, grammar, entity modeling, consistency audit, and Git release skills live in the parent Spec Studio skills folder:\n- Path: \`../../skills\` (auto-registered in \`.agents/skills.json\`)\n\nAlways follow:\n- \`spec-writing-standard\` (short action-verb title + EARS description + RG rules + Given/When/Then criteria)\n- \`spec-author\` (single status tag lifecycle in \`specs/*.yaml\`)\n- \`entity-studio\` (structural entities in \`entities/*.yaml\`)\n- \`spec-check\` (audit contradictions, gaps & entity mismatches and save to \`.checks/<project>.json\`)\n- \`spec-git-release\` (Git-native versioning)\n`,
  'utf8'
);

writeYaml('project.yaml', {
  name: 'Forage (SGPF)',
  description: 'ENAGEO — Système de Gestion de la Production Forage (DFH Forage)',
  modules,
  actors,
  glossary: [
    { term: 'SGPF', definition: 'Système de Gestion de la Production Forage (ENAGEO · DFH Forage).' },
    { term: 'ODS', definition: 'Ordre de Service fixant la date de démarrage et la durée contractuelle d’un projet.' },
    { term: 'RJ', definition: 'Rapport Journalier de forage saisi chaque jour sur chantier.' },
    { term: 'NPT', definition: 'Non-Productive Time — temps d’arrêt ou incident non productif sur chantier.' },
    { term: 'Services facturables', definition: 'Section du RJ recensant les prestations contractuelles réalisées.' },
    { term: 'Opérations non facturables', definition: 'Travaux techniques réalisés sur chantier sans facturation directe.' },
    { term: 'Programme', definition: 'Couche intermédiaire issue de Facturation regroupant contrats et prestations.' },
  ],
});

for (const e of entitiesV1) {
  writeYaml(`entities/${e.name}.yaml`, e);
}

for (const r of rawRows.filter((x) => x.protoStatus !== 'Nouveau')) {
  const ov = preMeetingOverrides[r.id];
  const title = ov ? ov.title : r.title;
  const description = ov ? ov.description : r.title;
  writeYaml(`specs/${r.id}.yaml`, {
    id: r.id,
    moduleId: r.moduleId,
    subModule: r.subModule,
    title,
    description,
    status: 'New',
    businessRules: [],
    acceptanceCriteria: [],
    entities: inferEntities(r.subModule, title).filter((e) => e !== 'Client' && e !== 'SousPhase'),
    dependencies: [],
    notes: ov ? 'Version prototype initiale (avant revue 18/12/2026)' : r.comment,
  });
}

git(['add', '-A']);
git(['commit', '-m', 'Prototype initial SGPF (avant revue métier)']);
git(['tag', '-a', 'v0.1.0', '-m', 'Baseline Prototype initial']);

// ---- COMMIT 2: v0.2.0 ----
writeYaml('project.yaml', {
  name: 'Forage (SGPF)',
  description: 'ENAGEO — Système de Gestion de la Production Forage (DFH Forage)',
  modules,
  actors,
  glossary: [
    { term: 'SGPF', definition: 'Système de Gestion de la Production Forage (ENAGEO · DFH Forage).' },
    { term: 'ODS', definition: 'Ordre de Service fixant la fenêtre contractuelle. Différable après le démarrage du projet (PRJ-06).' },
    { term: 'RJ', definition: 'Rapport Journalier de forage saisi chaque jour sur chantier, rattaché aux phases et sous-phases.' },
    { term: 'NPT', definition: 'Non-Productive Time — structuré en Nature > Entité > NPT, pouvant être facturable et/ou impacter la durée projet.' },
    { term: 'Rapport quotidien', previousTerm: 'Services facturables', definition: 'Section principale du RJ regroupant services et opérations techniques par sous-phase.' },
    { term: 'Opérations techniques', previousTerm: 'Opérations non facturables', definition: 'Travaux techniques avec paramètres dynamiques rattachés à la sous-phase.' },
    { term: 'MLSE-113', definition: 'Format normalisé de la fiche technique finale de puits générée à partir des données réelles consolidées.' },
  ],
});

const entitiesV2 = [
  {
    name: 'Client',
    category: 'Référentiels',
    description: 'Client donneur d’ordre créé dans le référentiel DFH pour les contrats et le nommage projet.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'code', type: 'String(20)', required: true, key: 'UQ', description: 'Code court utilisé dans <Année>_<Client>_<Puits>' },
      { name: 'raisonSociale', type: 'String(150)', required: true, key: '', description: 'Nom complet du client' },
      { name: 'actif', type: 'Boolean', required: true, key: '', description: 'Statut actif / archivé' },
    ],
    relations: [{ target: 'Contrat', cardinality: '1..*', label: 'signe' }],
  },
  {
    name: 'Contrat',
    category: 'Référentiels',
    description: 'Contrat créé directement côté DFH Forage avec services, dates prévisionnelles et NPT applicables.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'reference', type: 'String(50)', required: true, key: 'UQ', description: 'Numéro de contrat' },
      { name: 'clientId', type: 'Ref<Client>', required: true, key: 'FK', description: 'Client issu du référentiel Clients' },
      { name: 'dateDebutPrev', type: 'Date', required: true, key: '', description: 'Reprise automatiquement sur les projets' },
      { name: 'dateFinPrev', type: 'Date', required: true, key: '', description: 'Date de fin prévisionnelle' },
      { name: 'modeFacturation', type: 'Enum(Forfait|Bordereau|Mixte)', required: true, key: '', description: 'Régime tarifaire' },
      { name: 'nptApplicables', type: 'Ref<NPT>[]', required: false, key: '', description: 'Liste des NPT autorisés sur ce contrat' },
    ],
    relations: [
      { target: 'Client', cardinality: '*..1', label: 'conclu avec' },
      { target: 'Puits', cardinality: '1..*', label: 'couvre' },
      { target: 'Projet', cardinality: '1..*', label: 'déclenche' },
    ],
  },
  {
    name: 'Puits',
    category: 'Référentiels',
    description: 'Puits géologique rattaché à un contrat, enrichi (région, wilaya) avec fiche lithologique directe.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'nom', type: 'String(80)', required: true, key: 'UQ', description: 'Désignation du puits' },
      { name: 'contratId', type: 'Ref<Contrat>', required: false, key: 'FK', description: 'Contrat de rattachement (filtre création projet)' },
      { name: 'region', type: 'String(60)', required: true, key: '', description: 'Région opérationnelle' },
      { name: 'wilaya', type: 'String(60)', required: true, key: '', description: 'Wilaya administrative' },
      { name: 'bassin', type: 'String(60)', required: true, key: '', description: 'Bassin géologique' },
      { name: 'latitude', type: 'Decimal(9,6)', required: false, key: '', description: 'Latitude GPS' },
      { name: 'longitude', type: 'Decimal(9,6)', required: false, key: '', description: 'Longitude GPS' },
      { name: 'profondeurCible', type: 'Number(m)', required: true, key: '', description: 'Profondeur cible en mètres' },
    ],
    relations: [
      { target: 'Contrat', cardinality: '*..1', label: 'rattaché à' },
      { target: 'Projet', cardinality: '1..0..1', label: 'foré par' },
    ],
  },
  {
    name: 'Projet',
    category: 'Opérations',
    description: 'Projet de forage avec nommage standardisé, typologie métier et ODS différable.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'nom', type: 'String(120)', required: true, key: 'UQ', description: 'Format <Année>_<Client>_<Nom du puits>' },
      { name: 'contratId', type: 'Ref<Contrat>', required: true, key: 'FK', description: 'Contrat DFH' },
      { name: 'puitsId', type: 'Ref<Puits>', required: true, key: 'FK', description: 'Puits libre lié automatiquement' },
      { name: 'typeProjet', type: 'Enum(PuitsEau1P|PuitsEau2P|PuitsMasse|Reprise)', required: true, key: '', description: 'Typologie projet DFH' },
      { name: 'repriseOptions', type: 'String[]', required: false, key: '', description: 'Multi-sélection si type = Reprise' },
      { name: 'datePrevisionnelle', type: 'Date', required: true, key: '', description: 'Reprise depuis Contrat' },
      { name: 'odsDateDebut', type: 'Date', required: false, key: '', description: 'Optionnel au démarrage (ODS différable)' },
      { name: 'statut', type: 'Enum(Planifié|EnCours|Terminé|Suspendu)', required: true, key: '', description: 'Statut opérationnel' },
    ],
    relations: [
      { target: 'Contrat', cardinality: '*..1', label: 'appartient à' },
      { target: 'Puits', cardinality: '1..1', label: 'concerne' },
      { target: 'Phase', cardinality: '1..*', label: 'composé de' },
      { target: 'RapportJournalier', cardinality: '1..*', label: 'suivi par' },
    ],
  },
  {
    name: 'Appareil',
    category: 'Référentiels',
    description: 'Appareil de forage avec suivi du lieu actuel, projet affecté et historique des déplacements.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'code', type: 'String(40)', required: true, key: 'UQ', description: 'Code appareil' },
      { name: 'type', type: 'String(60)', required: true, key: '', description: 'Type / capacité' },
      { name: 'statut', type: 'Enum(Disponible|Affecté|Maintenance)', required: true, key: '', description: 'Disponibilité' },
      { name: 'lieuActuel', type: 'String(100)', required: true, key: '', description: 'Localisation courante (site ou base)' },
      { name: 'projetActuelId', type: 'Ref<Projet>', required: false, key: 'FK', description: 'Projet en cours si affecté' },
    ],
    relations: [{ target: 'Projet', cardinality: '*..*', label: 'affecté à' }],
  },
  {
    name: 'Phase',
    category: 'Référentiels',
    description: 'Phase de forage ordonnée logiquement et décomposée en sous-phases.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'code', type: 'String(20)', required: true, key: 'UQ', description: 'Code phase' },
      { name: 'libelle', type: 'String(100)', required: true, key: '', description: 'Nom de la phase' },
      { name: 'ordreLogique', type: 'Integer', required: true, key: '', description: 'Ordre d’affichage métier (PRJ-09)' },
      { name: 'dureeDefautJours', type: 'Integer', required: true, key: '', description: 'Durée estimée par défaut' },
    ],
    relations: [
      { target: 'SousPhase', cardinality: '1..*', label: 'contient' },
      { target: 'Projet', cardinality: '*..1', label: 'planifiée dans' },
    ],
  },
  {
    name: 'SousPhase',
    category: 'Référentiels',
    description: 'Subdivision d’une phase permettant le rattachement fin des services et opérations techniques dans le RJ.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'phaseId', type: 'Ref<Phase>', required: true, key: 'FK', description: 'Phase parente' },
      { name: 'code', type: 'String(20)', required: true, key: 'UQ', description: 'Code sous-phase' },
      { name: 'libelle', type: 'String(100)', required: true, key: '', description: 'Intitulé sous-phase' },
      { name: 'ordre', type: 'Integer', required: true, key: '', description: 'Ordre dans la phase' },
    ],
    relations: [{ target: 'Phase', cardinality: '*..1', label: 'appartient à' }],
  },
  {
    name: 'RapportJournalier',
    category: 'Opérations',
    description: 'Rapport journalier chantier : Rapport quotidien (services + opérations techniques par sous-phase), lithologie et NPT.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'projetId', type: 'Ref<Projet>', required: true, key: 'FK', description: 'Projet concerné' },
      { name: 'dateRj', type: 'Date', required: true, key: '', description: 'Date d’exploitation (autorisée sans ODS)' },
      { name: 'statut', type: 'Enum(Brouillon|Soumis|Validé)', required: true, key: '', description: 'Validation Super Intendant' },
      { name: 'metrageFore', type: 'Decimal(8,2)', required: true, key: '', description: 'Avancement métrage du jour' },
      { name: 'motifDeverrouillage', type: 'String(250)', required: false, key: '', description: 'Obligatoire et audité si déverrouillé' },
    ],
    relations: [
      { target: 'Projet', cardinality: '*..1', label: 'rattachement' },
      { target: 'SousPhase', cardinality: '*..*', label: 'imputé par' },
      { target: 'NPT', cardinality: '1..*', label: 'déclare' },
      { target: 'Attachement', cardinality: '*..1', label: 'consolidé dans' },
    ],
  },
  {
    name: 'NPT',
    category: 'Référentiels',
    description: 'Temps non productif hiérarchisé (Nature > Entité > NPT) avec options facturable & impact durée.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'nature', type: 'String(60)', required: true, key: '', description: 'Niveau 1 : Nature NPT' },
      { name: 'entiteResponsable', type: 'String(80)', required: true, key: '', description: 'Niveau 2 : Entité imputée' },
      { name: 'code', type: 'String(30)', required: true, key: 'UQ', description: 'Niveau 3 : Code cause NPT' },
      { name: 'libelle', type: 'String(120)', required: true, key: '', description: 'Libellé de la cause' },
      { name: 'facturable', type: 'Boolean', required: true, key: '', description: 'Marqueur NPT facturable (RJ-09)' },
      { name: 'impactDureeProjet', type: 'Boolean', required: true, key: '', description: 'Étend la date fin effective (RJ-10)' },
    ],
    relations: [
      { target: 'Contrat', cardinality: '*..*', label: 'autorisé sur' },
      { target: 'RapportJournalier', cardinality: '*..*', label: 'imputé sur' },
    ],
  },
  {
    name: 'Attachement',
    category: 'Facturation',
    description: 'Consolidation tarifaire mensuelle ou finale sur RJ validés incluant les NPT facturables.',
    fields: [
      { name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant technique' },
      { name: 'projetId', type: 'Ref<Projet>', required: true, key: 'FK', description: 'Projet concerné' },
      { name: 'periodeDebut', type: 'Date', required: true, key: '', description: 'Début période' },
      { name: 'periodeFin', type: 'Date', required: true, key: '', description: 'Fin période' },
      { name: 'statut', type: 'Enum(Brouillon|Revu|Émis|Annulé)', required: true, key: '', description: 'Cycle de vie' },
      { name: 'montantNptFacturableDA', type: 'Decimal(14,2)', required: false, key: '', description: 'Coût NPT facturables (ATT-06)' },
      { name: 'montantTotalDA', type: 'Decimal(14,2)', required: true, key: '', description: 'Masqué au Chef de Chantier' },
    ],
    relations: [{ target: 'Projet', cardinality: '*..1', label: 'facture' }],
  },
];

for (const e of entitiesV2) {
  writeYaml(`entities/${e.name}.yaml`, e);
}

const enrichments = {
  'REF-01': {
    businessRules: [
      'RG-REF-01 : Un client doit exister dans le référentiel avant sélection dans un contrat.',
      'RG-REF-02 : Le code client alimente la convention de nommage projet (<Année>_<Client>_<Puits>).',
    ],
    acceptanceCriteria: [
      'Étant donné un utilisateur DFH, lorsqu’il accède à Référentiels > Clients, il peut créer, modifier et archiver un client.',
    ],
  },
  'REF-02': {
    businessRules: [
      'RG-REF-03 : La création et la maintenance des contrats sont pilotées directement côté DFH Forage.',
    ],
    acceptanceCriteria: [
      'Un utilisateur DFH peut créer un contrat complet dans SGPF sans import préalable depuis Facturation.',
    ],
  },
  'PRJ-01': {
    businessRules: [
      'RG-PRJ-01 : Seuls les puits rattachés au contrat sélectionné ET non encore affectés à un projet sont proposés.',
      'RG-PRJ-02 : À la création du projet, le puits sélectionné lui est automatiquement rattaché.',
    ],
    acceptanceCriteria: [
      'Étant donné un contrat C1 ayant 3 puits dont 1 déjà affecté, seuls 2 puits s’affichent dans le sélecteur.',
    ],
  },
  'PRJ-02': {
    businessRules: [
      'RG-PRJ-03 : Format standardisé obligatoire : <Année>_<Client>_<Nom du puits>.',
    ],
    acceptanceCriteria: [
      'Dès la sélection du contrat et du puits, le nom du projet est pré-rempli selon la convention.',
    ],
  },
  'PRJ-06': {
    businessRules: [
      'RG-PRJ-06 : La création et le démarrage d’un projet ne sont plus bloqués par l’absence d’ODS.',
    ],
    acceptanceCriteria: [
      'Un projet actif sans ODS accepte la création et la validation de Rapports Journaliers.',
    ],
  },
  'PRJ-16': {
    businessRules: [
      'RG-PRJ-16 : Les étages consécutifs de même nature sont fusionnés visuellement avec leurs commentaires/travaux.',
      'RG-PRJ-17 : Mise en page normalisée 3 colonnes : étage coloré à gauche, désignation au centre, travaux à droite.',
    ],
  },
  'RJ-09': {
    businessRules: [
      'RG-RJ-09 : Chaque ligne NPT du RJ comporte un indicateur booléen « Facturable ».',
    ],
  },
  'RJ-10': {
    businessRules: [
      'RG-RJ-10 : Un NPT marqué « Impact durée » étend la date fin effective et ajuste le retard net (DSH-03).',
    ],
  },
};

// Map to the single lifecycle status (New -> Validated -> Implemented -> Tested -> Released, or Under Review when changed)
for (const r of rawRows) {
  const deps = [...`${r.title} ${r.comment}`.matchAll(/\b((?:REF|PRJ|RJ|ATT|DSH|TRV)-\d{2})\b/g)]
    .map((x) => x[1])
    .filter((d) => d !== r.id);

  let status = 'New';
  if (r.bizStatus === 'Validé') {
    status = 'Validated';
  } else if (r.protoStatus === 'À modifier' || r.protoStatus === 'À abstraire / retirer') {
    status = 'Under Review';
  } else {
    status = 'New';
  }

  const extra = enrichments[r.id] || {};

  writeYaml(`specs/${r.id}.yaml`, {
    id: r.id,
    moduleId: r.moduleId,
    subModule: r.subModule,
    title: r.title,
    description: r.title,
    status,
    businessRules: extra.businessRules || [],
    acceptanceCriteria: extra.acceptanceCriteria || [],
    entities: inferEntities(r.subModule, `${r.title} ${r.comment}`),
    dependencies: [...new Set(deps)],
    notes: r.comment,
  });
}

git(['add', '-A']);
git(['commit', '-m', 'Retours réunion revue prototype 18/12/2026 (CR-2026-12-18)']);
git(['tag', '-a', 'v0.2.0', '-m', 'Post-réunion 18/12/2026']);

console.log(`Seeded Git repo at ${REPO_DIR} with v0.1.0 (59 specs, ${entitiesV1.length} entities) and v0.2.0 (75 specs, ${entitiesV2.length} entities).`);
