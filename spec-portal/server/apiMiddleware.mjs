import fs from 'node:fs';
import path from 'node:path';
import { execFile } from 'node:child_process';
import { promisify } from 'node:util';
import { fileURLToPath } from 'node:url';
import yaml from 'js-yaml';

const execFileAsync = promisify(execFile);
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const PORTAL_ROOT = path.resolve(__dirname, '..');
const PROJECTS_DIR = path.join(PORTAL_ROOT, 'projects');
const SKILLS_DIR = path.join(PORTAL_ROOT, 'skills');
const CHECKS_DIR = path.join(PORTAL_ROOT, '.checks');
const REGISTRY_FILE = path.join(PORTAL_ROOT, 'projects.json');

fs.mkdirSync(PROJECTS_DIR, { recursive: true });
fs.mkdirSync(CHECKS_DIR, { recursive: true });

function checkFilePath(projectId) {
  return path.join(CHECKS_DIR, `${safeFilename(projectId)}.json`);
}

function loadCheckReport(projectId) {
  const file = checkFilePath(projectId);
  if (!fs.existsSync(file)) return null;
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'));
  } catch {
    return null;
  }
}

function saveCheckReport(projectId, report) {
  fs.mkdirSync(CHECKS_DIR, { recursive: true });
  fs.writeFileSync(checkFilePath(projectId), JSON.stringify(report, null, 2), 'utf8');
}

function clearCheckReport(projectId) {
  const file = checkFilePath(projectId);
  if (fs.existsSync(file)) fs.unlinkSync(file);
}

function ensureProjectSkillsLink(repoPath) {
  const agentsDir = path.join(repoPath, '.agents');
  fs.mkdirSync(agentsDir, { recursive: true });
  let relPath = path.relative(repoPath, SKILLS_DIR).replace(/\\/g, '/');
  if (!relPath || relPath.startsWith('/')) {
    relPath = SKILLS_DIR.replace(/\\/g, '/');
  }
  const skillsConfig = {
    entries: [{ path: relPath }],
  };
  fs.writeFileSync(
    path.join(agentsDir, 'skills.json'),
    JSON.stringify(skillsConfig, null, 2) + '\n',
    'utf8'
  );
  const agentsMdPath = path.join(repoPath, 'AGENTS.md');
  if (!fs.existsSync(agentsMdPath)) {
    const md = `# Spec Studio Project Agent Instructions\n\nThis project's authoring, grammar, entity modeling, consistency audit, report export, and Git release skills live in the parent Spec Studio skills folder:\n- Path: \`${relPath}\` (auto-registered in \`.agents/skills.json\`)\n\nAlways follow:\n- \`spec-writing-standard\` (short action-verb title + EARS description + RG rules + Given/When/Then criteria)\n- \`spec-author\` (single status tag lifecycle in \`specs/*.yaml\`)\n- \`entity-studio\` (structural entities in \`entities/*.yaml\`)\n- \`spec-check\` (audit contradictions, gaps & entity mismatches and save to \`.checks/<project>.json\`)\n- \`spec-check-export\` (export saved check findings to a structured Cause & Suggestion Markdown report)\n- \`spec-git-release\` (Git-native versioning)\n`;
    fs.writeFileSync(agentsMdPath, md, 'utf8');
  }
}

async function runGit(cwd, args) {
  const { stdout, stderr } = await execFileAsync('git', args, {
    cwd,
    maxBuffer: 20 * 1024 * 1024,
    windowsHide: true,
  });
  return { stdout: stdout.trimEnd(), stderr: stderr.trimEnd() };
}

function safeSlug(name) {
  return String(name || '')
    .toLowerCase()
    .replace(/[^a-z0-9-_]+/g, '-')
    .replace(/^-+|-+$/g, '') || 'project';
}

function safeFilename(id) {
  const cleaned = String(id || '').replace(/[^a-zA-Z0-9._-]/g, '');
  if (!cleaned || cleaned.includes('..')) {
    throw new Error(`Invalid identifier: ${id}`);
  }
  return cleaned;
}

function loadRegistry() {
  let entries = [];
  if (fs.existsSync(REGISTRY_FILE)) {
    try {
      entries = JSON.parse(fs.readFileSync(REGISTRY_FILE, 'utf8'));
    } catch {
      entries = [];
    }
  }
  // Auto-discover default forage repo if present
  const forageDir = path.join(PROJECTS_DIR, 'forage');
  if (fs.existsSync(path.join(forageDir, 'project.yaml')) && !entries.some((e) => e.id === 'forage')) {
    entries.unshift({
      id: 'forage',
      name: 'Forage (SGPF)',
      description: 'ENAGEO — Système de Gestion de la Production Forage (DFH)',
      path: forageDir,
    });
    saveRegistry(entries);
  }
  return entries.filter((e) => fs.existsSync(e.path));
}

function saveRegistry(entries) {
  fs.writeFileSync(REGISTRY_FILE, JSON.stringify(entries, null, 2), 'utf8');
}

function getProjectOrThrow(projectId) {
  const entries = loadRegistry();
  const proj = entries.find((e) => e.id === projectId);
  if (!proj) {
    const err = new Error(`Projet introuvable: ${projectId}`);
    err.statusCode = 404;
    throw err;
  }
  return proj;
}

function dumpYaml(obj) {
  return yaml.dump(obj, {
    lineWidth: 120,
    noRefs: true,
    quotingType: '"',
    forceQuotes: false,
  });
}

async function readSnapshotFromDisk(repoPath) {
  const metaPath = path.join(repoPath, 'project.yaml');
  const meta = fs.existsSync(metaPath)
    ? yaml.load(fs.readFileSync(metaPath, 'utf8')) || {}
    : { name: path.basename(repoPath), description: '', modules: [], actors: [], glossary: [] };

  const specsDir = path.join(repoPath, 'specs');
  const specs = [];
  if (fs.existsSync(specsDir)) {
    for (const f of fs.readdirSync(specsDir).filter((x) => x.endsWith('.yaml') || x.endsWith('.yml')).sort()) {
      try {
        const raw = fs.readFileSync(path.join(specsDir, f), 'utf8');
        const parsed = yaml.load(raw);
        if (parsed && parsed.id) {
          specs.push({ ...parsed, _rawYaml: raw });
        }
      } catch (e) {
        console.error(`Failed to parse ${f}:`, e);
      }
    }
  }

  const entitiesDir = path.join(repoPath, 'entities');
  const entities = [];
  if (fs.existsSync(entitiesDir)) {
    for (const f of fs.readdirSync(entitiesDir).filter((x) => x.endsWith('.yaml') || x.endsWith('.yml')).sort()) {
      try {
        const raw = fs.readFileSync(path.join(entitiesDir, f), 'utf8');
        const parsed = yaml.load(raw);
        if (parsed && parsed.name) {
          entities.push({ ...parsed, _rawYaml: raw });
        }
      } catch (e) {
        console.error(`Failed to parse ${f}:`, e);
      }
    }
  }

  return {
    ref: 'WORKING',
    meta,
    specs,
    entities,
  };
}

async function readSnapshotFromGitRef(repoPath, ref) {
  // Validate ref exists
  await runGit(repoPath, ['rev-parse', '--verify', ref]);
  const { stdout: filesOut } = await runGit(repoPath, ['ls-tree', '-r', '--name-only', ref]);
  const files = filesOut ? filesOut.split(/\r?\n/).filter(Boolean) : [];

  let meta = { name: path.basename(repoPath), description: '', modules: [], actors: [], glossary: [] };
  if (files.includes('project.yaml')) {
    const { stdout } = await runGit(repoPath, ['show', `${ref}:project.yaml`]);
    meta = yaml.load(stdout) || meta;
  }

  const specs = [];
  const entities = [];

  for (const rel of files) {
    if (rel.startsWith('specs/') && (rel.endsWith('.yaml') || rel.endsWith('.yml'))) {
      const { stdout } = await runGit(repoPath, ['show', `${ref}:${rel}`]);
      const parsed = yaml.load(stdout);
      if (parsed && parsed.id) specs.push({ ...parsed, _rawYaml: stdout });
    } else if (rel.startsWith('entities/') && (rel.endsWith('.yaml') || rel.endsWith('.yml'))) {
      const { stdout } = await runGit(repoPath, ['show', `${ref}:${rel}`]);
      const parsed = yaml.load(stdout);
      if (parsed && parsed.name) entities.push({ ...parsed, _rawYaml: stdout });
    }
  }

  specs.sort((a, b) => a.id.localeCompare(b.id, undefined, { numeric: true }));
  entities.sort((a, b) => a.name.localeCompare(b.name));

  return { ref, meta, specs, entities };
}

async function getGitStatus(repoPath) {
  let isGitRepo = true;
  let branch = 'main';
  let remoteUrl = '';
  let changes = [];
  let headHash = '';
  let headMessage = '';

  try {
    const b = await runGit(repoPath, ['rev-parse', '--abbrev-ref', 'HEAD']);
    branch = b.stdout || 'main';
  } catch {
    isGitRepo = false;
  }

  if (!isGitRepo) {
    return { isGitRepo: false, branch: '', remoteUrl: '', changes: [], headHash: '', headMessage: '' };
  }

  try {
    const r = await runGit(repoPath, ['remote', 'get-url', 'origin']);
    remoteUrl = r.stdout || '';
  } catch {
    remoteUrl = '';
  }

  try {
    const h = await runGit(repoPath, ['log', '-1', '--format=%h|||%s']);
    const [hash, msg] = h.stdout.split('|||');
    headHash = hash || '';
    headMessage = msg || '';
  } catch {
    // No commits yet
  }

  try {
    const st = await runGit(repoPath, ['status', '--porcelain']);
    if (st.stdout) {
      changes = st.stdout.split(/\r?\n/).filter(Boolean).map((line) => {
        const code = line.slice(0, 2).trim() || 'M';
        const filePath = line.slice(3).trim().replace(/^"|"$/g, '');
        return { code, path: filePath };
      });
    }
  } catch {
    changes = [];
  }

  return { isGitRepo, branch, remoteUrl, changes, headHash, headMessage };
}

async function getGitRefs(repoPath) {
  const refs = [];
  // Build tag map: commitHash -> [tagNames]
  const tagMap = new Map();
  try {
    const { stdout: tagOut } = await runGit(repoPath, [
      'for-each-ref',
      '--format=%(objectname:short)|||%(refname:short)|||%(*objectname:short)',
      'refs/tags',
    ]);
    for (const line of tagOut.split(/\r?\n/).filter(Boolean)) {
      const [obj, tagName, deref] = line.split('|||');
      const target = deref || obj;
      const arr = tagMap.get(target) || [];
      arr.push(tagName);
      tagMap.set(target, arr);
    }
  } catch {
    // no tags
  }

  try {
    const { stdout: logOut } = await runGit(repoPath, [
      'log',
      '-n',
      '50',
      '--format=%H|||%h|||%ai|||%an|||%s',
    ]);
    for (const line of logOut.split(/\r?\n/).filter(Boolean)) {
      const [hash, shortHash, date, author, message] = line.split('|||');
      refs.push({
        ref: hash,
        shortHash,
        date: date.slice(0, 16),
        author,
        message,
        tags: tagMap.get(shortHash) || [],
      });
    }
  } catch {
    // empty history
  }

  return refs;
}

async function readJsonBody(req) {
  const chunks = [];
  for await (const chunk of req) {
    chunks.push(chunk);
  }
  const raw = Buffer.concat(chunks).toString('utf8');
  return raw ? JSON.parse(raw) : {};
}

function sendJson(res, statusCode, payload) {
  res.statusCode = statusCode;
  res.setHeader('Content-Type', 'application/json; charset=utf-8');
  res.end(JSON.stringify(payload));
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function callGeminiWithRetry({ apiKey, model, systemPrompt, userContent }) {
  const primary = model || 'gemini-2.5-flash';
  const fallbacks = ['gemini-2.5-flash-lite', 'gemini-2.5-flash'].filter((m) => m !== primary);
  const candidates = [primary, ...fallbacks];
  let primaryErr = '';

  for (let cIdx = 0; cIdx < candidates.length; cIdx++) {
    const mdl = candidates[cIdx];
    const delays = cIdx === 0 ? [1500, 3000, 5000] : [1500];
    for (let attempt = 0; attempt <= delays.length; attempt++) {
      const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(mdl)}:generateContent?key=${encodeURIComponent(apiKey)}`;
      const resp = await fetch(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: systemPrompt }] },
          contents: [{ role: 'user', parts: [{ text: userContent }] }],
          generationConfig: { responseMimeType: 'application/json' },
        }),
      });
      if (resp.ok) {
        const data = await resp.json();
        return data?.candidates?.[0]?.content?.parts?.[0]?.text || '{}';
      }
      const errTxt = await resp.text();
      const errStr = `Gemini API (${resp.status} · ${mdl}): ${errTxt.slice(0, 240)}`;
      if (cIdx === 0) primaryErr = errStr;

      const transient = resp.status === 503 || resp.status === 429 || resp.status === 500;
      if (!transient) {
        // If a fallback model isn't found (404), skip it quietly; if primary fails with non-transient, throw immediately
        if (cIdx > 0 && resp.status === 404) break;
        throw new Error(errStr);
      }
      if (attempt < delays.length) {
        await sleep(delays[attempt]);
      }
    }
  }
  throw new Error(
    `Le modèle Gemini est temporairement surchargé (503) malgré les tentatives automatiques. Réessayez dans quelques secondes ou cliquez sur « Charger les modèles » dans ⚙ IA pour choisir un autre modèle. (${primaryErr})`
  );
}

async function listAiModels({ provider, apiKey, baseUrl }) {
  if (provider === 'gemini') {
    if (!apiKey) throw new Error('Clé API Gemini requise.');
    const url = `https://generativelanguage.googleapis.com/v1beta/models?key=${encodeURIComponent(apiKey)}`;
    const resp = await fetch(url);
    if (!resp.ok) {
      const t = await resp.text();
      throw new Error(`Gemini Models (${resp.status}): ${t.slice(0, 200)}`);
    }
    const data = await resp.json();
    const models = (data.models || [])
      .filter((m) => Array.isArray(m.supportedGenerationMethods) && m.supportedGenerationMethods.includes('generateContent'))
      .map((m) => String(m.name || '').replace(/^models\//, ''))
      .filter((n) => n && !n.includes('embedding') && !n.includes('tts') && !n.includes('image'))
      .sort();
    return { models };
  }
  const endpoint = (baseUrl || 'https://api.openai.com/v1').replace(/\/+$/, '') + '/models';
  const headers = {};
  if (apiKey) headers.Authorization = `Bearer ${apiKey}`;
  const resp = await fetch(endpoint, { headers });
  if (!resp.ok) {
    const t = await resp.text();
    throw new Error(`Models API (${resp.status}): ${t.slice(0, 200)}`);
  }
  const data = await resp.json();
  const models = (data.data || []).map((m) => m.id).filter(Boolean).sort();
  return { models };
}

async function callLlmJson({ provider, apiKey, model, baseUrl, systemPrompt, userContent }) {
  if (!apiKey && provider !== 'openai-compatible') {
    throw new Error('Veuillez configurer votre clé API dans les paramètres IA (icône ⚙ IA dans le rail gauche).');
  }

  let text = '';
  if (provider === 'gemini') {
    text = await callGeminiWithRetry({ apiKey, model, systemPrompt, userContent });
  } else {
    const endpoint = (baseUrl || 'https://api.openai.com/v1').replace(/\/+$/, '') + '/chat/completions';
    const headers = { 'Content-Type': 'application/json' };
    if (apiKey) headers.Authorization = `Bearer ${apiKey}`;
    const resp = await fetch(endpoint, {
      method: 'POST',
      headers,
      body: JSON.stringify({
        model: model || 'gpt-4o-mini',
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: userContent },
        ],
        response_format: { type: 'json_object' },
      }),
    });
    if (!resp.ok) {
      const errTxt = await resp.text();
      throw new Error(`OpenAI-compatible API (${resp.status}): ${errTxt.slice(0, 300)}`);
    }
    const data = await resp.json();
    text = data?.choices?.[0]?.message?.content || '{}';
  }

  const cleaned = text.replace(/^```json\s*/i, '').replace(/```$/i, '').trim();
  return JSON.parse(cleaned);
}

async function handleAiAssist(body) {
  const { provider, apiKey, model, baseUrl, mode, prompt, context } = body;

  const systemPrompt =
    mode === 'entity'
      ? `You are an expert software architect helping design domain entities in YAML for a specification studio.
Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "summary": "short explanation in French",
  "suggestedFields": [{ "name": "camelCase", "type": "String|Number|Date|Boolean|Enum|Ref<Entity>", "required": true, "key": "PK|FK|UQ|", "description": "..." }],
  "suggestedRelations": [{ "target": "EntityName", "cardinality": "1..*|1..1|*..1|*..*", "label": "..." }]
}`
      : `You are an expert product analyst and software architect helping write formal software specifications in French.
Strictly follow this writing grammar:
- title: short 4-9 word action phrase starting with an infinitive verb (e.g. "Filtrer et lier un puits par contrat").
- description: clear EARS syntax ("Lorsque <contexte>, le système doit <comportement>." or "Le système doit permettre à <acteur> de <action> afin de <objectif>.").
- businessRules: crisp laws prefixed with "RG-...".
- acceptanceCriteria: concrete "Étant donné..., lorsque..., alors..." pass/fail scenarios.
Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "summary": "short explanation in French",
  "title": "concise 4-9 word action title",
  "description": "formal EARS behavioral description",
  "businessRules": ["RG-..."],
  "acceptanceCriteria": ["Étant donné..., lorsque..., alors..."],
  "entities": ["EntityName"],
  "dependencies": ["SPEC-ID"]
}`;

  const userContent = `Project context:\n${JSON.stringify(context, null, 2)}\n\nUser request:\n${prompt}`;
  return callLlmJson({ provider, apiKey, model, baseUrl, systemPrompt, userContent });
}

async function handleAiChat(body) {
  const { provider, apiKey, model, baseUrl, messages, projectContext } = body;

  const systemPrompt = `You are the Spec Studio Global AI Copilot for the active software project.
You can:
1. Answer questions clearly in French about specs, entities, dependencies, statuses, and impact analysis.
2. Analyze pasted meeting notes or change requests and propose exact structured updates to specs or entities.

Single lifecycle status rule for specs:
- Normal progression: New -> Validated -> Implemented -> Tested -> Released
- Whenever an already Validated/Implemented/Tested/Released spec changes behavior, set status to "Under Review".

Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "reply": "Clear, helpful concise French response answering the user's question or summarizing the analyzed meeting notes.",
  "proposals": [
    {
      "action": "upsert_spec | upsert_entity",
      "label": "Short human label (e.g. 'Créer REF-20 — ...' or 'Mettre à jour PRJ-06 → Under Review' or 'Enrichir entité Puits')",
      "reason": "Why this change is proposed",
      "spec": { "id": "PRJ-01", "moduleId": "projets", "subModule": "...", "title": "...", "description": "...", "status": "New|Validated|Under Review|Implemented|Tested|Released", "businessRules": [], "acceptanceCriteria": [], "entities": [], "dependencies": [], "notes": "" },
      "entity": { "name": "Puits", "category": "Référentiels", "description": "...", "fields": [{ "name": "...", "type": "...", "required": true, "key": "", "description": "" }], "relations": [] }
    }
  ]
}
If the user is only asking a question (not asking to create/modify anything), return an empty "proposals": [] array.
Only include the relevant payload key per proposal (spec for upsert_spec, entity for upsert_entity).`;

  const historyText = (messages || [])
    .slice(-10)
    .map((m) => `${m.role.toUpperCase()}: ${m.content}`)
    .join('\n\n');

  const userContent = `Active Project Snapshot Summary:\n${JSON.stringify(projectContext, null, 2)}\n\nConversation:\n${historyText}`;
  return callLlmJson({ provider, apiKey, model, baseUrl, systemPrompt, userContent });
}

async function handleAiCheck(body) {
  const { provider, apiKey, model, baseUrl, projectContext } = body;

  const systemPrompt = `You are a rigorous QA & Software Architecture Auditor verifying a software specification repository (specs + structural entities).
Analyze ALL specs together with ALL entities to detect:
1. "contradiction" — Two specs contradict each other (e.g. conflicting workflows, terminology, or blocking rules).
2. "gap" — Missing crucial detail, formula, undefined rule, or missing acceptance criteria / missing dependency.
3. "entity_mismatch" — A spec references an entity or field that does not exist in entities/*.yaml or mismatches types/relations.
4. "clarity" — Ambiguous title/description not following clear action-verb / EARS behavioral phrasing.

Be thorough yet practical — avoid trivial nitpicks; focus on real contradictions, gaps, schema mismatches, and unclear specs.
Always reply ONLY with valid JSON (no markdown fences) matching:
{
  "summary": "Concise 2-3 sentence executive summary of the audit in French.",
  "findings": [
    {
      "id": "chk-01",
      "specId": "PRJ-01",
      "severity": "error | warning | info",
      "category": "contradiction | gap | entity_mismatch | clarity",
      "message": "Clear explanation of the problem in French",
      "suggestion": "Concrete fix recommendation in French",
      "relatedSpecIds": ["REF-09"]
    }
  ]
}`;

  const userContent = `Audit this complete project specification & entity model:\n${JSON.stringify(projectContext, null, 2)}`;
  const raw = await callLlmJson({ provider, apiKey, model, baseUrl, systemPrompt, userContent });
  const checkedAt = new Date().toISOString().slice(0, 16).replace('T', ' ');
  return {
    checkedAt,
    summary: raw.summary || 'Vérification terminée.',
    findings: Array.isArray(raw.findings) ? raw.findings : [],
  };
}

export function specStudioApiPlugin() {
  const attach = (middlewares) => {
    middlewares.use(async (req, res, next) => {
      if (!req.url || !req.url.startsWith('/api/')) {
        return next();
      }

      const urlObj = new URL(req.url, 'http://localhost');
      const pathname = urlObj.pathname;
      const method = req.method || 'GET';

      try {
        // 1. GET /api/projects
        if (method === 'GET' && pathname === '/api/projects') {
          const entries = loadRegistry();
          const enriched = await Promise.all(
            entries.map(async (p) => {
              const git = await getGitStatus(p.path);
              return { ...p, git };
            })
          );
          return sendJson(res, 200, { projects: enriched });
        }

        // 2. POST /api/projects (init | clone | attach)
        if (method === 'POST' && pathname === '/api/projects') {
          const body = await readJsonBody(req);
          const { name, description = '', mode = 'init', repoUrl = '', localPath = '' } = body;
          if (!name) return sendJson(res, 400, { error: 'Le nom du projet est requis.' });

          const id = safeSlug(name);
          const entries = loadRegistry();
          if (entries.some((e) => e.id === id)) {
            return sendJson(res, 409, { error: `Un projet avec l'identifiant "${id}" existe déjà.` });
          }

          let targetPath = path.join(PROJECTS_DIR, id);

          if (mode === 'clone') {
            if (!repoUrl) return sendJson(res, 400, { error: 'URL Git requise pour cloner.' });
            if (fs.existsSync(targetPath)) {
              return sendJson(res, 409, { error: `Le dossier ${targetPath} existe déjà.` });
            }
            await execFileAsync('git', ['clone', repoUrl, targetPath], { windowsHide: true });
          } else if (mode === 'attach') {
            if (!localPath || !fs.existsSync(localPath)) {
              return sendJson(res, 400, { error: 'Chemin local introuvable.' });
            }
            targetPath = path.resolve(localPath);
          } else {
            // init new git repo
            fs.mkdirSync(targetPath, { recursive: true });
            await runGit(targetPath, ['init']);
            if (repoUrl) {
              await runGit(targetPath, ['remote', 'add', 'origin', repoUrl]);
            }
          }

          // Ensure project structure & parent skills reference exist
          fs.mkdirSync(path.join(targetPath, 'specs'), { recursive: true });
          fs.mkdirSync(path.join(targetPath, 'entities'), { recursive: true });
          ensureProjectSkillsLink(targetPath);
          const metaFile = path.join(targetPath, 'project.yaml');
          if (!fs.existsSync(metaFile)) {
            const initialMeta = {
              name,
              description,
              modules: [
                { id: 'core', code: 'CORE', name: 'Fonctionnalités Principales', description: 'Module principal' },
              ],
              actors: [],
              glossary: [],
            };
            fs.writeFileSync(metaFile, dumpYaml(initialMeta), 'utf8');
            if (mode === 'init') {
              await runGit(targetPath, ['add', '-A']);
              try {
                await runGit(targetPath, ['commit', '-m', `Initialisation du projet ${name}`]);
                await runGit(targetPath, ['tag', '-a', 'v0.1.0', '-m', 'Initialisation']);
              } catch {
                // ignore if git user.name/email not configured globally
              }
            }
          }

          const newEntry = { id, name, description, path: targetPath };
          entries.push(newEntry);
          saveRegistry(entries);
          return sendJson(res, 201, { project: newEntry });
        }

        // 3. POST /api/ai/assist
        if (method === 'POST' && pathname === '/api/ai/assist') {
          const body = await readJsonBody(req);
          const result = await handleAiAssist(body);
          return sendJson(res, 200, { result });
        }

        // 4. POST /api/ai/chat (Global Workspace Copilot & Meeting Notes Ingest)
        if (method === 'POST' && pathname === '/api/ai/chat') {
          const body = await readJsonBody(req);
          const result = await handleAiChat(body);
          return sendJson(res, 200, result);
        }

        // 5. POST /api/ai/models (List live models from Gemini / OpenAI-compatible API)
        if (method === 'POST' && pathname === '/api/ai/models') {
          const body = await readJsonBody(req);
          const result = await listAiModels(body);
          return sendJson(res, 200, result);
        }

        // Project-scoped routes: /api/projects/:id/...
        const projMatch = pathname.match(/^\/api\/projects\/([^/]+)(\/.*)?$/);
        if (projMatch) {
          const projectId = decodeURIComponent(projMatch[1]);
          const subPath = projMatch[2] || '';

          if (method === 'DELETE' && !subPath) {
            const entries = loadRegistry().filter((e) => e.id !== projectId);
            saveRegistry(entries);
            return sendJson(res, 200, { ok: true });
          }

          const proj = getProjectOrThrow(projectId);

          if (method === 'GET' && subPath === '/watch') {
            res.writeHead(200, {
              'Content-Type': 'text/event-stream',
              'Cache-Control': 'no-cache',
              Connection: 'keep-alive',
            });
            res.write(`data: ${JSON.stringify({ type: 'connected' })}\n\n`);
            let debounceTimer = null;
            const watchers = [];
            const notify = () => {
              if (debounceTimer) clearTimeout(debounceTimer);
              debounceTimer = setTimeout(() => {
                try {
                  res.write(`data: ${JSON.stringify({ type: 'changed', ts: Date.now() })}\n\n`);
                } catch {
                  // client closed
                }
              }, 250);
            };
            for (const dir of [proj.path, path.join(proj.path, 'specs'), path.join(proj.path, 'entities'), CHECKS_DIR]) {
              if (fs.existsSync(dir)) {
                try {
                  const w = fs.watch(dir, (_evt, fname) => {
                    if (!fname || fname.endsWith('.yaml') || fname.endsWith('.yml') || fname.endsWith('.json')) {
                      notify();
                    }
                  });
                  watchers.push(w);
                } catch {
                  // ignore watch errors
                }
              }
            }
            req.on('close', () => {
              if (debounceTimer) clearTimeout(debounceTimer);
              for (const w of watchers) {
                try { w.close(); } catch { /* ignore */ }
              }
            });
            return;
          }

          if (method === 'GET' && subPath === '/git/status') {
            const status = await getGitStatus(proj.path);
            return sendJson(res, 200, status);
          }

          if (method === 'GET' && subPath === '/git/refs') {
            const refs = await getGitRefs(proj.path);
            return sendJson(res, 200, { refs });
          }

          if (method === 'POST' && subPath === '/git/pull') {
            const { stdout, stderr } = await runGit(proj.path, ['pull']);
            return sendJson(res, 200, { ok: true, output: stdout || stderr || 'Déjà à jour.' });
          }

          if (method === 'POST' && subPath === '/git/remote') {
            const { remoteUrl } = await readJsonBody(req);
            if (!remoteUrl) return sendJson(res, 400, { error: 'URL remote requise.' });
            try {
              await runGit(proj.path, ['remote', 'set-url', 'origin', remoteUrl]);
            } catch {
              await runGit(proj.path, ['remote', 'add', 'origin', remoteUrl]);
            }
            return sendJson(res, 200, { ok: true, remoteUrl });
          }

          if (method === 'POST' && subPath === '/git/commit') {
            const { message, tag, push } = await readJsonBody(req);
            if (!message || !message.trim()) {
              return sendJson(res, 400, { error: 'Un message de commit est requis.' });
            }
            await runGit(proj.path, ['add', '-A']);
            const st = await runGit(proj.path, ['status', '--porcelain']);
            let commitOut = 'Aucune modification à committer.';
            if (st.stdout) {
              const c = await runGit(proj.path, ['commit', '-m', message.trim()]);
              commitOut = c.stdout;
            }
            if (tag && tag.trim()) {
              await runGit(proj.path, ['tag', '-a', tag.trim(), '-m', message.trim()]);
            }
            let pushOut = '';
            if (push) {
              const p = await runGit(proj.path, ['push', '--follow-tags']);
              pushOut = p.stdout || p.stderr || 'Push effectué.';
            }
            return sendJson(res, 200, { ok: true, commitOut, pushOut });
          }

          if (method === 'GET' && subPath === '/snapshot') {
            const ref = urlObj.searchParams.get('ref') || 'WORKING';
            const snap =
              ref === 'WORKING'
                ? await readSnapshotFromDisk(proj.path)
                : await readSnapshotFromGitRef(proj.path, ref);
            return sendJson(res, 200, snap);
          }

          if (method === 'GET' && subPath === '/history') {
            const rel = urlObj.searchParams.get('path');
            if (!rel) return sendJson(res, 400, { error: 'path required' });
            try {
              const { stdout } = await runGit(proj.path, [
                'log',
                '-n',
                '20',
                '--format=%H|||%h|||%ai|||%an|||%s',
                '--',
                rel,
              ]);
              const commits = stdout
                ? stdout.split(/\r?\n/).filter(Boolean).map((l) => {
                    const [hash, shortHash, date, author, message] = l.split('|||');
                    return { ref: hash, shortHash, date: date.slice(0, 16), author, message };
                  })
                : [];
              return sendJson(res, 200, { commits });
            } catch {
              return sendJson(res, 200, { commits: [] });
            }
          }

          // PUT /api/projects/:id/specs/:specId
          const specMatch = subPath.match(/^\/specs\/([^/]+)$/);
          if (specMatch) {
            const specId = safeFilename(decodeURIComponent(specMatch[1]));
            const filePath = path.join(proj.path, 'specs', `${specId}.yaml`);
            if (method === 'PUT') {
              const body = await readJsonBody(req);
              const { _rawYaml, ...cleanSpec } = body;
              cleanSpec.id = specId;
              fs.mkdirSync(path.join(proj.path, 'specs'), { recursive: true });
              fs.writeFileSync(filePath, dumpYaml(cleanSpec), 'utf8');
              return sendJson(res, 200, { ok: true, spec: cleanSpec });
            }
            if (method === 'DELETE') {
              if (fs.existsSync(filePath)) fs.unlinkSync(filePath);
              return sendJson(res, 200, { ok: true });
            }
          }

          // PUT /api/projects/:id/entities/:entityName
          const entMatch = subPath.match(/^\/entities\/([^/]+)$/);
          if (entMatch) {
            const entName = safeFilename(decodeURIComponent(entMatch[1]));
            const filePath = path.join(proj.path, 'entities', `${entName}.yaml`);
            if (method === 'PUT') {
              const body = await readJsonBody(req);
              const { _rawYaml, ...cleanEnt } = body;
              cleanEnt.name = entName;
              fs.mkdirSync(path.join(proj.path, 'entities'), { recursive: true });
              fs.writeFileSync(filePath, dumpYaml(cleanEnt), 'utf8');
              return sendJson(res, 200, { ok: true, entity: cleanEnt });
            }
            if (method === 'DELETE') {
              if (fs.existsSync(filePath)) fs.unlinkSync(filePath);
              return sendJson(res, 200, { ok: true });
            }
          }

          // Check / Audit report persistence & AI run
          if (subPath === '/checks') {
            if (method === 'GET') {
              return sendJson(res, 200, { report: loadCheckReport(projectId) });
            }
            if (method === 'PUT') {
              const body = await readJsonBody(req);
              saveCheckReport(projectId, body.report);
              return sendJson(res, 200, { ok: true, report: body.report });
            }
            if (method === 'DELETE') {
              clearCheckReport(projectId);
              return sendJson(res, 200, { ok: true });
            }
          }

          if (method === 'POST' && subPath === '/checks/run') {
            const body = await readJsonBody(req);
            const snap = await readSnapshotFromDisk(proj.path);
            const projectContext = {
              project: snap.meta.name,
              description: snap.meta.description,
              glossary: snap.meta.glossary || [],
              entities: snap.entities.map(({ _rawYaml, ...e }) => e),
              specs: snap.specs.map(({ _rawYaml, ...s }) => s),
            };
            const report = await handleAiCheck({ ...body, projectContext });
            saveCheckReport(projectId, report);
            return sendJson(res, 200, { report });
          }

          // PUT /api/projects/:id/meta
          if (method === 'PUT' && subPath === '/meta') {
            const body = await readJsonBody(req);
            fs.writeFileSync(path.join(proj.path, 'project.yaml'), dumpYaml(body), 'utf8');
            if (body && (typeof body.name === 'string' || typeof body.description === 'string')) {
              const entries = loadRegistry();
              const idx = entries.findIndex((e) => e.id === projectId);
              if (idx !== -1) {
                if (typeof body.name === 'string' && body.name.trim()) {
                  entries[idx].name = body.name.trim();
                }
                if (typeof body.description === 'string') {
                  entries[idx].description = body.description;
                }
                saveRegistry(entries);
              }
            }
            return sendJson(res, 200, { ok: true });
          }
        }

        return sendJson(res, 404, { error: `Route API introuvable: ${method} ${pathname}` });
      } catch (err) {
        const status = err?.statusCode || 500;
        return sendJson(res, status, { error: err?.message || String(err) });
      }
    });
  };

  return {
    name: 'spec-studio-api',
    configureServer(server) {
      attach(server.middlewares);
    },
    configurePreviewServer(server) {
      attach(server.middlewares);
    },
  };
}
