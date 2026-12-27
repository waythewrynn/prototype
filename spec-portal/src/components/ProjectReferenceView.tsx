import { useMemo, useState } from 'react';
import {
  Layers,
  Users,
  BookOpen,
  Terminal,
  Plus,
  Edit3,
  Trash2,
  Save,
  X,
  ArrowUp,
  ArrowDown,
  Search,
  Check,
} from 'lucide-react';
import type {
  GlossaryEntry,
  ModuleDefinition,
  ProjectMeta,
  ProjectSnapshot,
  SpecActor,
} from '../types/spec';
import { api } from '../lib/apiClient';

type SubTab = 'modules' | 'actors' | 'glossary' | 'docs';

interface ProjectReferenceViewProps {
  projectId: string;
  snapshot: ProjectSnapshot;
  isReadOnly: boolean;
  onMetaChanged: (toastMessage?: string) => Promise<void>;
}

function slugifyId(input: string): string {
  return (
    input
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-+|-+$/g, '') || 'item'
  );
}

function suggestCode(name: string): string {
  const letters = name
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-zA-Z0-9\s]/g, '')
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (letters.length === 0) return 'MOD';
  if (letters.length === 1) return letters[0].slice(0, 3).toUpperCase();
  return letters
    .slice(0, 3)
    .map((w) => w[0])
    .join('')
    .toUpperCase();
}

export function ProjectReferenceView({
  projectId,
  snapshot,
  isReadOnly,
  onMetaChanged,
}: ProjectReferenceViewProps) {
  const [subTab, setSubTab] = useState<SubTab>('modules');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Module editing state
  const [editingModIdx, setEditingModIdx] = useState<number | 'new' | null>(null);
  const [modDraft, setModDraft] = useState<ModuleDefinition>({
    id: '',
    code: '',
    name: '',
    description: '',
  });
  const [modIdTouched, setModIdTouched] = useState(false);
  const [modCodeTouched, setModCodeTouched] = useState(false);

  // Actor editing state
  const [editingActorIdx, setEditingActorIdx] = useState<number | 'new' | null>(null);
  const [actorDraft, setActorDraft] = useState<SpecActor>({
    id: '',
    name: '',
    role: '',
    responsibilities: [],
  });
  const [actorRespText, setActorRespText] = useState('');

  // Glossary editing state
  const [glossarySearch, setGlossarySearch] = useState('');
  const [editingGlossIdx, setEditingGlossIdx] = useState<number | 'new' | null>(null);
  const [glossDraft, setGlossDraft] = useState<GlossaryEntry>({
    term: '',
    definition: '',
    previousTerm: '',
  });

  // Project identity editing state (in Docs & Projet tab)
  const [editingIdentity, setEditingIdentity] = useState(false);
  const [projNameDraft, setProjNameDraft] = useState(snapshot.meta.name);
  const [projDescDraft, setProjDescDraft] = useState(snapshot.meta.description || '');

  const modules = snapshot.meta.modules || [];
  const actors = snapshot.meta.actors || [];
  const glossary = snapshot.meta.glossary || [];

  const specCountByModule = useMemo(() => {
    const map = new Map<string, number>();
    for (const s of snapshot.specs) {
      map.set(s.moduleId, (map.get(s.moduleId) || 0) + 1);
    }
    return map;
  }, [snapshot.specs]);

  const filteredGlossary = useMemo(() => {
    const q = glossarySearch.trim().toLowerCase();
    return glossary
      .map((entry, originalIndex) => ({ entry, originalIndex }))
      .filter(({ entry }) => {
        if (!q) return true;
        return (
          entry.term.toLowerCase().includes(q) ||
          entry.definition.toLowerCase().includes(q) ||
          (entry.previousTerm || '').toLowerCase().includes(q)
        );
      });
  }, [glossary, glossarySearch]);

  const persistMeta = async (nextMeta: ProjectMeta, toastMessage: string) => {
    setSaving(true);
    setError(null);
    try {
      await api.saveMeta(projectId, nextMeta);
      await onMetaChanged(toastMessage);
      return true;
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
      return false;
    } finally {
      setSaving(false);
    }
  };

  /* -------------------- MODULES CRUD -------------------- */
  const startNewModule = () => {
    setError(null);
    setModDraft({ id: '', code: '', name: '', description: '' });
    setModIdTouched(false);
    setModCodeTouched(false);
    setEditingModIdx('new');
  };

  const startEditModule = (idx: number) => {
    setError(null);
    setModDraft({ ...modules[idx] });
    setModIdTouched(true);
    setModCodeTouched(true);
    setEditingModIdx(idx);
  };

  const saveModule = async () => {
    const cleanName = modDraft.name.trim();
    const cleanCode = modDraft.code.trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '');
    const cleanId = slugifyId(modDraft.id.trim() || cleanName);

    if (!cleanName || !cleanCode) {
      setError('Le nom et le code du module (ex: REF, PRJ) sont obligatoires.');
      return;
    }

    const duplicateId = modules.some(
      (m, i) => m.id === cleanId && i !== editingModIdx
    );
    if (duplicateId) {
      setError(`Un module avec l'identifiant "${cleanId}" existe déjà.`);
      return;
    }

    const nextEntry: ModuleDefinition = {
      id: cleanId,
      code: cleanCode,
      name: cleanName,
      description: modDraft.description.trim(),
    };

    const nextModules =
      editingModIdx === 'new'
        ? [...modules, nextEntry]
        : modules.map((m, i) => (i === editingModIdx ? nextEntry : m));

    const ok = await persistMeta(
      { ...snapshot.meta, modules: nextModules },
      editingModIdx === 'new'
        ? `Module "${cleanCode} — ${cleanName}" ajouté dans project.yaml.`
        : `Module "${cleanCode}" mis à jour.`
    );
    if (ok) setEditingModIdx(null);
  };

  const deleteModule = async (idx: number) => {
    const target = modules[idx];
    const usedBy = specCountByModule.get(target.id) || 0;
    const msg =
      usedBy > 0
        ? `Le module "${target.name}" est utilisé par ${usedBy} spécification(s). Supprimer quand même de la liste des modules ?`
        : `Supprimer le module "${target.code} — ${target.name}" ?`;
    if (!window.confirm(msg)) return;
    const nextModules = modules.filter((_, i) => i !== idx);
    await persistMeta(
      { ...snapshot.meta, modules: nextModules },
      `Module "${target.code}" supprimé.`
    );
    if (editingModIdx === idx) setEditingModIdx(null);
  };

  const moveModule = async (idx: number, dir: -1 | 1) => {
    const targetIdx = idx + dir;
    if (targetIdx < 0 || targetIdx >= modules.length) return;
    const nextModules = [...modules];
    [nextModules[idx], nextModules[targetIdx]] = [nextModules[targetIdx], nextModules[idx]];
    await persistMeta({ ...snapshot.meta, modules: nextModules }, 'Ordre des modules enregistré.');
  };

  /* -------------------- ACTORS CRUD -------------------- */
  const startNewActor = () => {
    setError(null);
    setActorDraft({
      id: '',
      name: '',
      role: '',
      responsibilities: [],
    });
    setActorRespText('');
    setEditingActorIdx('new');
  };

  const startEditActor = (idx: number) => {
    setError(null);
    const a = actors[idx];
    setActorDraft({
      ...a,
      responsibilities: [...(a.responsibilities || [])],
    });
    setActorRespText((a.responsibilities || []).join('\n'));
    setEditingActorIdx(idx);
  };

  const saveActor = async () => {
    const cleanName = actorDraft.name.trim();
    const cleanRole = actorDraft.role.trim();
    if (!cleanName || !cleanRole) {
      setError("Le nom et le rôle de l'acteur sont obligatoires.");
      return;
    }

    const cleanId =
      editingActorIdx === 'new'
        ? slugifyId(actorDraft.id.trim() || cleanName)
        : actorDraft.id.trim() || slugifyId(cleanName);

    const responsibilities = actorRespText
      .split('\n')
      .map((l) => l.trim())
      .filter(Boolean);

    const nextActor: SpecActor = {
      id: cleanId,
      name: cleanName,
      role: cleanRole,
      responsibilities,
    };

    const nextActors =
      editingActorIdx === 'new'
        ? [...actors, nextActor]
        : actors.map((a, i) => (i === editingActorIdx ? nextActor : a));

    const ok = await persistMeta(
      { ...snapshot.meta, actors: nextActors },
      editingActorIdx === 'new'
        ? `Acteur "${cleanName}" ajouté dans project.yaml.`
        : `Acteur "${cleanName}" mis à jour.`
    );
    if (ok) setEditingActorIdx(null);
  };

  const deleteActor = async (idx: number) => {
    const target = actors[idx];
    if (!window.confirm(`Supprimer l'acteur "${target.name}" ?`)) return;
    const nextActors = actors.filter((_, i) => i !== idx);
    await persistMeta(
      { ...snapshot.meta, actors: nextActors },
      `Acteur "${target.name}" supprimé.`
    );
    if (editingActorIdx === idx) setEditingActorIdx(null);
  };

  /* -------------------- GLOSSARY CRUD -------------------- */
  const startNewTerm = () => {
    setError(null);
    setGlossDraft({ term: '', definition: '', previousTerm: '' });
    setEditingGlossIdx('new');
  };

  const startEditTerm = (idx: number) => {
    setError(null);
    const g = glossary[idx];
    setGlossDraft({
      term: g.term,
      definition: g.definition,
      previousTerm: g.previousTerm || '',
    });
    setEditingGlossIdx(idx);
  };

  const saveTerm = async () => {
    const cleanTerm = glossDraft.term.trim();
    const cleanDef = glossDraft.definition.trim();
    const cleanPrev = (glossDraft.previousTerm || '').trim();
    if (!cleanTerm || !cleanDef) {
      setError('Le terme et sa définition sont obligatoires.');
      return;
    }

    const nextEntry: GlossaryEntry = {
      term: cleanTerm,
      ...(cleanPrev ? { previousTerm: cleanPrev } : {}),
      definition: cleanDef,
    };

    const nextGlossary =
      editingGlossIdx === 'new'
        ? [...glossary, nextEntry]
        : glossary.map((g, i) => (i === editingGlossIdx ? nextEntry : g));

    const ok = await persistMeta(
      { ...snapshot.meta, glossary: nextGlossary },
      editingGlossIdx === 'new'
        ? `Terme "${cleanTerm}" ajouté au glossaire.`
        : `Terme "${cleanTerm}" mis à jour.`
    );
    if (ok) setEditingGlossIdx(null);
  };

  const deleteTerm = async (idx: number) => {
    const target = glossary[idx];
    if (!window.confirm(`Supprimer le terme "${target.term}" du glossaire ?`)) return;
    const nextGlossary = glossary.filter((_, i) => i !== idx);
    await persistMeta(
      { ...snapshot.meta, glossary: nextGlossary },
      `Terme "${target.term}" supprimé.`
    );
    if (editingGlossIdx === idx) setEditingGlossIdx(null);
  };

  /* -------------------- PROJECT IDENTITY -------------------- */
  const saveIdentity = async () => {
    if (!projNameDraft.trim()) {
      setError('Le nom du projet est obligatoire.');
      return;
    }
    const ok = await persistMeta(
      {
        ...snapshot.meta,
        name: projNameDraft.trim(),
        description: projDescDraft.trim(),
      },
      'Informations du projet mises à jour.'
    );
    if (ok) setEditingIdentity(false);
  };

  return (
    <div className="project-ref-shell">
      {/* Flush Sub-navigation Header */}
      <div className="subtab-bar">
        <div className="subtab-list" role="tablist" aria-label="Sections du référentiel projet">
          <button
            role="tab"
            aria-selected={subTab === 'modules'}
            className={`subtab-btn ${subTab === 'modules' ? 'active' : ''}`}
            onClick={() => {
              setSubTab('modules');
              setError(null);
            }}
          >
            <Layers size={14} />
            <span>Modules</span>
            <span className="subtab-count">{modules.length}</span>
          </button>

          <button
            role="tab"
            aria-selected={subTab === 'actors'}
            className={`subtab-btn ${subTab === 'actors' ? 'active' : ''}`}
            onClick={() => {
              setSubTab('actors');
              setError(null);
            }}
          >
            <Users size={14} />
            <span>Acteurs</span>
            <span className="subtab-count">{actors.length}</span>
          </button>

          <button
            role="tab"
            aria-selected={subTab === 'glossary'}
            className={`subtab-btn ${subTab === 'glossary' ? 'active' : ''}`}
            onClick={() => {
              setSubTab('glossary');
              setError(null);
            }}
          >
            <BookOpen size={14} />
            <span>Glossaire métier</span>
            <span className="subtab-count">{glossary.length}</span>
          </button>

          <button
            role="tab"
            aria-selected={subTab === 'docs'}
            className={`subtab-btn ${subTab === 'docs' ? 'active' : ''}`}
            onClick={() => {
              setSubTab('docs');
              setError(null);
            }}
          >
            <Terminal size={14} />
            <span>Infos &amp; Skills IA</span>
          </button>
        </div>

        <span className="muted-text mono" style={{ fontSize: '0.73rem' }}>
          project.yaml
        </span>
      </div>

      <div className="project-ref-body">
        {error && <div className="inline-ai-error">{error}</div>}

        {/* ==================== MODULES TAB ==================== */}
        {subTab === 'modules' && (
          <section className="ref-section">
            <div className="ref-section-head">
              <div>
                <h2>Modules fonctionnels</h2>
                <p className="muted-text" style={{ margin: '0.2rem 0 0' }}>
                  Définissent les filtres, le préfixe d'identifiant des nouvelles specs (ex.{' '}
                  <code>REF-01</code>) et le découpage des exports PDF/Word.
                </p>
              </div>
              {!isReadOnly && editingModIdx === null && (
                <button className="btn-primary-sm" onClick={startNewModule}>
                  <Plus size={14} /> Nouveau module
                </button>
              )}
            </div>

            {editingModIdx !== null && (
              <div className="inline-editor-card">
                <div className="inline-editor-head">
                  <strong>
                    {editingModIdx === 'new'
                      ? 'Ajouter un module'
                      : `Modifier le module — ${modules[editingModIdx]?.code}`}
                  </strong>
                  <div className="detail-actions">
                    <button
                      type="button"
                      className="btn-ghost-sm"
                      onClick={() => {
                        setEditingModIdx(null);
                        setError(null);
                      }}
                    >
                      <X size={14} /> Annuler
                    </button>
                    <button
                      type="button"
                      className="btn-primary-sm"
                      disabled={saving}
                      onClick={saveModule}
                    >
                      <Save size={14} /> {saving ? 'Enregistrement...' : 'Enregistrer'}
                    </button>
                  </div>
                </div>

                <div className="form-grid-3">
                  <label>
                    <span>Nom du module *</span>
                    <input
                      type="text"
                      value={modDraft.name}
                      onChange={(e) => {
                        const val = e.target.value;
                        setModDraft((prev) => ({
                          ...prev,
                          name: val,
                          ...(modIdTouched ? {} : { id: slugifyId(val) }),
                          ...(modCodeTouched ? {} : { code: suggestCode(val) }),
                        }));
                      }}
                      placeholder="ex: Maintenance & Parc"
                    />
                  </label>
                  <label>
                    <span>Code préfixe *</span>
                    <input
                      type="text"
                      value={modDraft.code}
                      onChange={(e) => {
                        setModCodeTouched(true);
                        setModDraft({ ...modDraft, code: e.target.value.toUpperCase() });
                      }}
                      placeholder="ex: MNT"
                    />
                  </label>
                  <label>
                    <span>Identifiant technique (YAML)</span>
                    <input
                      type="text"
                      value={modDraft.id}
                      disabled={editingModIdx !== 'new'}
                      onChange={(e) => {
                        setModIdTouched(true);
                        setModDraft({ ...modDraft, id: e.target.value });
                      }}
                      placeholder="ex: maintenance"
                    />
                  </label>
                </div>

                <label className="form-field">
                  <span>Description du périmètre</span>
                  <input
                    type="text"
                    value={modDraft.description}
                    onChange={(e) => setModDraft({ ...modDraft, description: e.target.value })}
                    placeholder="Résumé des fonctionnalités couvertes par ce module..."
                  />
                </label>
              </div>
            )}

            {modules.length === 0 ? (
              <div className="panel-card empty-state">
                Aucun module configuré dans <code>project.yaml</code>.
              </div>
            ) : (
              <div className="panel-card" style={{ padding: 0, overflow: 'hidden' }}>
                <table className="schema-table" style={{ borderTop: 'none' }}>
                  <thead>
                    <tr>
                      <th style={{ width: '90px' }}>Code</th>
                      <th style={{ width: '24%' }}>Module</th>
                      <th>Description</th>
                      <th style={{ width: '95px' }}>Specs</th>
                      {!isReadOnly && <th style={{ width: '132px', textAlign: 'right' }}>Actions</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {modules.map((m, idx) => {
                      const count = specCountByModule.get(m.id) || 0;
                      return (
                        <tr key={m.id}>
                          <td>
                            <span className="spec-id-pill spec-id-lg">{m.code}</span>
                          </td>
                          <td>
                            <div style={{ fontWeight: 600, color: 'var(--text)' }}>{m.name}</div>
                            <code className="muted-text" style={{ fontSize: '0.72rem' }}>
                              {m.id}
                            </code>
                          </td>
                          <td>{m.description || <span className="muted-text">—</span>}</td>
                          <td>
                            <span className="muted-pill">{count} spec{count > 1 ? 's' : ''}</span>
                          </td>
                          {!isReadOnly && (
                            <td>
                              <div className="row-actions-end">
                                <button
                                  className="icon-btn"
                                  disabled={idx === 0 || saving}
                                  onClick={() => moveModule(idx, -1)}
                                  title="Monter"
                                >
                                  <ArrowUp size={13} />
                                </button>
                                <button
                                  className="icon-btn"
                                  disabled={idx === modules.length - 1 || saving}
                                  onClick={() => moveModule(idx, 1)}
                                  title="Descendre"
                                >
                                  <ArrowDown size={13} />
                                </button>
                                <button
                                  className="icon-btn"
                                  onClick={() => startEditModule(idx)}
                                  title="Modifier"
                                >
                                  <Edit3 size={13} />
                                </button>
                                <button
                                  className="icon-btn-danger"
                                  onClick={() => deleteModule(idx)}
                                  title="Supprimer"
                                >
                                  <Trash2 size={13} />
                                </button>
                              </div>
                            </td>
                          )}
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}

        {/* ==================== ACTORS TAB ==================== */}
        {subTab === 'actors' && (
          <section className="ref-section">
            <div className="ref-section-head">
              <div>
                <h2>Acteurs du projet</h2>
                <p className="muted-text" style={{ margin: '0.2rem 0 0' }}>
                  Profils utilisateurs, responsabilités métier et droits de visibilité documentés dans{' '}
                  <code>project.yaml</code>.
                </p>
              </div>
              {!isReadOnly && editingActorIdx === null && (
                <button className="btn-primary-sm" onClick={startNewActor}>
                  <Plus size={14} /> Nouvel acteur
                </button>
              )}
            </div>

            {editingActorIdx !== null && (
              <div className="inline-editor-card">
                <div className="inline-editor-head">
                  <strong>
                    {editingActorIdx === 'new'
                      ? 'Ajouter un acteur'
                      : `Modifier l'acteur — ${actors[editingActorIdx]?.name}`}
                  </strong>
                  <div className="detail-actions">
                    <button
                      type="button"
                      className="btn-ghost-sm"
                      onClick={() => {
                        setEditingActorIdx(null);
                        setError(null);
                      }}
                    >
                      <X size={14} /> Annuler
                    </button>
                    <button
                      type="button"
                      className="btn-primary-sm"
                      disabled={saving}
                      onClick={saveActor}
                    >
                      <Save size={14} /> {saving ? 'Enregistrement...' : 'Enregistrer'}
                    </button>
                  </div>
                </div>

                <div className="form-grid-2">
                  <label>
                    <span>Nom de l'acteur / profil *</span>
                    <input
                      type="text"
                      value={actorDraft.name}
                      onChange={(e) => setActorDraft({ ...actorDraft, name: e.target.value })}
                      placeholder="ex: Chef de Chantier, Administrateur..."
                    />
                  </label>
                  <label>
                    <span>Rôle principal *</span>
                    <input
                      type="text"
                      value={actorDraft.role}
                      onChange={(e) => setActorDraft({ ...actorDraft, role: e.target.value })}
                      placeholder="ex: Exploitation terrain, Supervision..."
                    />
                  </label>
                </div>

                <label className="form-field">
                  <span>Responsabilités (1 par ligne)</span>
                  <textarea
                    rows={4}
                    value={actorRespText}
                    onChange={(e) => setActorRespText(e.target.value)}
                    placeholder="Saisit quotidiennement le Rapport Journalier...&#10;Soumet pour validation..."
                  />
                </label>
              </div>
            )}

            {actors.length === 0 ? (
              <div className="panel-card empty-state">
                Aucun acteur défini pour ce projet.
              </div>
            ) : (
              <div className="ref-cards-grid">
                {actors.map((a, idx) => (
                  <article key={a.id || idx} className="panel-card actor-card">
                    <div className="actor-card-head">
                      <div>
                        <div className="actor-card-name">{a.name}</div>
                        <div className="muted-text">{a.role}</div>
                      </div>
                      <div className="row-actions-end">
                        {!isReadOnly && (
                          <>
                            <button
                              className="icon-btn"
                              onClick={() => startEditActor(idx)}
                              title="Modifier"
                            >
                              <Edit3 size={13} />
                            </button>
                            <button
                              className="icon-btn-danger"
                              onClick={() => deleteActor(idx)}
                              title="Supprimer"
                            >
                              <Trash2 size={13} />
                            </button>
                          </>
                        )}
                      </div>
                    </div>

                    {a.responsibilities?.length ? (
                      <ul className="clean-list">
                        {a.responsibilities.map((r, ri) => (
                          <li key={ri}>{r}</li>
                        ))}
                      </ul>
                    ) : (
                      <p className="muted-text" style={{ margin: 0 }}>
                        Aucune responsabilité renseignée.
                      </p>
                    )}
                  </article>
                ))}
              </div>
            )}
          </section>
        )}

        {/* ==================== GLOSSARY TAB ==================== */}
        {subTab === 'glossary' && (
          <section className="ref-section">
            <div className="ref-section-head">
              <div>
                <h2>Glossaire métier</h2>
                <p className="muted-text" style={{ margin: '0.2rem 0 0' }}>
                  Vocabulaire officiel du projet, utilisé par les équipes et par la vérification IA.
                </p>
              </div>
              <div className="detail-actions">
                <div className="search-box" style={{ width: '220px' }}>
                  <Search size={14} />
                  <input
                    type="text"
                    value={glossarySearch}
                    onChange={(e) => setGlossarySearch(e.target.value)}
                    placeholder="Filtrer un terme..."
                  />
                </div>
                {!isReadOnly && editingGlossIdx === null && (
                  <button className="btn-primary-sm" onClick={startNewTerm}>
                    <Plus size={14} /> Nouveau terme
                  </button>
                )}
              </div>
            </div>

            {editingGlossIdx !== null && (
              <div className="inline-editor-card">
                <div className="inline-editor-head">
                  <strong>
                    {editingGlossIdx === 'new'
                      ? 'Ajouter un terme au glossaire'
                      : `Modifier — ${glossary[editingGlossIdx]?.term}`}
                  </strong>
                  <div className="detail-actions">
                    <button
                      type="button"
                      className="btn-ghost-sm"
                      onClick={() => {
                        setEditingGlossIdx(null);
                        setError(null);
                      }}
                    >
                      <X size={14} /> Annuler
                    </button>
                    <button
                      type="button"
                      className="btn-primary-sm"
                      disabled={saving}
                      onClick={saveTerm}
                    >
                      <Save size={14} /> {saving ? 'Enregistrement...' : 'Enregistrer'}
                    </button>
                  </div>
                </div>

                <div className="form-grid-2">
                  <label>
                    <span>Terme officiel *</span>
                    <input
                      type="text"
                      value={glossDraft.term}
                      onChange={(e) => setGlossDraft({ ...glossDraft, term: e.target.value })}
                      placeholder="ex: ODS, NPT, Rapport quotidien..."
                    />
                  </label>
                  <label>
                    <span>Ancien terme remplacé (optionnel)</span>
                    <input
                      type="text"
                      value={glossDraft.previousTerm || ''}
                      onChange={(e) => setGlossDraft({ ...glossDraft, previousTerm: e.target.value })}
                      placeholder="ex: Services facturables"
                    />
                  </label>
                </div>

                <label className="form-field">
                  <span>Définition *</span>
                  <textarea
                    rows={2}
                    value={glossDraft.definition}
                    onChange={(e) => setGlossDraft({ ...glossDraft, definition: e.target.value })}
                    placeholder="Définition précise du concept dans le métier..."
                  />
                </label>
              </div>
            )}

            {filteredGlossary.length === 0 ? (
              <div className="panel-card empty-state">
                {glossary.length === 0
                  ? 'Aucun terme défini dans le glossaire.'
                  : 'Aucun terme ne correspond à votre recherche.'}
              </div>
            ) : (
              <div className="panel-card" style={{ padding: 0, overflow: 'hidden' }}>
                <table className="schema-table" style={{ borderTop: 'none' }}>
                  <thead>
                    <tr>
                      <th style={{ width: '24%' }}>Terme</th>
                      <th>Définition</th>
                      {!isReadOnly && <th style={{ width: '88px', textAlign: 'right' }}>Actions</th>}
                    </tr>
                  </thead>
                  <tbody>
                    {filteredGlossary.map(({ entry: g, originalIndex }) => (
                      <tr key={`${g.term}-${originalIndex}`}>
                        <td>
                          <strong style={{ color: 'var(--text)' }}>{g.term}</strong>
                          {g.previousTerm && (
                            <div className="old-term-sm">ex : {g.previousTerm}</div>
                          )}
                        </td>
                        <td>{g.definition}</td>
                        {!isReadOnly && (
                          <td>
                            <div className="row-actions-end">
                              <button
                                className="icon-btn"
                                onClick={() => startEditTerm(originalIndex)}
                                title="Modifier"
                              >
                                <Edit3 size={13} />
                              </button>
                              <button
                                className="icon-btn-danger"
                                onClick={() => deleteTerm(originalIndex)}
                                title="Supprimer"
                              >
                                <Trash2 size={13} />
                              </button>
                            </div>
                          </td>
                        )}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        )}

        {/* ==================== DOCS & SKILLS TAB ==================== */}
        {subTab === 'docs' && (
          <div className="ref-section">
            <section className="panel-card">
              <div className="ref-section-head">
                <div>
                  <h3 style={{ margin: 0, fontSize: '0.96rem' }}>Identité du projet</h3>
                  <p className="muted-text" style={{ margin: '0.15rem 0 0' }}>
                    Nom et description utilisés dans le portail et sur la page de garde des exports PDF/Word.
                  </p>
                </div>
                {!isReadOnly && !editingIdentity && (
                  <button
                    className="btn-secondary-sm"
                    onClick={() => {
                      setProjNameDraft(snapshot.meta.name);
                      setProjDescDraft(snapshot.meta.description || '');
                      setEditingIdentity(true);
                    }}
                  >
                    <Edit3 size={13} /> Modifier
                  </button>
                )}
              </div>

              {editingIdentity ? (
                <div className="modal-form">
                  <div className="form-grid-2">
                    <label className="form-field">
                      <span>Nom du projet *</span>
                      <input
                        type="text"
                        value={projNameDraft}
                        onChange={(e) => setProjNameDraft(e.target.value)}
                      />
                    </label>
                    <label className="form-field">
                      <span>Description</span>
                      <input
                        type="text"
                        value={projDescDraft}
                        onChange={(e) => setProjDescDraft(e.target.value)}
                      />
                    </label>
                  </div>
                  <div className="modal-foot">
                    <button
                      type="button"
                      className="btn-ghost-sm"
                      onClick={() => setEditingIdentity(false)}
                    >
                      Annuler
                    </button>
                    <button
                      type="button"
                      className="btn-primary-sm"
                      disabled={saving}
                      onClick={saveIdentity}
                    >
                      <Check size={13} /> {saving ? 'Enregistrement...' : 'Enregistrer'}
                    </button>
                  </div>
                </div>
              ) : (
                <div className="kv-list">
                  <div>
                    <span className="muted-text">Nom : </span>
                    <strong>{snapshot.meta.name}</strong>
                  </div>
                  <div>
                    <span className="muted-text">Description : </span>
                    <span>{snapshot.meta.description || '—'}</span>
                  </div>
                </div>
              )}
            </section>

            <section className="panel-card">
              <div className="panel-head">
                <Terminal size={17} />
                <h3>Édition par fichiers YAML &amp; Skills IA (Antigravity)</h3>
              </div>
              <p className="muted-text" style={{ margin: 0 }}>
                Toutes les specs (<code>specs/*.yaml</code>), entités (<code>entities/*.yaml</code>) et le référentiel (<code>project.yaml</code>) sont des fichiers YAML versionnés. Chaque projet référence le dossier <code>skills/</code> de Spec Studio via son <code>.agents/skills.json</code> :
              </p>
              <div className="skills-cards-grid">
                <div className="skill-card">
                  <code>skills/spec-writing-standard</code>
                  <strong>Grammaire &amp; Templates de Specs</strong>
                  <p>
                    Titres courts (verbe d'action) + descriptions EARS (<code>Lorsque..., le système doit...</code>), règles <code>RG-</code> et critères Given/When/Then.
                  </p>
                </div>
                <div className="skill-card">
                  <code>skills/spec-author</code>
                  <strong>Créer &amp; mettre à jour des specs</strong>
                  <p>
                    Respecte le cycle de statut unique (New → Validated → Implemented → Tested → Released, ou Under Review si modifiée).
                  </p>
                </div>
                <div className="skill-card">
                  <code>skills/entity-studio</code>
                  <strong>Faire évoluer les entités structurelles</strong>
                  <p>
                    Ajoute attributs et relations dans <code>entities/*.yaml</code> et repère les specs impactées à passer en Under Review.
                  </p>
                </div>
                <div className="skill-card">
                  <code>skills/spec-git-release</code>
                  <strong>Committer, tagger &amp; comparer</strong>
                  <p>
                    Crée un commit propre avec tag de release (ex. <code>v0.3.0</code>) et résume les diffs avant push.
                  </p>
                </div>
              </div>
            </section>
          </div>
        )}
      </div>
    </div>
  );
}
