import { invoke } from '@tauri-apps/api/core';
import { listen } from '@tauri-apps/api/event';
import type {
  AiChatProposal,
  AiConfig,
  CheckReport,
  EntityDefinition,
  GitRef,
  GitStatus,
  ProjectMeta,
  ProjectRegistryEntry,
  ProjectSnapshot,
  SpecItem,
} from '../types/spec';

export function isTauriDesktop(): boolean {
  return typeof window !== 'undefined' && '__TAURI_INTERNALS__' in window;
}

async function apiFetch<T>(url: string, options?: RequestInit): Promise<T> {
  const res = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `HTTP ${res.status}`);
  }
  return data as T;
}

export const api = {
  listProjects: () =>
    isTauriDesktop()
      ? invoke<{ projects: ProjectRegistryEntry[] }>('list_projects')
      : apiFetch<{ projects: ProjectRegistryEntry[] }>('/api/projects'),

  createProject: (payload: {
    name: string;
    description: string;
    mode: 'init' | 'clone' | 'attach';
    repoUrl?: string;
    localPath?: string;
  }) =>
    isTauriDesktop()
      ? invoke<{ project: ProjectRegistryEntry }>('create_project', { payload })
      : apiFetch<{ project: ProjectRegistryEntry }>('/api/projects', {
          method: 'POST',
          body: JSON.stringify(payload),
        }),

  getSnapshot: (projectId: string, ref = 'WORKING') =>
    isTauriDesktop()
      ? invoke<ProjectSnapshot>('get_snapshot', { projectId, gitRef: ref })
      : apiFetch<ProjectSnapshot>(
          `/api/projects/${encodeURIComponent(projectId)}/snapshot?ref=${encodeURIComponent(ref)}`
        ),

  getGitStatus: (projectId: string) =>
    isTauriDesktop()
      ? invoke<GitStatus>('get_git_status', { projectId })
      : apiFetch<GitStatus>(`/api/projects/${encodeURIComponent(projectId)}/git/status`),

  getGitRefs: (projectId: string) =>
    isTauriDesktop()
      ? invoke<{ refs: GitRef[] }>('get_git_refs', { projectId })
      : apiFetch<{ refs: GitRef[] }>(`/api/projects/${encodeURIComponent(projectId)}/git/refs`),

  gitPull: (projectId: string) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean; output: string }>('git_pull', { projectId })
      : apiFetch<{ ok: boolean; output: string }>(
          `/api/projects/${encodeURIComponent(projectId)}/git/pull`,
          { method: 'POST' }
        ),

  gitCommit: (
    projectId: string,
    payload: { message: string; tag?: string; push?: boolean }
  ) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean; commitOut: string; pushOut: string }>('git_commit', {
          projectId,
          payload,
        })
      : apiFetch<{ ok: boolean; commitOut: string; pushOut: string }>(
          `/api/projects/${encodeURIComponent(projectId)}/git/commit`,
          { method: 'POST', body: JSON.stringify(payload) }
        ),

  gitSetRemote: (projectId: string, remoteUrl: string) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean; remoteUrl: string }>('git_set_remote', { projectId, remoteUrl })
      : apiFetch<{ ok: boolean; remoteUrl: string }>(
          `/api/projects/${encodeURIComponent(projectId)}/git/remote`,
          { method: 'POST', body: JSON.stringify({ remoteUrl }) }
        ),

  getFileHistory: (projectId: string, relPath: string) =>
    isTauriDesktop()
      ? invoke<{ commits: Omit<GitRef, 'tags'>[] }>('get_file_history', { projectId, relPath })
      : apiFetch<{ commits: Omit<GitRef, 'tags'>[] }>(
          `/api/projects/${encodeURIComponent(projectId)}/history?path=${encodeURIComponent(relPath)}`
        ),

  saveSpec: (projectId: string, spec: SpecItem) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean; spec: SpecItem }>('save_spec', { projectId, spec })
      : apiFetch<{ ok: boolean; spec: SpecItem }>(
          `/api/projects/${encodeURIComponent(projectId)}/specs/${encodeURIComponent(spec.id)}`,
          { method: 'PUT', body: JSON.stringify(spec) }
        ),

  deleteSpec: (projectId: string, specId: string) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean }>('delete_spec', { projectId, specId })
      : apiFetch<{ ok: boolean }>(
          `/api/projects/${encodeURIComponent(projectId)}/specs/${encodeURIComponent(specId)}`,
          { method: 'DELETE' }
        ),

  saveEntity: (projectId: string, entity: EntityDefinition) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean; entity: EntityDefinition }>('save_entity', { projectId, entity })
      : apiFetch<{ ok: boolean; entity: EntityDefinition }>(
          `/api/projects/${encodeURIComponent(projectId)}/entities/${encodeURIComponent(entity.name)}`,
          { method: 'PUT', body: JSON.stringify(entity) }
        ),

  deleteEntity: (projectId: string, entityName: string) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean }>('delete_entity', { projectId, entityName })
      : apiFetch<{ ok: boolean }>(
          `/api/projects/${encodeURIComponent(projectId)}/entities/${encodeURIComponent(entityName)}`,
          { method: 'DELETE' }
        ),

  saveMeta: (projectId: string, meta: ProjectMeta) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean }>('save_meta', { projectId, meta })
      : apiFetch<{ ok: boolean }>(
          `/api/projects/${encodeURIComponent(projectId)}/meta`,
          { method: 'PUT', body: JSON.stringify(meta) }
        ),

  aiAssist: (payload: {
    config: AiConfig;
    mode: 'spec' | 'entity';
    prompt: string;
    context: unknown;
  }) => {
    const body = {
      provider: payload.config.provider,
      apiKey: payload.config.apiKey,
      model: payload.config.model,
      baseUrl: payload.config.baseUrl,
      mode: payload.mode,
      prompt: payload.prompt,
      context: payload.context,
    };
    return isTauriDesktop()
      ? invoke<{ result: Record<string, unknown> }>('ai_assist', { payload: body })
      : apiFetch<{ result: Record<string, unknown> }>('/api/ai/assist', {
          method: 'POST',
          body: JSON.stringify(body),
        });
  },

  aiChat: (payload: {
    config: AiConfig;
    messages: { role: 'user' | 'assistant'; content: string }[];
    projectContext: unknown;
  }) => {
    const body = {
      provider: payload.config.provider,
      apiKey: payload.config.apiKey,
      model: payload.config.model,
      baseUrl: payload.config.baseUrl,
      messages: payload.messages,
      projectContext: payload.projectContext,
    };
    return isTauriDesktop()
      ? invoke<{ reply: string; proposals?: AiChatProposal[] }>('ai_chat', { payload: body })
      : apiFetch<{ reply: string; proposals?: AiChatProposal[] }>('/api/ai/chat', {
          method: 'POST',
          body: JSON.stringify(body),
        });
  },

  getCheckReport: (projectId: string) =>
    isTauriDesktop()
      ? invoke<{ report: CheckReport | null }>('get_check_report', { projectId })
      : apiFetch<{ report: CheckReport | null }>(
          `/api/projects/${encodeURIComponent(projectId)}/checks`
        ),

  saveCheckReport: (projectId: string, report: CheckReport) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean; report: CheckReport }>('save_check_report', { projectId, report })
      : apiFetch<{ ok: boolean; report: CheckReport }>(
          `/api/projects/${encodeURIComponent(projectId)}/checks`,
          { method: 'PUT', body: JSON.stringify({ report }) }
        ),

  clearCheckReport: (projectId: string) =>
    isTauriDesktop()
      ? invoke<{ ok: boolean }>('clear_check_report', { projectId })
      : apiFetch<{ ok: boolean }>(
          `/api/projects/${encodeURIComponent(projectId)}/checks`,
          { method: 'DELETE' }
        ),

  listAiModels: (config: AiConfig) => {
    const body = {
      provider: config.provider,
      apiKey: config.apiKey,
      model: config.model,
      baseUrl: config.baseUrl,
    };
    return isTauriDesktop()
      ? invoke<{ models: string[] }>('list_ai_models', { payload: body })
      : apiFetch<{ models: string[] }>('/api/ai/models', {
          method: 'POST',
          body: JSON.stringify(body),
        });
  },

  runAiCheck: (projectId: string, config: AiConfig) => {
    const body = {
      provider: config.provider,
      apiKey: config.apiKey,
      model: config.model,
      baseUrl: config.baseUrl,
    };
    return isTauriDesktop()
      ? invoke<{ report: CheckReport }>('run_ai_check', { projectId, payload: body })
      : apiFetch<{ report: CheckReport }>(
          `/api/projects/${encodeURIComponent(projectId)}/checks/run`,
          { method: 'POST', body: JSON.stringify(body) }
        );
  },

  subscribeProjectChanges: (projectId: string, onChanged: () => void): (() => void) => {
    if (isTauriDesktop()) {
      let unlisten: (() => void) | null = null;
      let timer: ReturnType<typeof setTimeout> | null = null;
      invoke('watch_project', { projectId }).catch(() => {});
      listen<{ projectId: string }>('project-changed', (evt) => {
        if (evt.payload?.projectId === projectId) {
          if (timer) clearTimeout(timer);
          timer = setTimeout(onChanged, 250);
        }
      }).then((fn) => {
        unlisten = fn;
      });
      return () => {
        if (timer) clearTimeout(timer);
        unlisten?.();
      };
    }

    const es = new EventSource(`/api/projects/${encodeURIComponent(projectId)}/watch`);
    es.onmessage = (evt) => {
      try {
        const data = JSON.parse(evt.data);
        if (data.type === 'changed') onChanged();
      } catch {
        // ignore
      }
    };
    return () => es.close();
  },
};
