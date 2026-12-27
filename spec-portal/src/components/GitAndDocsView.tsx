import { useState } from 'react';
import {
  GitBranch,
  GitCommit,
  RefreshCw,
  Upload,
  FolderGit2,
  Check,
} from 'lucide-react';
import type { GitRef, GitStatus, ProjectRegistryEntry } from '../types/spec';
import { api } from '../lib/apiClient';

interface GitAndDocsViewProps {
  project: ProjectRegistryEntry;
  gitStatus: GitStatus;
  gitRefs: GitRef[];
  onRefresh: () => Promise<void>;
  onOpenCommitModal: () => void;
  onSelectRef: (ref: string) => void;
}

export function GitAndDocsView({
  project,
  gitStatus,
  gitRefs,
  onRefresh,
  onOpenCommitModal,
  onSelectRef,
}: GitAndDocsViewProps) {
  const [remoteInput, setRemoteInput] = useState(gitStatus.remoteUrl || '');
  const [savingRemote, setSavingRemote] = useState(false);
  const [pulling, setPulling] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);

  const handleSaveRemote = async () => {
    if (!remoteInput.trim()) return;
    setSavingRemote(true);
    setMsg(null);
    try {
      await api.gitSetRemote(project.id, remoteInput.trim());
      await onRefresh();
      setMsg('Remote origin mis à jour.');
    } catch (e) {
      setMsg(e instanceof Error ? e.message : String(e));
    } finally {
      setSavingRemote(false);
    }
  };

  const handlePull = async () => {
    setPulling(true);
    setMsg(null);
    try {
      const res = await api.gitPull(project.id);
      await onRefresh();
      setMsg(res.output || 'Pull réussi.');
    } catch (e) {
      setMsg(e instanceof Error ? e.message : String(e));
    } finally {
      setPulling(false);
    }
  };

  return (
    <div className="workspace-stack">
      <div className="git-grid">
        {/* Repository & Sync Card */}
        <section className="panel-card">
          <div className="panel-head">
            <FolderGit2 size={17} />
            <h3>Dépôt Git &amp; Synchronisation</h3>
          </div>
          <div className="kv-list">
            <div>
              <span className="muted-text">Dossier local :</span>
              <code className="path-code">{project.path}</code>
            </div>
            <div>
              <span className="muted-text">Branche active :</span>
              <span className="branch-pill">
                <GitBranch size={13} /> {gitStatus.branch || 'N/A'}
              </span>
            </div>
            <div>
              <span className="muted-text">Modifications locales :</span>
              <strong>{gitStatus.changes.length} fichier(s)</strong>
            </div>
          </div>

          <div className="remote-row">
            <input
              type="text"
              value={remoteInput}
              onChange={(e) => setRemoteInput(e.target.value)}
              placeholder="https://github.com/org/forage-specs.git"
            />
            <button className="btn-secondary-sm" onClick={handleSaveRemote} disabled={savingRemote}>
              <Check size={13} /> Définir origin
            </button>
          </div>

          <div className="git-action-row">
            <button
              className="btn-secondary-sm"
              onClick={handlePull}
              disabled={pulling || !gitStatus.remoteUrl}
            >
              <RefreshCw size={14} className={pulling ? 'spin' : ''} /> Git Pull
            </button>
            <button className="btn-primary-sm" onClick={onOpenCommitModal}>
              <Upload size={14} /> Commit &amp; Push ({gitStatus.changes.length})
            </button>
          </div>

          {msg && <div className="git-feedback">{msg}</div>}

          {gitStatus.changes.length > 0 && (
            <div className="uncommitted-box">
              <div className="uncommitted-head">Changements non committés (Working Copy)</div>
              <ul>
                {gitStatus.changes.map((c) => (
                  <li key={c.path}>
                    <code className="status-code">{c.code}</code>
                    <span>{c.path}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </section>

        {/* Commit History / Versions */}
        <section className="panel-card">
          <div className="panel-head">
            <GitCommit size={17} />
            <h3>Historique des Versions (Commits &amp; Tags)</h3>
          </div>
          <div className="commit-timeline">
            {gitRefs.map((r) => (
              <div key={r.ref} className="commit-row">
                <div className="commit-row-top">
                  <code>{r.shortHash}</code>
                  {r.tags.map((t) => (
                    <span key={t} className="tag-version-pill">
                      {t}
                    </span>
                  ))}
                  <span className="muted-text" style={{ marginLeft: 'auto' }}>
                    {r.date}
                  </span>
                </div>
                <div className="commit-msg">{r.message}</div>
                <div className="commit-row-foot">
                  <span className="muted-text">{r.author}</span>
                  <button className="btn-link-sm" onClick={() => onSelectRef(r.ref)}>
                    Ouvrir ce snapshot
                  </button>
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}
