import { useEffect, useMemo, useState } from 'react';
import {
  Search,
  Plus,
  ArrowLeft,
  ChevronRight,
  Edit3,
  Save,
  Trash2,
  X,
  Link2,
  Box,
  History,
  ShieldCheck,
  CheckSquare,
  AlertTriangle,
  Wand2,
  ArrowUpRight,
} from 'lucide-react';
import type {
  AiConfig,
  CheckFinding,
  GitRef,
  ProjectSnapshot,
  SpecItem,
  SpecStatus,
} from '../types/spec';
import { SPEC_STATUSES } from '../types/spec';
import { SpecStatusBadge } from './SpecTags';
import { InlineAiBar } from './InlineAiBar';
import { buildReferenceIndex, RefChip, RichSpecText } from './RichSpecText';
import { api } from '../lib/apiClient';

interface SpecsWorkspaceProps {
  projectId: string;
  snapshot: ProjectSnapshot;
  isReadOnly: boolean;
  aiConfig: AiConfig;
  initialSpecId?: string | null;
  findingsBySpec: Map<string, CheckFinding[]>;
  onDismissFinding: (findingId: string) => Promise<void>;
  onJumpToEntity: (entityName: string) => void;
  onSpecsChanged: () => Promise<void>;
  onOpenAiSettings: () => void;
}

export function SpecsWorkspace({
  projectId,
  snapshot,
  isReadOnly,
  aiConfig,
  initialSpecId,
  findingsBySpec,
  onDismissFinding,
  onJumpToEntity,
  onSpecsChanged,
  onOpenAiSettings,
}: SpecsWorkspaceProps) {
  const [selectedId, setSelectedId] = useState<string>(
    initialSpecId || snapshot.specs[0]?.id || ''
  );
  const [navStack, setNavStack] = useState<string[]>([]);
  const [search, setSearch] = useState('');
  const [moduleFilter, setModuleFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<string>('ALL');

  const [editing, setEditing] = useState(false);
  const [creatingNew, setCreatingNew] = useState(false);
  const [draft, setDraft] = useState<SpecItem | null>(null);
  const [saving, setSaving] = useState(false);
  const [saveError, setSaveError] = useState<string | null>(null);

  const [showHistory, setShowHistory] = useState(false);
  const [fileHistory, setFileHistory] = useState<Omit<GitRef, 'tags'>[]>([]);
  const [showAi, setShowAi] = useState(false);

  useEffect(() => {
    if (initialSpecId && snapshot.specs.some((s) => s.id === initialSpecId)) {
      setSelectedId(initialSpecId);
      setEditing(false);
      setCreatingNew(false);
    } else if (!snapshot.specs.some((s) => s.id === selectedId) && snapshot.specs.length > 0) {
      setSelectedId(snapshot.specs[0].id);
    }
  }, [initialSpecId, snapshot.specs]);

  const specById = useMemo(
    () => new Map(snapshot.specs.map((s) => [s.id, s])),
    [snapshot.specs]
  );

  const refIndex = useMemo(() => buildReferenceIndex(snapshot), [snapshot]);

  // Reverse dependencies
  const impactedByMap = useMemo(() => {
    const map = new Map<string, string[]>();
    for (const s of snapshot.specs) {
      for (const dep of s.dependencies || []) {
        const list = map.get(dep) || [];
        list.push(s.id);
        map.set(dep, list);
      }
    }
    return map;
  }, [snapshot.specs]);

  const filteredSpecs = useMemo(() => {
    const q = search.trim().toLowerCase();
    return snapshot.specs.filter((s) => {
      if (moduleFilter !== 'ALL' && s.moduleId !== moduleFilter) return false;
      if (statusFilter !== 'ALL' && s.status !== statusFilter) return false;
      if (q) {
        const hay = `${s.id} ${s.subModule} ${s.title} ${s.description} ${(s.entities || []).join(' ')}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [snapshot.specs, search, moduleFilter, statusFilter]);

  const activeSpec = specById.get(selectedId) || filteredSpecs[0] || null;

  useEffect(() => {
    if (!showHistory || !activeSpec) return;
    api
      .getFileHistory(projectId, `specs/${activeSpec.id}.yaml`)
      .then((res) => setFileHistory(res.commits))
      .catch(() => setFileHistory([]));
  }, [showHistory, activeSpec?.id, projectId]);

  const handleSelectDirect = (id: string) => {
    setNavStack([]);
    setSelectedId(id);
    setEditing(false);
    setCreatingNew(false);
    setShowHistory(false);
    setSaveError(null);
  };

  // Dependency navigation with back-stack!
  const handleJumpDependency = (targetId: string) => {
    if (!specById.has(targetId) || !activeSpec || targetId === activeSpec.id) return;
    setNavStack((prev) => [...prev, activeSpec.id]);
    setSelectedId(targetId);
    setEditing(false);
    setCreatingNew(false);
    setShowHistory(false);
  };

  const handleGoBack = () => {
    if (navStack.length === 0) return;
    const prevId = navStack[navStack.length - 1];
    setNavStack((prev) => prev.slice(0, -1));
    setSelectedId(prevId);
    setEditing(false);
  };

  const handleJumpBreadcrumb = (idx: number) => {
    const targetId = navStack[idx];
    setNavStack((prev) => prev.slice(0, idx));
    setSelectedId(targetId);
    setEditing(false);
  };

  const startEdit = () => {
    if (!activeSpec || isReadOnly) return;
    setDraft({
      ...activeSpec,
      businessRules: [...(activeSpec.businessRules || [])],
      acceptanceCriteria: [...(activeSpec.acceptanceCriteria || [])],
      entities: [...(activeSpec.entities || [])],
      dependencies: [...(activeSpec.dependencies || [])],
    });
    setEditing(true);
    setCreatingNew(false);
    setSaveError(null);
  };

  const startCreate = () => {
    if (isReadOnly) return;
    const defaultMod = snapshot.meta.modules[0];
    const prefix = defaultMod?.code || 'SPEC';
    const existingNums = snapshot.specs
      .filter((s) => s.id.startsWith(`${prefix}-`))
      .map((s) => Number(s.id.split('-')[1]) || 0);
    const nextNum = String((existingNums.length ? Math.max(...existingNums) : 0) + 1).padStart(2, '0');
    setDraft({
      id: `${prefix}-${nextNum}`,
      moduleId: defaultMod?.id || 'core',
      subModule: '',
      title: '',
      description: '',
      status: 'New',
      businessRules: [],
      acceptanceCriteria: [],
      entities: [],
      dependencies: [],
      notes: '',
    });
    setCreatingNew(true);
    setEditing(true);
    setSaveError(null);
  };

  const handleSave = async () => {
    if (!draft) return;
    if (!draft.id.trim() || !draft.title.trim()) {
      setSaveError("L'ID et le titre sont obligatoires.");
      return;
    }
    setSaving(true);
    setSaveError(null);
    try {
      await api.saveSpec(projectId, draft);
      await onSpecsChanged();
      setSelectedId(draft.id);
      setEditing(false);
      setCreatingNew(false);
    } catch (e) {
      setSaveError(e instanceof Error ? e.message : String(e));
    } finally {
      setSaving(false);
    }
  };

  const handleDelete = async () => {
    if (!activeSpec || isReadOnly) return;
    if (!window.confirm(`Supprimer définitivement la spec ${activeSpec.id} ?`)) return;
    await api.deleteSpec(projectId, activeSpec.id);
    await onSpecsChanged();
    setEditing(false);
  };

  const handleQuickStatusChange = async (newStatus: SpecStatus) => {
    if (!activeSpec || isReadOnly || newStatus === activeSpec.status) return;
    await api.saveSpec(projectId, { ...activeSpec, status: newStatus });
    await onSpecsChanged();
  };

  const applyAiToSpec = async (aiResult: Record<string, unknown>) => {
    const base: SpecItem =
      editing && draft
        ? { ...draft }
        : activeSpec
        ? {
            ...activeSpec,
            businessRules: [...(activeSpec.businessRules || [])],
            acceptanceCriteria: [...(activeSpec.acceptanceCriteria || [])],
            entities: [...(activeSpec.entities || [])],
            dependencies: [...(activeSpec.dependencies || [])],
          }
        : {
            id: 'SPEC-01',
            moduleId: snapshot.meta.modules[0]?.id || 'core',
            subModule: '',
            title: '',
            description: '',
            status: 'New',
            businessRules: [],
            acceptanceCriteria: [],
            entities: [],
            dependencies: [],
          };

    if (typeof aiResult.title === 'string' && (!base.title || creatingNew)) {
      base.title = aiResult.title;
    }
    if (typeof aiResult.description === 'string' && aiResult.description) {
      base.description = aiResult.description;
    }
    if (Array.isArray(aiResult.businessRules)) {
      base.businessRules = [
        ...new Set([...base.businessRules, ...aiResult.businessRules.map(String)]),
      ];
    }
    if (Array.isArray(aiResult.acceptanceCriteria)) {
      base.acceptanceCriteria = [
        ...new Set([...base.acceptanceCriteria, ...aiResult.acceptanceCriteria.map(String)]),
      ];
    }
    if (Array.isArray(aiResult.entities)) {
      base.entities = [...new Set([...base.entities, ...aiResult.entities.map(String)])];
    }
    if (Array.isArray(aiResult.dependencies)) {
      base.dependencies = [
        ...new Set([
          ...base.dependencies,
          ...aiResult.dependencies.map(String).filter((d) => d !== base.id),
        ]),
      ];
    }

    setDraft(base);
    setEditing(true);
  };

  const moduleNameMap = useMemo(
    () => new Map(snapshot.meta.modules.map((m) => [m.id, m.name])),
    [snapshot.meta.modules]
  );

  // KPI counts for compact strip
  const counts = useMemo(() => {
    const total = snapshot.specs.length;
    const is = (st: SpecStatus) => snapshot.specs.filter((s) => s.status === st).length;
    return {
      total,
      newCount: is('New'),
      validated: is('Validated'),
      underReview: is('Under Review'),
      implemented: is('Implemented'),
      tested: is('Tested'),
      released: is('Released'),
    };
  }, [snapshot.specs]);

  const impactedBy = activeSpec ? impactedByMap.get(activeSpec.id) || [] : [];
  const activeFindings = activeSpec ? findingsBySpec.get(activeSpec.id) || [] : [];

  return (
    <div className="workspace-stack">
      {/* Interactive Lifecycle Ribbon OR Dependency Back-Navigation Trail */}
      {navStack.length > 0 ? (
        <div className="dep-trail-bar">
          <div className="dep-trail-left">
            <button className="btn-back-dep" onClick={handleGoBack}>
              <ArrowLeft size={14} /> Retour à {navStack[navStack.length - 1]}
            </button>
            <div className="dep-breadcrumbs">
              {navStack.map((id, i) => (
                <span key={`${id}-${i}`} className="dep-crumb-wrap">
                  <button className="dep-crumb" onClick={() => handleJumpBreadcrumb(i)}>
                    {id}
                  </button>
                  <ChevronRight size={13} />
                </span>
              ))}
              <strong className="dep-crumb-current">{activeSpec?.id}</strong>
            </div>
          </div>
          <button className="btn-ghost-sm" onClick={() => setNavStack([])}>
            Effacer le fil
          </button>
        </div>
      ) : (
        <div className="lifecycle-ribbon">
          <div className="lifecycle-ribbon-items">
            <button
              type="button"
              className={`lifecycle-chip ${statusFilter === 'ALL' ? 'active' : ''}`}
              onClick={() => setStatusFilter('ALL')}
            >
              <span className="lifecycle-count">{counts.total}</span>
              <span>Toutes</span>
            </button>
            {(
              [
                { status: 'New', count: counts.newCount, key: 'new' },
                { status: 'Validated', count: counts.validated, key: 'validated' },
                { status: 'Under Review', count: counts.underReview, key: 'review' },
                { status: 'Implemented', count: counts.implemented, key: 'implemented' },
                { status: 'Tested', count: counts.tested, key: 'tested' },
                { status: 'Released', count: counts.released, key: 'released' },
              ] as const
            ).map((item) => (
              <button
                key={item.status}
                type="button"
                className={`lifecycle-chip ${statusFilter === item.status ? 'active' : ''}`}
                onClick={() =>
                  setStatusFilter((cur) => (cur === item.status ? 'ALL' : item.status))
                }
                title={`Filtrer par statut ${item.status}`}
              >
                <span className={`lifecycle-dot seg-${item.key}`} aria-hidden="true" />
                <span className="lifecycle-count">{item.count}</span>
                <span>{item.status}</span>
              </button>
            ))}
          </div>
          {counts.total > 0 && (
            <div
              className="lifecycle-track"
              role="img"
              aria-label={`Répartition des ${counts.total} spécifications par statut`}
            >
              {counts.released > 0 && (
                <span
                  className="lifecycle-seg seg-released"
                  style={{ flexGrow: counts.released }}
                  title={`Released : ${counts.released}`}
                />
              )}
              {counts.tested > 0 && (
                <span
                  className="lifecycle-seg seg-tested"
                  style={{ flexGrow: counts.tested }}
                  title={`Tested : ${counts.tested}`}
                />
              )}
              {counts.implemented > 0 && (
                <span
                  className="lifecycle-seg seg-implemented"
                  style={{ flexGrow: counts.implemented }}
                  title={`Implemented : ${counts.implemented}`}
                />
              )}
              {counts.validated > 0 && (
                <span
                  className="lifecycle-seg seg-validated"
                  style={{ flexGrow: counts.validated }}
                  title={`Validated : ${counts.validated}`}
                />
              )}
              {counts.underReview > 0 && (
                <span
                  className="lifecycle-seg seg-review"
                  style={{ flexGrow: counts.underReview }}
                  title={`Under Review : ${counts.underReview}`}
                />
              )}
              {counts.newCount > 0 && (
                <span
                  className="lifecycle-seg seg-new"
                  style={{ flexGrow: counts.newCount }}
                  title={`New : ${counts.newCount}`}
                />
              )}
            </div>
          )}
        </div>
      )}

      {/* Master-Detail Split Layout */}
      <div className="master-detail-grid">
        {/* LEFT MASTER PANE */}
        <section className="master-pane">
          <div className="master-toolbar">
            <div className="search-box">
              <Search size={15} />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Rechercher ID, titre, entité..."
              />
            </div>
            {!isReadOnly && (
              <button className="btn-primary-sm" onClick={startCreate}>
                <Plus size={14} /> Nouvelle spec
              </button>
            )}
          </div>

          <div className="master-filters">
            <select value={moduleFilter} onChange={(e) => setModuleFilter(e.target.value)}>
              <option value="ALL">Module : Tous</option>
              {snapshot.meta.modules.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.code} — {m.name}
                </option>
              ))}
            </select>
            <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
              <option value="ALL">Statut : Tous</option>
              {SPEC_STATUSES.map((st) => (
                <option key={st} value={st}>
                  {st}
                </option>
              ))}
            </select>
          </div>

          <div className="master-list">
            {filteredSpecs.length === 0 ? (
              <div className="empty-state">Aucune spec ne correspond aux filtres.</div>
            ) : (
              filteredSpecs.map((s) => {
                const warnList = findingsBySpec.get(s.id) || [];
                const hasError = warnList.some((w) => w.severity === 'error');
                return (
                  <button
                    key={s.id}
                    className={`master-item ${activeSpec?.id === s.id && !creatingNew ? 'active' : ''}`}
                    onClick={() => handleSelectDirect(s.id)}
                  >
                    <div className="master-item-top">
                      <span className="spec-id-pill">{s.id}</span>
                      <div className="master-item-badges">
                        {warnList.length > 0 && (
                          <span
                            className={`spec-warn-badge ${hasError ? 'spec-warn-error' : ''}`}
                            title={`${warnList.length} alerte(s) de vérification IA`}
                          >
                            <AlertTriangle size={11} /> {warnList.length}
                          </span>
                        )}
                        <SpecStatusBadge status={s.status} />
                      </div>
                    </div>
                    <div className="master-item-title">{s.title}</div>
                    <div className="master-item-sub">
                      {moduleNameMap.get(s.moduleId) || s.moduleId} › {s.subModule || 'Général'}
                    </div>
                  </button>
                );
              })
            )}
          </div>
        </section>

        {/* RIGHT DETAIL / EDITOR PANE */}
        <section className="detail-pane">
          {editing && draft ? (
            <div className="editor-stack">
              <div className="detail-head">
                <h2>{creatingNew ? 'Nouvelle Spécification' : `Édition — ${draft.id}`}</h2>
                <div className="detail-actions">
                  <button
                    type="button"
                    className={`btn-ai-icon ${showAi ? 'active' : ''}`}
                    onClick={() => setShowAi((v) => !v)}
                    title={showAi ? "Masquer l'assistant" : "Ouvrir l'assistant de rédaction"}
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

              {saveError && <div className="inline-ai-error">{saveError}</div>}

              {!creatingNew &&
                activeSpec &&
                activeSpec.status !== 'New' &&
                activeSpec.status !== 'Under Review' &&
                draft.status === activeSpec.status && (
                  <div className="revalidate-hint">
                    <AlertTriangle size={15} />
                    <span>
                      Cette spec est actuellement <strong>{activeSpec.status}</strong>. Si son comportement change, passez-la en{' '}
                      <strong>Under Review</strong> pour revalidation client.
                    </span>
                    <button
                      className="btn-ghost-sm"
                      onClick={() => setDraft({ ...draft, status: 'Under Review' })}
                    >
                      Passer en Under Review
                    </button>
                  </div>
                )}

              {showAi && (
                <InlineAiBar
                  mode="spec"
                  aiConfig={aiConfig}
                  context={{
                    project: snapshot.meta.name,
                    currentDraft: draft,
                    availableEntities: snapshot.entities.map((e) => e.name),
                    existingSpecIds: snapshot.specs.map((s) => `${s.id}: ${s.title}`).slice(0, 40),
                  }}
                  quickActions={[
                    {
                      label: 'Rédiger règles & critères',
                      prompt: `Rédige des règles de gestion formelles (RG-...) et critères d'acceptation (Étant donné/Lorsque/Alors) pour la spec "${draft.title || draft.id}".`,
                    },
                    {
                      label: 'Détecter entités & dépendances',
                      prompt: `Identifie les entités du modèle et les specs dépendantes liées à "${draft.title}: ${draft.description}".`,
                    },
                  ]}
                  onApply={applyAiToSpec}
                  onOpenSettings={onOpenAiSettings}
                  onClose={() => setShowAi(false)}
                />
              )}

              <div className="form-grid-3">
                <label>
                  <span>ID *</span>
                  <input
                    type="text"
                    value={draft.id}
                    disabled={!creatingNew}
                    onChange={(e) => setDraft({ ...draft, id: e.target.value.toUpperCase() })}
                  />
                </label>
                <label>
                  <span>Module</span>
                  <select
                    value={draft.moduleId}
                    onChange={(e) => {
                      const nextModuleId = e.target.value;
                      if (creatingNew) {
                        const mod = snapshot.meta.modules.find((m) => m.id === nextModuleId);
                        const prefix = mod?.code || 'SPEC';
                        const existingNums = snapshot.specs
                          .filter((s) => s.id.startsWith(`${prefix}-`))
                          .map((s) => Number(s.id.split('-')[1]) || 0);
                        const nextNum = String(
                          (existingNums.length ? Math.max(...existingNums) : 0) + 1
                        ).padStart(2, '0');
                        setDraft({ ...draft, moduleId: nextModuleId, id: `${prefix}-${nextNum}` });
                      } else {
                        setDraft({ ...draft, moduleId: nextModuleId });
                      }
                    }}
                  >
                    {snapshot.meta.modules.map((m) => (
                      <option key={m.id} value={m.id}>
                        {m.code} — {m.name}
                      </option>
                    ))}
                  </select>
                </label>
                <label>
                  <span>Sous-module</span>
                  <input
                    type="text"
                    value={draft.subModule}
                    onChange={(e) => setDraft({ ...draft, subModule: e.target.value })}
                    placeholder="ex: Contrats, Création projet..."
                  />
                </label>
              </div>

              <label className="form-field">
                <span>Intitulé de la fonctionnalité *</span>
                <input
                  type="text"
                  value={draft.title}
                  onChange={(e) => setDraft({ ...draft, title: e.target.value })}
                />
              </label>

              {/* Single Lifecycle Status Editor */}
              <div className="tag-editor-box">
                <div className="tag-editor-title">
                  Statut (New → Validated → Implemented → Tested → Released · ou Under Review si modifiée)
                </div>
                <select
                  value={draft.status}
                  onChange={(e) => setDraft({ ...draft, status: e.target.value as SpecStatus })}
                >
                  <option value="New">New — Créée, jamais validée</option>
                  <option value="Validated">Validated — Validée par le client</option>
                  <option value="Under Review">Under Review — Modifiée, revalidation requise</option>
                  <option value="Implemented">Implemented — Implémentée</option>
                  <option value="Tested">Tested — Testée</option>
                  <option value="Released">Released — Livrée en production</option>
                </select>
              </div>

              <label className="form-field">
                <span>Description fonctionnelle (ce que fait le système et comment il se comporte)</span>
                <textarea
                  rows={3}
                  value={draft.description}
                  onChange={(e) => setDraft({ ...draft, description: e.target.value })}
                />
              </label>

              <div className="form-grid-2">
                <label className="form-field">
                  <span>Règles de gestion (1 par ligne)</span>
                  <textarea
                    rows={4}
                    value={(draft.businessRules || []).join('\n')}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        businessRules: e.target.value
                          .split('\n')
                          .map((l) => l.trim())
                          .filter(Boolean),
                      })
                    }
                    placeholder="RG-01 : ..."
                  />
                </label>
                <label className="form-field">
                  <span>Critères d'acceptation (1 par ligne)</span>
                  <textarea
                    rows={4}
                    value={(draft.acceptanceCriteria || []).join('\n')}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        acceptanceCriteria: e.target.value
                          .split('\n')
                          .map((l) => l.trim())
                          .filter(Boolean),
                      })
                    }
                    placeholder="Étant donné..., lorsque..., alors..."
                  />
                </label>
              </div>

              <div className="form-grid-2">
                <label className="form-field">
                  <span>Entités concernées (séparées par virgule)</span>
                  <input
                    type="text"
                    value={(draft.entities || []).join(', ')}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        entities: e.target.value
                          .split(',')
                          .map((x) => x.trim())
                          .filter(Boolean),
                      })
                    }
                    placeholder="Contrat, Puits, Projet"
                  />
                </label>
                <label className="form-field">
                  <span>Dépendances Specs (IDs séparés par virgule)</span>
                  <input
                    type="text"
                    value={(draft.dependencies || []).join(', ')}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        dependencies: e.target.value
                          .split(',')
                          .map((x) => x.trim().toUpperCase())
                          .filter(Boolean),
                      })
                    }
                    placeholder="REF-02, REF-09"
                  />
                </label>
              </div>

              <label className="form-field">
                <span>Notes comportementales / précisions</span>
                <input
                  type="text"
                  value={draft.notes || ''}
                  onChange={(e) => setDraft({ ...draft, notes: e.target.value })}
                />
              </label>
            </div>
          ) : activeSpec ? (
            <div className="detail-stack">
              <div className="detail-head">
                <div>
                  <div className="detail-meta-row">
                    <span className="spec-id-pill spec-id-lg">{activeSpec.id}</span>
                    <span className="muted-text">
                      {moduleNameMap.get(activeSpec.moduleId) || activeSpec.moduleId} ›{' '}
                      {activeSpec.subModule}
                    </span>
                  </div>
                  <h2 className="detail-title">{activeSpec.title}</h2>
                </div>
                <div className="detail-actions">
                  <button
                    className="btn-ghost-sm"
                    onClick={() => setShowHistory((v) => !v)}
                    title="Historique Git de cette spec"
                  >
                    <History size={14} /> Historique
                  </button>
                  {!isReadOnly && (
                    <>
                      <button
                        className={`btn-ai-icon ${showAi ? 'active' : ''}`}
                        onClick={() => setShowAi((v) => !v)}
                        title={showAi ? "Masquer l'assistant" : "Ouvrir l'assistant de rédaction"}
                      >
                        <Wand2 size={14} />
                      </button>
                      <button className="btn-secondary-sm" onClick={startEdit}>
                        <Edit3 size={14} /> Modifier
                      </button>
                      <button className="btn-danger-sm" onClick={handleDelete} title="Supprimer">
                        <Trash2 size={14} />
                      </button>
                    </>
                  )}
                </div>
              </div>

              <div className="status-row-inline">
                {isReadOnly ? (
                  <SpecStatusBadge status={activeSpec.status} />
                ) : (
                  <label
                    className={`status-select-pill ${
                      activeSpec.status === 'Validated'
                        ? 'tag-validated'
                        : activeSpec.status === 'Under Review'
                        ? 'tag-review'
                        : activeSpec.status === 'Implemented'
                        ? 'tag-implemented'
                        : activeSpec.status === 'Tested'
                        ? 'tag-tested'
                        : activeSpec.status === 'Released'
                        ? 'tag-released'
                        : 'tag-new'
                    }`}
                    title="Changer le statut de la spécification"
                  >
                    <span className="tag-dot" aria-hidden="true" />
                    <select
                      className="status-quick-select"
                      value={activeSpec.status}
                      onChange={(e) => handleQuickStatusChange(e.target.value as SpecStatus)}
                      aria-label="Statut de la spécification"
                    >
                      {SPEC_STATUSES.map((st) => (
                        <option key={st} value={st}>
                          {st}
                        </option>
                      ))}
                    </select>
                  </label>
                )}
              </div>

              {activeFindings.length > 0 && (
                <div className="spec-findings-panel">
                  <div className="detail-box-head" style={{ color: 'var(--amber)' }}>
                    <AlertTriangle size={14} /> Alertes Check IA ({activeFindings.length})
                  </div>
                  <div className="check-findings-list">
                    {activeFindings.map((f) => (
                      <div key={f.id} className={`check-finding check-sev-${f.severity}`}>
                        <div className="check-finding-head">
                          <span className="check-cat-pill">{f.category}</span>
                          <button
                            className="icon-btn"
                            onClick={() => onDismissFinding(f.id)}
                            title="Effacer cette alerte"
                          >
                            <X size={13} />
                          </button>
                        </div>
                        <div className="check-finding-msg">
                          <RichSpecText
                            text={f.message}
                            index={refIndex}
                            onJumpToSpec={handleJumpDependency}
                          />
                        </div>
                        {f.suggestion && (
                          <div className="check-finding-sug">
                            <strong>Suggestion :</strong>{' '}
                            <RichSpecText
                              text={f.suggestion}
                              index={refIndex}
                              onJumpToSpec={handleJumpDependency}
                            />
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Inline AI Assistant (toggled via icon) */}
              {showAi && (
                <InlineAiBar
                  mode="spec"
                  aiConfig={aiConfig}
                  disabled={isReadOnly}
                  context={{
                    project: snapshot.meta.name,
                    spec: activeSpec,
                    availableEntities: snapshot.entities.map((e) => e.name),
                    existingSpecIds: snapshot.specs.map((s) => `${s.id}: ${s.title}`).slice(0, 40),
                  }}
                  quickActions={[
                    {
                      label: 'Enrichir règles & critères',
                      prompt: `Propose des règles de gestion et critères d'acceptation précis pour la spec ${activeSpec.id} (${activeSpec.title}).`,
                    },
                    {
                      label: 'Vérifier entités & dépendances',
                      prompt: `Vérifie quelles entités et autres specs sont liées ou impactées par ${activeSpec.id}.`,
                    },
                  ]}
                  onApply={applyAiToSpec}
                  onOpenSettings={onOpenAiSettings}
                  onClose={() => setShowAi(false)}
                />
              )}

              <div className="detail-section">
                <h3>Comportement attendu</h3>
                <p className="detail-desc">
                  <RichSpecText
                    text={activeSpec.description}
                    index={refIndex}
                    onJumpToSpec={handleJumpDependency}
                  />
                </p>
                {activeSpec.notes && (
                  <div className="detail-note">
                    <strong>Précision :</strong>{' '}
                    <RichSpecText
                      text={activeSpec.notes}
                      index={refIndex}
                      onJumpToSpec={handleJumpDependency}
                    />
                  </div>
                )}
              </div>

              <div className="detail-two-col">
                <div className="detail-box">
                  <div className="detail-box-head">
                    <ShieldCheck size={14} /> Règles de gestion
                  </div>
                  {activeSpec.businessRules?.length ? (
                    <ul className="clean-list">
                      {activeSpec.businessRules.map((r, i) => (
                        <li key={i}>
                          <RichSpecText
                            text={r}
                            index={refIndex}
                            onJumpToSpec={handleJumpDependency}
                          />
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <p className="muted-text">Aucune règle formelle saisie.</p>
                  )}
                </div>

                <div className="detail-box">
                  <div className="detail-box-head">
                    <CheckSquare size={14} /> Critères d'acceptation
                  </div>
                  {activeSpec.acceptanceCriteria?.length ? (
                    <ul className="clean-list">
                      {activeSpec.acceptanceCriteria.map((c, i) => (
                        <li key={i}>
                          <RichSpecText
                            text={c}
                            index={refIndex}
                            onJumpToSpec={handleJumpDependency}
                          />
                        </li>
                      ))}
                    </ul>
                  ) : (
                    <p className="muted-text">Aucun critère d'acceptation saisi.</p>
                  )}
                </div>
              </div>

              {/* Entities & Clickable Dependencies with Back-Navigation */}
              <div className="detail-links-panel">
                <div className="link-group">
                  <span className="link-group-label">
                    <Box size={14} /> Entités :
                  </span>
                  {activeSpec.entities?.length ? (
                    activeSpec.entities.map((ent) => (
                      <button
                        key={ent}
                        className="entity-chip-btn"
                        onClick={() => onJumpToEntity(ent)}
                      >
                        {ent}
                      </button>
                    ))
                  ) : (
                    <span className="muted-text">Aucune</span>
                  )}
                </div>

                <div className="link-group">
                  <span className="link-group-label">
                    <Link2 size={14} /> Dépend de :
                  </span>
                  {activeSpec.dependencies?.length ? (
                    activeSpec.dependencies.map((dep) => (
                      <RefChip
                        key={dep}
                        code={dep}
                        index={refIndex}
                        onJumpToSpec={handleJumpDependency}
                        className="dep-chip-btn"
                      />
                    ))
                  ) : (
                    <span className="muted-text">Aucune</span>
                  )}
                </div>

                {impactedBy.length > 0 && (
                  <div className="link-group">
                    <span className="link-group-label">Impacte :</span>
                    {impactedBy.map((imp) => (
                      <RefChip
                        key={imp}
                        code={imp}
                        index={refIndex}
                        onJumpToSpec={handleJumpDependency}
                        className="dep-chip-btn dep-chip-impact"
                      />
                    ))}
                  </div>
                )}
              </div>

              {showHistory && (
                <div className="detail-box">
                  <div className="detail-box-head">
                    <History size={14} /> Historique Git (`specs/{activeSpec.id}.yaml`)
                  </div>
                  {fileHistory.length === 0 ? (
                    <p className="muted-text">Fichier non encore committé dans Git.</p>
                  ) : (
                    <ul className="history-list">
                      {fileHistory.map((c) => (
                        <li key={c.ref}>
                          <code>{c.shortHash}</code>
                          <span>{c.message}</span>
                          <span className="muted-text">{c.date}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </div>
          ) : (
            <div className="empty-state">Sélectionnez ou créez une spécification.</div>
          )}
        </section>
      </div>
    </div>
  );
}
