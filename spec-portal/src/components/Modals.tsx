import { useState } from 'react';
import { X, FolderGit2, Upload, SlidersHorizontal, RefreshCw } from 'lucide-react';
import type { AiConfig, GitStatus } from '../types/spec';
import { api } from '../lib/apiClient';

export function NewProjectModal({
  onClose,
  onCreated,
}: {
  onClose: () => void;
  onCreated: (projectId: string) => void;
}) {
  const [mode, setMode] = useState<'clone' | 'init' | 'attach'>('clone');
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [repoUrl, setRepoUrl] = useState('');
  const [localPath, setLocalPath] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      const res = await api.createProject({ name, description, mode, repoUrl, localPath });
      onCreated(res.project.id);
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-head">
          <div className="modal-title">
            <FolderGit2 size={18} />
            <h3>Nouveau Projet (Git-Native)</h3>
          </div>
          <button className="icon-btn" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <div className="modal-tabs">
          <button
            className={`pill-btn ${mode === 'clone' ? 'active' : ''}`}
            onClick={() => setMode('clone')}
          >
            Cloner un dépôt Git
          </button>
          <button
            className={`pill-btn ${mode === 'init' ? 'active' : ''}`}
            onClick={() => setMode('init')}
          >
            Initialiser nouveau dépôt
          </button>
          <button
            className={`pill-btn ${mode === 'attach' ? 'active' : ''}`}
            onClick={() => setMode('attach')}
          >
            Dossier Git existant
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-form">
          {error && <div className="inline-ai-error">{error}</div>}
          <label className="form-field">
            <span>Nom du projet *</span>
            <input
              type="text"
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="ex: Forage, Facturation, Maintenance..."
            />
          </label>

          <label className="form-field">
            <span>Description</span>
            <input
              type="text"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Périmètre fonctionnel du projet"
            />
          </label>

          {mode === 'clone' && (
            <label className="form-field">
              <span>URL du dépôt Git *</span>
              <input
                type="text"
                required
                value={repoUrl}
                onChange={(e) => setRepoUrl(e.target.value)}
                placeholder="https://github.com/org/my-project-specs.git"
              />
            </label>
          )}

          {mode === 'init' && (
            <label className="form-field">
              <span>URL remote origin (optionnel, ajoutable plus tard)</span>
              <input
                type="text"
                value={repoUrl}
                onChange={(e) => setRepoUrl(e.target.value)}
                placeholder="https://github.com/org/my-project-specs.git"
              />
            </label>
          )}

          {mode === 'attach' && (
            <label className="form-field">
              <span>Chemin absolu du dépôt local *</span>
              <input
                type="text"
                required
                value={localPath}
                onChange={(e) => setLocalPath(e.target.value)}
                placeholder="C:\Users\...\mon-depot-specs"
              />
            </label>
          )}

          <div className="modal-foot">
            <button type="button" className="btn-ghost-sm" onClick={onClose}>
              Annuler
            </button>
            <button type="submit" className="btn-primary-sm" disabled={loading}>
              {loading ? 'Création...' : mode === 'clone' ? 'Cloner & Ouvrir' : 'Créer le projet'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export function CommitModal({
  projectId,
  gitStatus,
  onClose,
  onCommitted,
}: {
  projectId: string;
  gitStatus: GitStatus;
  onClose: () => void;
  onCommitted: () => Promise<void>;
}) {
  const [message, setMessage] = useState('');
  const [tag, setTag] = useState('');
  const [push, setPush] = useState(Boolean(gitStatus.remoteUrl));
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setError(null);
    try {
      await api.gitCommit(projectId, {
        message,
        tag: tag.trim() || undefined,
        push,
      });
      await onCommitted();
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : String(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-head">
          <div className="modal-title">
            <Upload size={18} />
            <h3>Commit &amp; Publier une Nouvelle Version</h3>
          </div>
          <button className="icon-btn" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-form">
          {error && <div className="inline-ai-error">{error}</div>}

          <div className="uncommitted-box">
            <div className="uncommitted-head">
              Changements inclus ({gitStatus.changes.length})
            </div>
            {gitStatus.changes.length === 0 ? (
              <p className="muted-text" style={{ margin: '0.3rem 0 0' }}>
                Aucune modification fichier — vous pouvez quand même poser un Tag sur HEAD.
              </p>
            ) : (
              <ul>
                {gitStatus.changes.slice(0, 12).map((c) => (
                  <li key={c.path}>
                    <code className="status-code">{c.code}</code> {c.path}
                  </li>
                ))}
                {gitStatus.changes.length > 12 && (
                  <li className="muted-text">+{gitStatus.changes.length - 12} autres fichiers...</li>
                )}
              </ul>
            )}
          </div>

          <label className="form-field">
            <span>Message de commit *</span>
            <input
              type="text"
              required
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="ex: Ajout règles calcul NPT facturable & entité TarifNPT"
            />
          </label>

          <label className="form-field">
            <span>Tag de jalon / release (optionnel)</span>
            <input
              type="text"
              value={tag}
              onChange={(e) => setTag(e.target.value)}
              placeholder="ex: v0.3.0"
            />
          </label>

          <label className="checkbox-row">
            <input
              type="checkbox"
              checked={push}
              disabled={!gitStatus.remoteUrl}
              onChange={(e) => setPush(e.target.checked)}
            />
            <span>
              Pousser vers <code>origin</code> ({gitStatus.remoteUrl || 'aucun remote configuré'})
            </span>
          </label>

          <div className="modal-foot">
            <button type="button" className="btn-ghost-sm" onClick={onClose}>
              Annuler
            </button>
            <button type="submit" className="btn-primary-sm" disabled={loading}>
              {loading ? 'En cours...' : push ? 'Commit & Push' : 'Commit local'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export function AiSettingsModal({
  config,
  onSave,
  onClose,
}: {
  config: AiConfig;
  onSave: (cfg: AiConfig) => void;
  onClose: () => void;
}) {
  const [draft, setDraft] = useState<AiConfig>({ ...config });
  const [liveModels, setLiveModels] = useState<string[]>([]);
  const [loadingModels, setLoadingModels] = useState(false);
  const [modelErr, setModelErr] = useState<string | null>(null);

  const fetchModels = async () => {
    setLoadingModels(true);
    setModelErr(null);
    try {
      const res = await api.listAiModels(draft);
      setLiveModels(res.models || []);
      if (res.models.length > 0 && !res.models.includes(draft.model)) {
        setDraft((prev) => ({ ...prev, model: res.models[0] }));
      }
    } catch (e) {
      setModelErr(e instanceof Error ? e.message : String(e));
    } finally {
      setLoadingModels(false);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onSave(draft);
    onClose();
  };

  const presets =
    liveModels.length > 0
      ? liveModels
      : draft.provider === 'gemini'
      ? ['gemini-2.5-flash', 'gemini-2.5-flash-lite', 'gemini-2.5-pro']
      : ['gpt-4o-mini', 'gpt-4o', 'qwen2.5:14b', 'llama3.1'];

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <div className="modal-head">
          <div className="modal-title">
            <SlidersHorizontal size={17} />
            <h3>Configuration du fournisseur IA</h3>
          </div>
          <button className="icon-btn" onClick={onClose}>
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-form">
          <p className="muted-text" style={{ margin: 0 }}>
            Stocké localement dans votre navigateur (jamais committé dans Git).
          </p>

          <label className="form-field">
            <span>Fournisseur IA</span>
            <select
              value={draft.provider}
              onChange={(e) => {
                const p = e.target.value as AiConfig['provider'];
                setLiveModels([]);
                setDraft({
                  ...draft,
                  provider: p,
                  model: p === 'gemini' ? 'gemini-2.5-flash' : 'gpt-4o-mini',
                  baseUrl: p === 'gemini' ? '' : draft.baseUrl || 'https://api.openai.com/v1',
                });
              }}
            >
              <option value="gemini">Google Gemini API</option>
              <option value="openai-compatible">OpenAI / Ollama / OpenAI-compatible</option>
            </select>
          </label>

          <label className="form-field">
            <span>Clé API {draft.provider === 'openai-compatible' ? '(optionnelle pour Ollama local)' : '*'}</span>
            <input
              type="password"
              value={draft.apiKey}
              onChange={(e) => setDraft({ ...draft, apiKey: e.target.value })}
              placeholder={draft.provider === 'gemini' ? 'AIza...' : 'sk-...'}
            />
          </label>

          <div className="form-field">
            <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
              <span>Modèle</span>
              <button
                type="button"
                className="btn-link-sm"
                onClick={fetchModels}
                disabled={loadingModels}
              >
                <RefreshCw size={12} className={loadingModels ? 'spin' : ''} />
                <span>{loadingModels ? 'Chargement...' : 'Charger les modèles'}</span>
              </button>
            </div>
            {liveModels.length > 0 ? (
              <select
                value={draft.model}
                onChange={(e) => setDraft({ ...draft, model: e.target.value })}
              >
                {liveModels.map((m) => (
                  <option key={m} value={m}>
                    {m}
                  </option>
                ))}
              </select>
            ) : (
              <>
                <input
                  type="text"
                  list="ai-model-presets"
                  value={draft.model}
                  onChange={(e) => setDraft({ ...draft, model: e.target.value })}
                  placeholder={draft.provider === 'gemini' ? 'gemini-2.5-flash' : 'gpt-4o-mini'}
                />
                <datalist id="ai-model-presets">
                  {presets.map((m) => (
                    <option key={m} value={m} />
                  ))}
                </datalist>
              </>
            )}
            {modelErr && <div className="inline-ai-error">{modelErr}</div>}
          </div>

          {draft.provider === 'openai-compatible' && (
            <label className="form-field">
              <span>Base URL</span>
              <input
                type="text"
                value={draft.baseUrl}
                onChange={(e) => setDraft({ ...draft, baseUrl: e.target.value })}
                placeholder="https://api.openai.com/v1 ou http://localhost:11434/v1"
              />
            </label>
          )}

          <div className="modal-foot">
            <button type="button" className="btn-ghost-sm" onClick={onClose}>
              Annuler
            </button>
            <button type="submit" className="btn-primary-sm">
              Enregistrer
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
