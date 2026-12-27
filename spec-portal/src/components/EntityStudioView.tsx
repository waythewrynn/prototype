import { useEffect, useMemo, useState } from 'react';
import {
  Box,
  Plus,
  Save,
  Trash2,
  Edit3,
  X,
  ArrowUpRight,
  GitBranch,
  Search,
  Wand2,
} from 'lucide-react';
import type {
  AiConfig,
  EntityDefinition,
  EntityField,
  EntityRelation,
  ProjectSnapshot,
} from '../types/spec';
import { api } from '../lib/apiClient';
import { InlineAiBar } from './InlineAiBar';

interface EntityStudioViewProps {
  projectId: string;
  snapshot: ProjectSnapshot;
  isReadOnly: boolean;
  aiConfig: AiConfig;
  initialEntityName?: string | null;
  onJumpToSpec: (specId: string) => void;
  onEntitiesChanged: () => Promise<void>;
  onOpenAiSettings: () => void;
}

export function EntityStudioView({
  projectId,
  snapshot,
  isReadOnly,
  aiConfig,
  initialEntityName,
  onJumpToSpec,
  onEntitiesChanged,
  onOpenAiSettings,
}: EntityStudioViewProps) {
  const [selectedName, setSelectedName] = useState<string>(
    initialEntityName || snapshot.entities[0]?.name || ''
  );
  const [search, setSearch] = useState('');
  const [editing, setEditing] = useState(false);
  const [creatingNew, setCreatingNew] = useState(false);
  const [draft, setDraft] = useState<EntityDefinition | null>(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [showAi, setShowAi] = useState(false);

  useEffect(() => {
    if (initialEntityName && snapshot.entities.some((e) => e.name === initialEntityName)) {
      setSelectedName(initialEntityName);
      setEditing(false);
      setCreatingNew(false);
    } else if (!snapshot.entities.some((e) => e.name === selectedName) && snapshot.entities.length > 0) {
      setSelectedName(snapshot.entities[0].name);
    }
  }, [initialEntityName, snapshot.entities]);

  const filteredEntities = useMemo(() => {
    const q = search.trim().toLowerCase();
    return snapshot.entities.filter(
      (e) =>
        !q ||
        e.name.toLowerCase().includes(q) ||
        (e.category || '').toLowerCase().includes(q) ||
        e.description.toLowerCase().includes(q)
    );
  }, [snapshot.entities, search]);

  const activeEntity =
    snapshot.entities.find((e) => e.name === selectedName) || filteredEntities[0] || null;

  const referencingSpecs = useMemo(() => {
    if (!activeEntity) return [];
    return snapshot.specs.filter((s) => (s.entities || []).includes(activeEntity.name));
  }, [snapshot.specs, activeEntity]);

  const startEdit = () => {
    if (!activeEntity || isReadOnly) return;
    setDraft({
      ...activeEntity,
      fields: (activeEntity.fields || []).map((f) => ({ ...f })),
      relations: (activeEntity.relations || []).map((r) => ({ ...r })),
    });
    setEditing(true);
    setCreatingNew(false);
    setError(null);
  };

  const startCreate = () => {
    if (isReadOnly) return;
    setDraft({
      name: '',
      category: 'Référentiels',
      description: '',
      fields: [{ name: 'id', type: 'UUID', required: true, key: 'PK', description: 'Identifiant unique' }],
      relations: [],
    });
    setCreatingNew(true);
    setEditing(true);
    setError(null);
  };

  const handleSave = async () => {
    if (!draft) return;
    const cleanName = draft.name.trim().replace(/\s+/g, '');
    if (!cleanName) {
      setError("Le nom de l'entité est requis (ex: Contrat, Client).");
      return;
    }
    setSaving(true);
    setError(null);
    try {
      await api.saveEntity(projectId, { ...draft, name: cleanName });
      await onEntitiesChanged();
      setSelectedName(cleanName);
      setEditing(false);
      setCreatingNew(false);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!activeEntity || isReadOnly) return;
    if (!window.confirm(`Supprimer l'entité ${activeEntity.name} ?`)) return;
    await api.deleteEntity(projectId, activeEntity.name);
    await onEntitiesChanged();
    setEditing(false);
  };

  const updateField = (idx: number, patch: Partial<EntityField>) => {
    if (!draft) return;
    const fields = draft.fields.map((f, i) => (i === idx ? { ...f, ...patch } : f));
    setDraft({ ...draft, fields });
  };

  const addField = () => {
    if (!draft) return;
    setDraft({
      ...draft,
      fields: [...draft.fields, { name: '', type: 'String(100)', required: false, key: '', description: '' }],
    });
  };

  const removeField = (idx: number) => {
    if (!draft) return;
    setDraft({ ...draft, fields: draft.fields.filter((_, i) => i !== idx) });
  };

  const addRelation = () => {
    if (!draft) return;
    const firstTarget = snapshot.entities.find((e) => e.name !== draft.name)?.name || '';
    setDraft({
      ...draft,
      relations: [...draft.relations, { target: firstTarget, cardinality: '1..*', label: 'lié à' }],
    });
  };

  const updateRelation = (idx: number, patch: Partial<EntityRelation>) => {
    if (!draft) return;
    const relations = draft.relations.map((r, i) => (i === idx ? { ...r, ...patch } : r));
    setDraft({ ...draft, relations });
  };

  const removeRelation = (idx: number) => {
    if (!draft) return;
    setDraft({ ...draft, relations: draft.relations.filter((_, i) => i !== idx) });
  };

  const applyAiToEntity = (res: Record<string, unknown>) => {
    const base: EntityDefinition =
      editing && draft
        ? { ...draft, fields: [...draft.fields], relations: [...draft.relations] }
        : activeEntity
        ? {
            ...activeEntity,
            fields: activeEntity.fields.map((f) => ({ ...f })),
            relations: activeEntity.relations.map((r) => ({ ...r })),
          }
        : { name: 'NewEntity', category: 'Domaine', description: '', fields: [], relations: [] };

    if (Array.isArray(res.suggestedFields)) {
      const existingNames = new Set(base.fields.map((f) => f.name));
      for (const f of res.suggestedFields as Partial<EntityField>[]) {
        if (f.name && !existingNames.has(f.name)) {
          base.fields.push({
            name: f.name,
            type: f.type || 'String(100)',
            required: Boolean(f.required),
            key: (f.key as EntityField['key']) || '',
            description: f.description || '',
          });
        }
      }
    }
    if (Array.isArray(res.suggestedRelations)) {
      for (const r of res.suggestedRelations as Partial<EntityRelation>[]) {
        if (r.target) {
          base.relations.push({
            target: r.target,
            cardinality: (r.cardinality as EntityRelation['cardinality']) || '1..*',
            label: r.label || 'lié à',
          });
        }
      }
    }
    setDraft(base);
    setEditing(true);
  };

  return (
    <div className="master-detail-grid entity-studio-grid">
      {/* Left Entity List */}
      <section className="master-pane">
        <div className="master-toolbar">
          <div className="search-box">
            <Search size={15} />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Filtrer les entités..."
            />
          </div>
          {!isReadOnly && (
            <button className="btn-primary-sm" onClick={startCreate}>
              <Plus size={14} /> Entité
            </button>
          )}
        </div>

        <div className="master-list">
          {filteredEntities.map((e) => {
            const specCount = snapshot.specs.filter((s) => (s.entities || []).includes(e.name)).length;
            return (
              <button
                key={e.name}
                className={`master-item ${activeEntity?.name === e.name && !creatingNew ? 'active' : ''}`}
                onClick={() => {
                  setSelectedName(e.name);
                  setEditing(false);
                  setCreatingNew(false);
                }}
              >
                <div className="master-item-top">
                  <span className="entity-list-name">
                    <Box size={14} /> {e.name}
                  </span>
                  <span className="muted-pill">{e.fields.length} champs</span>
                </div>
                <div className="master-item-sub">
                  {e.category || 'Domaine'} · {e.relations.length} rel. · {specCount} specs
                </div>
              </button>
            );
          })}
        </div>
      </section>

      {/* Right Schema Table View / Editor */}
      <section className="detail-pane">
        {editing && draft ? (
          <div className="editor-stack">
            <div className="detail-head">
              <h2>{creatingNew ? 'Nouvelle Entité Structurelle' : `Édition — ${draft.name}`}</h2>
              <div className="detail-actions">
                <button
                  type="button"
                  className={`btn-ai-icon ${showAi ? 'active' : ''}`}
                  onClick={() => setShowAi((v) => !v)}
                  title={showAi ? "Masquer l'assistant IA" : "Ouvrir l'assistant IA"}
                >
                  <Wand2 size={14} />
                </button>
                <button
                  className="btn-ghost-sm"
                  onClick={() => {
                    setEditing(false);
                    setCreatingNew(false);
                  }}
                >
                  <X size={14} /> Annuler
                </button>
                <button className="btn-primary-sm" onClick={handleSave} disabled={saving}>
                  <Save size={14} /> {saving ? 'Enregistrement...' : 'Enregistrer YAML'}
                </button>
              </div>
            </div>

            {error && <div className="inline-ai-error">{error}</div>}

            {showAi && (
              <InlineAiBar
                mode="entity"
                aiConfig={aiConfig}
                context={{
                  project: snapshot.meta.name,
                  entity: draft,
                  otherEntities: snapshot.entities.map((e) => e.name),
                }}
                quickActions={[
                  {
                    label: 'Suggérer champs & types',
                    prompt: `Propose les champs métier essentiels manquants pour l'entité ${draft.name || 'NouvelleEntité'} (${draft.description}).`,
                  },
                  {
                    label: 'Proposer relations',
                    prompt: `Identifie les relations pertinentes entre ${draft.name} et les autres entités du projet.`,
                  },
                ]}
                onApply={applyAiToEntity}
                onOpenSettings={onOpenAiSettings}
                onClose={() => setShowAi(false)}
              />
            )}

            <div className="form-grid-2">
              <label className="form-field">
                <span>Nom de l'entité (PascalCase) *</span>
                <input
                  type="text"
                  value={draft.name}
                  disabled={!creatingNew}
                  onChange={(e) => setDraft({ ...draft, name: e.target.value })}
                  placeholder="ex: Contrat, Client, Puits"
                />
              </label>
              <label className="form-field">
                <span>Catégorie</span>
                <input
                  type="text"
                  value={draft.category || ''}
                  onChange={(e) => setDraft({ ...draft, category: e.target.value })}
                  placeholder="Référentiels, Opérations, Facturation..."
                />
              </label>
            </div>

            <label className="form-field">
              <span>Description structurelle</span>
              <textarea
                rows={2}
                value={draft.description}
                onChange={(e) => setDraft({ ...draft, description: e.target.value })}
              />
            </label>

            {/* Editable Composition Table */}
            <div className="schema-section">
              <div className="schema-section-head">
                <h3>Composition (Attributs & Champs)</h3>
                <button className="btn-secondary-sm" onClick={addField}>
                  <Plus size={13} /> Ajouter un champ
                </button>
              </div>
              <table className="schema-table">
                <thead>
                  <tr>
                    <th style={{ width: '78px' }}>Clé</th>
                    <th style={{ width: '22%' }}>Nom</th>
                    <th style={{ width: '24%' }}>Type</th>
                    <th style={{ width: '64px' }}>Req.</th>
                    <th>Description</th>
                    <th style={{ width: '40px' }}></th>
                  </tr>
                </thead>
                <tbody>
                  {draft.fields.map((f, idx) => (
                    <tr key={idx}>
                      <td>
                        <select
                          value={f.key || ''}
                          onChange={(e) => updateField(idx, { key: e.target.value as EntityField['key'] })}
                        >
                          <option value="">—</option>
                          <option value="PK">PK</option>
                          <option value="FK">FK</option>
                          <option value="UQ">UQ</option>
                        </select>
                      </td>
                      <td>
                        <input
                          type="text"
                          value={f.name}
                          onChange={(e) => updateField(idx, { name: e.target.value })}
                          placeholder="nomChamp"
                        />
                      </td>
                      <td>
                        <input
                          type="text"
                          value={f.type}
                          onChange={(e) => updateField(idx, { type: e.target.value })}
                          placeholder="String(100)"
                        />
                      </td>
                      <td style={{ textAlign: 'center' }}>
                        <input
                          type="checkbox"
                          checked={f.required}
                          onChange={(e) => updateField(idx, { required: e.target.checked })}
                        />
                      </td>
                      <td>
                        <input
                          type="text"
                          value={f.description || ''}
                          onChange={(e) => updateField(idx, { description: e.target.value })}
                        />
                      </td>
                      <td>
                        <button className="icon-btn-danger" onClick={() => removeField(idx)}>
                          <Trash2 size={13} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Editable Relations Table */}
            <div className="schema-section">
              <div className="schema-section-head">
                <h3>Relations avec d'autres entités</h3>
                <button className="btn-secondary-sm" onClick={addRelation}>
                  <Plus size={13} /> Ajouter relation
                </button>
              </div>
              <table className="schema-table">
                <thead>
                  <tr>
                    <th style={{ width: '130px' }}>Cardinalité</th>
                    <th style={{ width: '32%' }}>Entité cible</th>
                    <th>Libellé / Rôle</th>
                    <th style={{ width: '40px' }}></th>
                  </tr>
                </thead>
                <tbody>
                  {draft.relations.map((r, idx) => (
                    <tr key={idx}>
                      <td>
                        <select
                          value={r.cardinality}
                          onChange={(e) =>
                            updateRelation(idx, {
                              cardinality: e.target.value as EntityRelation['cardinality'],
                            })
                          }
                        >
                          <option value="1..*">1 .. *</option>
                          <option value="*..1">* .. 1</option>
                          <option value="1..1">1 .. 1</option>
                          <option value="1..0..1">1 .. 0..1</option>
                          <option value="*..*">* .. *</option>
                        </select>
                      </td>
                      <td>
                        <input
                          type="text"
                          list="entity-names-datalist"
                          value={r.target}
                          onChange={(e) => updateRelation(idx, { target: e.target.value })}
                        />
                      </td>
                      <td>
                        <input
                          type="text"
                          value={r.label}
                          onChange={(e) => updateRelation(idx, { label: e.target.value })}
                        />
                      </td>
                      <td>
                        <button className="icon-btn-danger" onClick={() => removeRelation(idx)}>
                          <Trash2 size={13} />
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
              <datalist id="entity-names-datalist">
                {snapshot.entities.map((e) => (
                  <option key={e.name} value={e.name} />
                ))}
              </datalist>
            </div>
          </div>
        ) : activeEntity ? (
          <div className="detail-stack">
            <div className="detail-head">
              <div>
                <div className="detail-meta-row">
                  <span className="spec-id-pill spec-id-lg">
                    <Box size={13} /> {activeEntity.name}
                  </span>
                  <span className="muted-text">{activeEntity.category || 'Domaine'}</span>
                </div>
                <p className="detail-desc" style={{ marginTop: '0.4rem' }}>
                  {activeEntity.description}
                </p>
              </div>
              {!isReadOnly && (
                <div className="detail-actions">
                  <button
                    className={`btn-ai-icon ${showAi ? 'active' : ''}`}
                    onClick={() => setShowAi((v) => !v)}
                    title={showAi ? "Masquer l'assistant IA" : "Ouvrir l'assistant IA"}
                  >
                    <Wand2 size={14} />
                  </button>
                  <button className="btn-secondary-sm" onClick={startEdit}>
                    <Edit3 size={14} /> Modifier le schéma
                  </button>
                  <button className="btn-danger-sm" onClick={handleDelete} title="Supprimer">
                    <Trash2 size={14} />
                  </button>
                </div>
              )}
            </div>

            {showAi && (
              <InlineAiBar
                mode="entity"
                aiConfig={aiConfig}
                disabled={isReadOnly}
                context={{
                  project: snapshot.meta.name,
                  entity: activeEntity,
                  otherEntities: snapshot.entities.map((e) => e.name),
                  referencingSpecs: referencingSpecs.map((s) => `${s.id}: ${s.title}`),
                }}
                quickActions={[
                  {
                    label: 'Auditer les champs manquants',
                    prompt: `À partir des specs qui utilisent ${activeEntity.name}, propose les attributs manquants dans le schéma.`,
                  },
                ]}
                onApply={applyAiToEntity}
                onOpenSettings={onOpenAiSettings}
                onClose={() => setShowAi(false)}
              />
            )}

            <div className="schema-section">
              <h3>Composition ({activeEntity.fields.length} attributs)</h3>
              <table className="schema-table">
                <thead>
                  <tr>
                    <th style={{ width: '64px' }}>Clé</th>
                    <th style={{ width: '24%' }}>Attribut</th>
                    <th style={{ width: '24%' }}>Type</th>
                    <th style={{ width: '80px' }}>Requis</th>
                    <th>Description</th>
                  </tr>
                </thead>
                <tbody>
                  {activeEntity.fields.map((f, i) => (
                    <tr key={i}>
                      <td>{f.key ? <span className={`key-badge key-${f.key}`}>{f.key}</span> : '—'}</td>
                      <td>
                        <code className="field-name">{f.name}</code>
                      </td>
                      <td>
                        <code className="field-type">{f.type}</code>
                      </td>
                      <td>{f.required ? <span className="req-yes">Oui</span> : <span className="muted-text">Non</span>}</td>
                      <td>{f.description || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="detail-two-col">
              <div className="detail-box">
                <div className="detail-box-head">
                  <GitBranch size={14} /> Relations ({activeEntity.relations.length})
                </div>
                {activeEntity.relations.length === 0 ? (
                  <p className="muted-text">Aucune relation définie.</p>
                ) : (
                  <div className="relations-list">
                    {activeEntity.relations.map((r, i) => (
                      <div key={i} className="relation-row">
                        <span className="rel-card">{r.cardinality}</span>
                        <span className="muted-text">{r.label}</span>
                        <button
                          className="entity-chip-btn"
                          onClick={() => {
                            if (snapshot.entities.some((e) => e.name === r.target)) {
                              setSelectedName(r.target);
                            }
                          }}
                        >
                          {r.target}
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="detail-box">
                <div className="detail-box-head">
                  Specs utilisant {activeEntity.name} ({referencingSpecs.length})
                </div>
                {referencingSpecs.length === 0 ? (
                  <p className="muted-text">Aucune spec liée.</p>
                ) : (
                  <div className="linked-specs-list">
                    {referencingSpecs.map((s) => (
                      <button
                        key={s.id}
                        className="linked-spec-row"
                        onClick={() => onJumpToSpec(s.id)}
                      >
                        <span className="spec-id-pill">{s.id}</span>
                        <span className="linked-spec-title">{s.title}</span>
                        <ArrowUpRight size={13} />
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </div>
        ) : (
          <div className="empty-state">Sélectionnez ou créez une entité structurelle.</div>
        )}
      </section>
    </div>
  );
}
