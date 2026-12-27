import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  FileText,
  Box,
  GitCompare,
  FolderGit2,
  ShieldCheck,
  Settings,
  Plus,
  GitBranch,
  RefreshCw,
  Upload,
  Printer,
  FileDown,
  History,
  Loader2,
  Sun,
  Moon,
  MessageSquareText,
  FolderOpen,
  BookOpen,
} from 'lucide-react';
import type {
  AiConfig,
  CheckFinding,
  CheckReport,
  GitRef,
  GitStatus,
  ProjectRegistryEntry,
  ProjectSnapshot,
} from './types/spec';
import { api } from './lib/apiClient';
import { exportSnapshotToDocx } from './lib/exportDocx';
import { SpecsWorkspace } from './components/SpecsWorkspace';
import { EntityStudioView } from './components/EntityStudioView';
import { CompareView } from './components/CompareView';
import { CheckView } from './components/CheckView';
import { GitAndDocsView } from './components/GitAndDocsView';
import { ProjectReferenceView } from './components/ProjectReferenceView';
import { GlobalAiChat } from './components/GlobalAiChat';
import { AiSettingsModal, CommitModal, NewProjectModal } from './components/Modals';
import { PrintDocument } from './components/PrintDocument';

type Tab = 'specs' | 'entities' | 'project' | 'compare' | 'check' | 'git';

const AI_STORAGE_KEY = 'spec-studio-ai-config';
const THEME_STORAGE_KEY = 'spec-studio-theme';

function loadAiConfig(): AiConfig {
  try {
    const raw = localStorage.getItem(AI_STORAGE_KEY);
    if (raw) return JSON.parse(raw);
  } catch {
    // ignore
  }
  return {
    provider: 'gemini',
    apiKey: '',
    model: 'gemini-2.5-flash',
    baseUrl: '',
  };
}

export function App() {
  const [projects, setProjects] = useState<ProjectRegistryEntry[]>([]);
  const [activeProjectId, setActiveProjectId] = useState<string>('');
  const [activeRef, setActiveRef] = useState<string>('WORKING');
  const [snapshot, setSnapshot] = useState<ProjectSnapshot | null>(null);
  const [gitStatus, setGitStatus] = useState<GitStatus | null>(null);
  const [gitRefs, setGitRefs] = useState<GitRef[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [tab, setTab] = useState<Tab>('specs');
  const [jumpSpecId, setJumpSpecId] = useState<string | null>(null);
  const [jumpEntityName, setJumpEntityName] = useState<string | null>(null);

  const [showNewProject, setShowNewProject] = useState(false);
  const [showCommitModal, setShowCommitModal] = useState(false);
  const [showAiModal, setShowAiModal] = useState(false);
  const [showGlobalChat, setShowGlobalChat] = useState(false);
  const [checkReport, setCheckReport] = useState<CheckReport | null>(null);
  const [checkingAi, setCheckingAi] = useState(false);
  const [checkError, setCheckError] = useState<string | null>(null);
  const [pulling, setPulling] = useState(false);
  const [exportingDocx, setExportingDocx] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  const [aiConfig, setAiConfig] = useState<AiConfig>(loadAiConfig);
  const [theme, setTheme] = useState<'dark' | 'light'>(() => {
    const saved = localStorage.getItem(THEME_STORAGE_KEY);
    return saved === 'dark' ? 'dark' : 'light';
  });

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    localStorage.setItem(THEME_STORAGE_KEY, theme);
  }, [theme]);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 3500);
  };

  const refreshProjects = useCallback(async (selectId?: string) => {
    const { projects: list } = await api.listProjects();
    setProjects(list);
    if (selectId) {
      setActiveProjectId(selectId);
    } else if (list.length > 0 && !list.some((p) => p.id === activeProjectId)) {
      setActiveProjectId(list[0].id);
    }
  }, [activeProjectId]);

  const refreshActiveProject = useCallback(
    async (projId = activeProjectId, ref = activeRef) => {
      if (!projId) return;
      setLoading(true);
      setError(null);
      try {
        const [snap, status, { refs }, chk] = await Promise.all([
          api.getSnapshot(projId, ref),
          api.getGitStatus(projId),
          api.getGitRefs(projId),
          api.getCheckReport(projId).catch(() => ({ report: null })),
        ]);
        setSnapshot(snap);
        setGitStatus(status);
        setGitRefs(refs);
        setCheckReport(chk.report);
      } catch (e) {
        setError(e instanceof Error ? e.message : String(e));
      } finally {
        setLoading(false);
      }
    },
    [activeProjectId, activeRef]
  );

  useEffect(() => {
    refreshProjects().catch((e) => setError(String(e)));
  }, []);

  useEffect(() => {
    if (activeProjectId) {
      refreshActiveProject(activeProjectId, activeRef);
      api
        .getCheckReport(activeProjectId)
        .then((res) => setCheckReport(res.report))
        .catch(() => setCheckReport(null));
      setCheckError(null);
    }
  }, [activeProjectId, activeRef]);

  // Live auto-refresh when YAML files are edited via IDE or Antigravity Skills
  useEffect(() => {
    if (!activeProjectId || activeRef !== 'WORKING') return;
    return api.subscribeProjectChanges(activeProjectId, () => {
      refreshActiveProject(activeProjectId, 'WORKING');
    });
  }, [activeProjectId, activeRef, refreshActiveProject]);

  const activeProject = projects.find((p) => p.id === activeProjectId) || null;
  const isReadOnly = activeRef !== 'WORKING';

  const handlePull = async () => {
    if (!activeProjectId) return;
    setPulling(true);
    try {
      const res = await api.gitPull(activeProjectId);
      await refreshActiveProject();
      showToast(res.output || 'Git Pull effectué.');
    } catch (e) {
      showToast(`Erreur Pull : ${e instanceof Error ? e.message : String(e)}`);
    } finally {
      setPulling(false);
    }
  };

  const formatCurrentRefLabel = () => {
    if (activeRef === 'WORKING') {
      const head = gitRefs[0];
      const tag = head?.tags?.[0] ? ` (${head.tags[0]})` : '';
      return `Working Copy${tag}`;
    }
    const found = gitRefs.find((r) => r.ref === activeRef);
    if (!found) return activeRef;
    return `${found.tags.length ? `[${found.tags.join(', ')}] ` : ''}${found.shortHash}`;
  };

  const handleExportDocx = async () => {
    if (!snapshot) return;
    setExportingDocx(true);
    try {
      await exportSnapshotToDocx(snapshot, formatCurrentRefLabel());
    } finally {
      setExportingDocx(false);
    }
  };

  const saveAiConfig = (cfg: AiConfig) => {
    setAiConfig(cfg);
    localStorage.setItem(AI_STORAGE_KEY, JSON.stringify(cfg));
    showToast('Configuration IA enregistrée localement.');
  };

  const findingsBySpec = useMemo(() => {
    const map = new Map<string, CheckFinding[]>();
    for (const f of checkReport?.findings || []) {
      const list = map.get(f.specId) || [];
      list.push(f);
      map.set(f.specId, list);
    }
    return map;
  }, [checkReport]);

  const handleRunAiCheck = async () => {
    if (!activeProjectId) return;
    setCheckingAi(true);
    setCheckError(null);
    try {
      const res = await api.runAiCheck(activeProjectId, aiConfig);
      setCheckReport(res.report);
      showToast(`Vérification IA terminée (${res.report.findings.length} alerte(s)).`);
    } catch (e) {
      setCheckError(e instanceof Error ? e.message : String(e));
    } finally {
      setCheckingAi(false);
    }
  };

  const handleDismissFinding = async (findingId: string) => {
    if (!activeProjectId || !checkReport) return;
    const nextReport: CheckReport = {
      ...checkReport,
      findings: checkReport.findings.filter((f) => f.id !== findingId),
    };
    setCheckReport(nextReport);
    await api.saveCheckReport(activeProjectId, nextReport);
  };

  const handleClearCheckReport = async () => {
    if (!activeProjectId) return;
    await api.clearCheckReport(activeProjectId);
    setCheckReport(null);
    showToast('Alertes de vérification effacées.');
  };

  return (
    <>
      <div className="ide-shell no-print">
        {/* WORKBENCH LEFT RAIL */}
        <aside className="ide-rail">
          <div className="rail-brand" title="Spec Studio — Cahier de Spécification">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <rect x="3" y="3" width="18" height="18" rx="3" stroke="currentColor" strokeWidth="1.75" />
              <line x1="8" y1="3" x2="8" y2="21" stroke="currentColor" strokeWidth="1.75" />
              <line x1="11.5" y1="9" x2="17.5" y2="9" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" />
              <line x1="11.5" y1="13" x2="16" y2="13" stroke="currentColor" strokeWidth="1.75" strokeLinecap="round" />
              <circle cx="16.5" cy="16.5" r="1.5" fill="currentColor" />
            </svg>
          </div>

          <nav className="rail-nav">
            <button
              className={`rail-btn ${tab === 'specs' ? 'active' : ''}`}
              onClick={() => setTab('specs')}
              title="Spécifications Fonctionnelles"
            >
              <FileText size={19} />
              <span>Specs</span>
            </button>
            <button
              className={`rail-btn ${tab === 'entities' ? 'active' : ''}`}
              onClick={() => setTab('entities')}
              title="Entity Studio (Modèle Structurel)"
            >
              <Box size={19} />
              <span>Entities</span>
            </button>
            <button
              className={`rail-btn ${tab === 'project' ? 'active' : ''}`}
              onClick={() => setTab('project')}
              title="Référentiel Projet (Modules, Acteurs, Glossaire & Skills)"
            >
              <BookOpen size={19} />
              <span>Projet</span>
            </button>
            <button
              className={`rail-btn ${tab === 'compare' ? 'active' : ''}`}
              onClick={() => setTab('compare')}
              title="Comparateur Side-by-Side (Git)"
            >
              <GitCompare size={19} />
              <span>Compare</span>
            </button>
            <button
              className={`rail-btn ${tab === 'check' ? 'active' : ''}`}
              onClick={() => setTab('check')}
              title="Vérification IA (contradictions, manques, alertes)"
            >
              <ShieldCheck size={19} />
              <span>Check</span>
              {checkReport && checkReport.findings.length > 0 && (
                <span className="rail-dot rail-dot-warn">{checkReport.findings.length}</span>
              )}
            </button>
            <button
              className={`rail-btn ${tab === 'git' ? 'active' : ''}`}
              onClick={() => setTab('git')}
              title="Dépôt Git & Historique des versions"
            >
              <FolderGit2 size={19} />
              <span>Git</span>
              {gitStatus && gitStatus.changes.length > 0 && (
                <span className="rail-dot">{gitStatus.changes.length}</span>
              )}
            </button>
          </nav>

          <div className="rail-footer">
            <button
              className="rail-btn"
              onClick={() => setTheme((t) => (t === 'dark' ? 'light' : 'dark'))}
              title={theme === 'dark' ? 'Passer en mode clair' : 'Passer en mode sombre'}
            >
              {theme === 'dark' ? <Sun size={17} /> : <Moon size={17} />}
              <span>{theme === 'dark' ? 'Clair' : 'Sombre'}</span>
            </button>
            <button
              className="rail-btn"
              onClick={() => setShowAiModal(true)}
              title="Paramètres Assistant IA"
            >
              <Settings size={18} />
              <span>IA</span>
            </button>
          </div>
        </aside>

        {/* RIGHT WORKSPACE COLUMN */}
        <div className="ide-main">
          {/* SLIM HEADER BAR */}
          <header className="ide-topbar">
            <div className="topbar-left">
              <div className="project-picker">
                <FolderOpen size={14} className="picker-icon" />
                <select
                  value={activeProjectId}
                  onChange={(e) => {
                    if (e.target.value === '__NEW__') {
                      setShowNewProject(true);
                    } else {
                      setActiveProjectId(e.target.value);
                      setActiveRef('WORKING');
                      setJumpSpecId(null);
                      setJumpEntityName(null);
                    }
                  }}
                  aria-label="Projet actif"
                >
                  {projects.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.name}
                    </option>
                  ))}
                  <option value="__NEW__">+ Nouveau projet (Git)...</option>
                </select>
                <button
                  className="icon-btn-subtle"
                  onClick={() => setShowNewProject(true)}
                  title="Créer ou cloner un projet"
                >
                  <Plus size={14} />
                </button>
              </div>

              <span className="topbar-divider" aria-hidden="true" />

              <div className="ref-picker">
                <History size={14} className="picker-icon" />
                <select
                  value={activeRef}
                  onChange={(e) => setActiveRef(e.target.value)}
                  aria-label="Version / Checkout Git"
                >
                  <option value="WORKING">Working Copy (Éditable)</option>
                  {gitRefs.map((r) => (
                    <option key={r.ref} value={r.ref}>
                      {r.tags.length ? `[${r.tags.join(', ')}] ` : ''}
                      {r.shortHash} — {r.message}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="topbar-right">
              {gitStatus && (
                <div className="git-bar">
                  <span className="branch-chip" title="Branche Git active">
                    <GitBranch size={13} /> {gitStatus.branch || 'no-git'}
                  </span>
                  <button
                    className="btn-topbar"
                    onClick={handlePull}
                    disabled={pulling || !gitStatus.remoteUrl}
                    title={
                      gitStatus.remoteUrl
                        ? `Git Pull (${gitStatus.remoteUrl})`
                        : 'Configurez un remote origin dans l’onglet Git'
                    }
                  >
                    <RefreshCw size={13} className={pulling ? 'spin' : ''} />
                    <span>Pull</span>
                  </button>
                  <button
                    className={`btn-topbar ${gitStatus.changes.length > 0 ? 'btn-topbar-accent' : ''}`}
                    onClick={() => setShowCommitModal(true)}
                  >
                    <Upload size={13} />
                    <span>Commit</span>
                    {gitStatus.changes.length > 0 && (
                      <span className="change-count">{gitStatus.changes.length}</span>
                    )}
                  </button>
                </div>
              )}

              <span className="topbar-divider" aria-hidden="true" />

              <div className="export-bar">
                <button
                  className={`btn-topbar btn-global-ai ${showGlobalChat ? 'active' : ''}`}
                  onClick={() => setShowGlobalChat((v) => !v)}
                  title="Ouvrir l'assistant projet (questions & notes de réunion)"
                >
                  <MessageSquareText size={13} />
                  <span>Assistant</span>
                </button>
                <button className="btn-topbar" onClick={() => window.print()} title="Imprimer / Exporter PDF">
                  <Printer size={13} />
                  <span>PDF</span>
                </button>
                <button
                  className="btn-topbar"
                  onClick={handleExportDocx}
                  disabled={exportingDocx || !snapshot}
                  title="Exporter en Word (.docx)"
                >
                  <FileDown size={13} />
                  <span>{exportingDocx ? 'Export...' : 'Word'}</span>
                </button>
              </div>
            </div>
          </header>

          {/* HISTORICAL READ-ONLY BANNER */}
          {isReadOnly && (
            <div className="readonly-banner">
              <span>
                Consultation d'un snapshot Git historique (<strong>{formatCurrentRefLabel()}</strong>) en lecture seule.
              </span>
              <button className="btn-primary-sm" onClick={() => setActiveRef('WORKING')}>
                Revenir au Working Copy
              </button>
            </div>
          )}

          {toast && <div className="toast-banner">{toast}</div>}

          {/* MAIN WORKSPACE + OPTIONAL GLOBAL AI CHAT DRAWER */}
          <div className="ide-workspace-row">
            <main className="ide-content">
              {error ? (
                <div className="inline-ai-error">{error}</div>
              ) : loading && !snapshot ? (
                <div className="empty-state">
                  <Loader2 size={20} className="spin" /> Chargement du projet...
                </div>
              ) : snapshot && activeProject && gitStatus ? (
                <>
                  {tab === 'specs' && (
                    <SpecsWorkspace
                      projectId={activeProject.id}
                      snapshot={snapshot}
                      isReadOnly={isReadOnly}
                      aiConfig={aiConfig}
                      initialSpecId={jumpSpecId}
                      findingsBySpec={findingsBySpec}
                      onDismissFinding={handleDismissFinding}
                      onJumpToEntity={(entName) => {
                        setJumpEntityName(entName);
                        setTab('entities');
                      }}
                      onSpecsChanged={() => refreshActiveProject()}
                      onOpenAiSettings={() => setShowAiModal(true)}
                    />
                  )}

                  {tab === 'entities' && (
                    <EntityStudioView
                      projectId={activeProject.id}
                      snapshot={snapshot}
                      isReadOnly={isReadOnly}
                      aiConfig={aiConfig}
                      initialEntityName={jumpEntityName}
                      onJumpToSpec={(specId) => {
                        setJumpSpecId(specId);
                        setTab('specs');
                      }}
                      onEntitiesChanged={() => refreshActiveProject()}
                      onOpenAiSettings={() => setShowAiModal(true)}
                    />
                  )}

                  {tab === 'project' && (
                    <ProjectReferenceView
                      projectId={activeProject.id}
                      snapshot={snapshot}
                      isReadOnly={isReadOnly}
                      onMetaChanged={async (msg) => {
                        await Promise.all([refreshActiveProject(), refreshProjects(activeProject.id)]);
                        if (msg) showToast(msg);
                      }}
                    />
                  )}

                  {tab === 'compare' && (
                    <CompareView
                      projectId={activeProject.id}
                      gitRefs={gitRefs}
                      hasUncommitted={gitStatus.changes.length > 0}
                    />
                  )}

                  {tab === 'check' && (
                    <CheckView
                      snapshot={snapshot}
                      report={checkReport}
                      running={checkingAi}
                      error={checkError}
                      aiConfig={aiConfig}
                      onRunCheck={handleRunAiCheck}
                      onDismissFinding={handleDismissFinding}
                      onClearAll={handleClearCheckReport}
                      onJumpToSpec={(specId) => {
                        setJumpSpecId(specId);
                        setTab('specs');
                      }}
                      onOpenAiSettings={() => setShowAiModal(true)}
                    />
                  )}

                  {tab === 'git' && (
                    <GitAndDocsView
                      project={activeProject}
                      gitStatus={gitStatus}
                      gitRefs={gitRefs}
                      onRefresh={() => refreshActiveProject()}
                      onOpenCommitModal={() => setShowCommitModal(true)}
                      onSelectRef={(ref) => {
                        setActiveRef(ref);
                        setTab('specs');
                      }}
                    />
                  )}
                </>
              ) : (
                <div className="empty-state">
                  Aucun projet configuré.{' '}
                  <button className="btn-primary-sm" onClick={() => setShowNewProject(true)}>
                    Créer votre premier projet
                  </button>
                </div>
              )}
            </main>

            {showGlobalChat && snapshot && activeProject && (
              <GlobalAiChat
                projectId={activeProject.id}
                snapshot={snapshot}
                isReadOnly={isReadOnly}
                aiConfig={aiConfig}
                onClose={() => setShowGlobalChat(false)}
                onOpenSettings={() => setShowAiModal(true)}
                onDataApplied={async (summary) => {
                  await refreshActiveProject();
                  showToast(summary);
                }}
              />
            )}
          </div>
        </div>
      </div>

      {/* MODALS */}
      {showNewProject && (
        <NewProjectModal
          onClose={() => setShowNewProject(false)}
          onCreated={async (newId) => {
            setShowNewProject(false);
            setActiveRef('WORKING');
            await refreshProjects(newId);
            showToast(`Projet "${newId}" créé et prêt.`);
          }}
        />
      )}

      {showCommitModal && activeProject && gitStatus && (
        <CommitModal
          projectId={activeProject.id}
          gitStatus={gitStatus}
          onClose={() => setShowCommitModal(false)}
          onCommitted={async () => {
            await refreshActiveProject();
            showToast('Nouvelle version committée dans Git !');
          }}
        />
      )}

      {showAiModal && (
        <AiSettingsModal
          config={aiConfig}
          onSave={saveAiConfig}
          onClose={() => setShowAiModal(false)}
        />
      )}

      {snapshot && <PrintDocument snapshot={snapshot} refLabel={formatCurrentRefLabel()} />}
    </>
  );
}

export default App;
