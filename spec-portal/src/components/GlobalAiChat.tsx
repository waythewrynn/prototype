import { useRef, useState } from 'react';
import {
  MessageSquareText,
  X,
  Send,
  Settings,
  Loader2,
  Check,
  FileText,
  Box,
  Trash2,
  ClipboardList,
  Search,
  CheckCircle2,
} from 'lucide-react';
import type {
  AiChatMessage,
  AiChatProposal,
  AiConfig,
  EntityDefinition,
  ProjectSnapshot,
  SpecItem,
} from '../types/spec';
import { api } from '../lib/apiClient';

interface GlobalAiChatProps {
  projectId: string;
  snapshot: ProjectSnapshot;
  isReadOnly: boolean;
  aiConfig: AiConfig;
  onClose: () => void;
  onOpenSettings: () => void;
  onDataApplied: (summary: string) => Promise<void>;
}

export function GlobalAiChat({
  projectId,
  snapshot,
  isReadOnly,
  aiConfig,
  onClose,
  onOpenSettings,
  onDataApplied,
}: GlobalAiChatProps) {
  const [messages, setMessages] = useState<AiChatMessage[]>([
    {
      id: 'welcome',
      role: 'assistant',
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
      content: `Bonjour ! Je connais les ${snapshot.specs.length} specs et ${snapshot.entities.length} entités de "${snapshot.meta.name}". Posez-moi une question ou collez vos notes de réunion pour proposer automatiquement les modifications (specs et entités).`,
    },
  ]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [appliedKeys, setAppliedKeys] = useState<Set<string>>(new Set());
  const [selectedMap, setSelectedMap] = useState<Record<string, boolean>>({});
  const [applyingMsgId, setApplyingMsgId] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement>(null);

  const hasKey = Boolean(aiConfig.apiKey || aiConfig.provider === 'openai-compatible');

  const buildCompactContext = () => ({
    project: snapshot.meta.name,
    description: snapshot.meta.description,
    modules: snapshot.meta.modules.map((m) => ({ id: m.id, code: m.code, name: m.name })),
    entities: snapshot.entities.map((e) => ({
      name: e.name,
      fields: e.fields.map((f) => `${f.name}:${f.type}`),
      relations: e.relations.map((r) => `${r.cardinality} ${r.target}`),
    })),
    specs: snapshot.specs.map((s) => ({
      id: s.id,
      moduleId: s.moduleId,
      subModule: s.subModule,
      title: s.title,
      status: s.status,
      entities: s.entities,
      dependencies: s.dependencies,
    })),
  });

  const sendMessage = async (textOverride?: string) => {
    const content = (textOverride ?? input).trim();
    if (!content || loading) return;
    if (!hasKey) {
      onOpenSettings();
      return;
    }

    const userMsg: AiChatMessage = {
      id: `u-${Date.now()}`,
      role: 'user',
      content,
      timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
    };

    const nextMessages = [...messages, userMsg];
    setMessages(nextMessages);
    setInput('');
    setLoading(true);
    setError(null);

    try {
      const historyForApi = nextMessages
        .filter((m) => m.id !== 'welcome')
        .map((m) => ({ role: m.role, content: m.content }));

      const res = await api.aiChat({
        config: aiConfig,
        messages: historyForApi,
        projectContext: buildCompactContext(),
      });

      const msgId = `a-${Date.now()}`;
      const proposals = Array.isArray(res.proposals) ? res.proposals : [];
      if (proposals.length > 0) {
        setSelectedMap((prev) => {
          const copy = { ...prev };
          proposals.forEach((_, idx) => {
            copy[`${msgId}:${idx}`] = true;
          });
          return copy;
        });
      }

      setMessages((prev) => [
        ...prev,
        {
          id: msgId,
          role: 'assistant',
          content: res.reply || 'Voici mon analyse.',
          proposals,
          timestamp: new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
        },
      ]);
      setTimeout(() => endRef.current?.scrollIntoView({ behavior: 'smooth' }), 60);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setLoading(false);
    }
  };

  const applySelectedProposals = async (msgId: string, proposals: AiChatProposal[]) => {
    if (isReadOnly) return;
    setApplyingMsgId(msgId);
    let appliedCount = 0;

    try {
      const specMap = new Map(snapshot.specs.map((s) => [s.id, s]));
      const entityMap = new Map(snapshot.entities.map((e) => [e.name, e]));

      for (let i = 0; i < proposals.length; i++) {
        const key = `${msgId}:${i}`;
        if (!selectedMap[key] || appliedKeys.has(key)) continue;
        const p = proposals[i];

        if (p.action === 'upsert_spec' && p.spec?.id) {
          const existing = specMap.get(p.spec.id);
          const merged: SpecItem = {
            id: p.spec.id,
            moduleId: p.spec.moduleId || existing?.moduleId || snapshot.meta.modules[0]?.id || 'core',
            subModule: p.spec.subModule ?? existing?.subModule ?? '',
            title: p.spec.title || existing?.title || p.spec.id,
            description: p.spec.description || existing?.description || '',
            status: p.spec.status || existing?.status || 'New',
            businessRules: p.spec.businessRules?.length
              ? p.spec.businessRules
              : existing?.businessRules || [],
            acceptanceCriteria: p.spec.acceptanceCriteria?.length
              ? p.spec.acceptanceCriteria
              : existing?.acceptanceCriteria || [],
            entities: p.spec.entities?.length ? p.spec.entities : existing?.entities || [],
            dependencies: p.spec.dependencies?.length
              ? p.spec.dependencies
              : existing?.dependencies || [],
            notes: p.spec.notes ?? existing?.notes ?? '',
          };
          await api.saveSpec(projectId, merged);
          appliedCount++;
          setAppliedKeys((prev) => new Set(prev).add(key));
        } else if (p.action === 'upsert_entity' && p.entity?.name) {
          const existing = entityMap.get(p.entity.name);
          const existingFields = existing?.fields || [];
          const incomingFields = p.entity.fields || [];
          const fieldByName = new Map(existingFields.map((f) => [f.name, f]));
          for (const f of incomingFields) {
            fieldByName.set(f.name, f);
          }
          const mergedEnt: EntityDefinition = {
            name: p.entity.name,
            category: p.entity.category || existing?.category || 'Domaine',
            description: p.entity.description || existing?.description || '',
            fields: [...fieldByName.values()],
            relations: p.entity.relations?.length ? p.entity.relations : existing?.relations || [],
          };
          await api.saveEntity(projectId, mergedEnt);
          appliedCount++;
          setAppliedKeys((prev) => new Set(prev).add(key));
        }
      }

      if (appliedCount > 0) {
        await onDataApplied(`${appliedCount} proposition(s) IA appliquée(s) dans le Working Copy.`);
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setApplyingMsgId(null);
    }
  };

  return (
    <aside className="global-chat-drawer">
      <div className="chat-drawer-head">
        <div className="chat-drawer-title">
          <MessageSquareText size={16} />
          <div>
            <strong>Assistant · {snapshot.meta.name}</strong>
            <div className="chat-drawer-sub">
              Questions &amp; notes de réunion vers YAML
            </div>
          </div>
        </div>
        <div className="chat-drawer-actions">
          <button
            className="icon-btn"
            onClick={() =>
              setMessages((prev) => prev.slice(0, 1))
            }
            title="Effacer la conversation"
          >
            <Trash2 size={14} />
          </button>
          <button className="icon-btn" onClick={onOpenSettings} title="Configurer le modèle IA">
            <Settings size={14} />
          </button>
          <button className="icon-btn" onClick={onClose} title="Fermer">
            <X size={16} />
          </button>
        </div>
      </div>

      <div className="chat-quick-bar">
        <button
          className="ai-chip-btn"
          onClick={() =>
            setInput(
              'Voici mes notes de réunion. Analyse-les par rapport aux specs et entités existantes et propose les créations/mises à jour (avec passage en Under Review si une spec validée change) :\n\n- '
            )
          }
        >
          <ClipboardList size={12} /> Notes de réunion
        </button>
        <button
          className="ai-chip-btn"
          onClick={() =>
            sendMessage('Quelles specs sont actuellement Under Review ou dépendent de l’entité Contrat ?')
          }
        >
          <Search size={12} /> Impact Contrat
        </button>
        <button
          className="ai-chip-btn"
          onClick={() =>
            sendMessage('Liste les specs qui n’ont pas encore de règles de gestion ou de critères d’acceptation.')
          }
        >
          <CheckCircle2 size={12} /> Auditer la complétude
        </button>
      </div>

      <div className="chat-messages">
        {messages.map((m) => (
          <div key={m.id} className={`chat-bubble chat-bubble-${m.role}`}>
            <div className="chat-bubble-meta">
              <span>{m.role === 'user' ? 'Vous' : 'Assistant'}</span>
              <span>{m.timestamp}</span>
            </div>
            <div className="chat-bubble-text">{m.content}</div>

            {m.proposals && m.proposals.length > 0 && (
              <div className="chat-proposals">
                <div className="chat-proposals-head">
                  Propositions applicables ({m.proposals.length})
                </div>
                {m.proposals.map((p, idx) => {
                  const key = `${m.id}:${idx}`;
                  const isApplied = appliedKeys.has(key);
                  const checked = Boolean(selectedMap[key]);
                  return (
                    <label key={key} className={`proposal-card ${isApplied ? 'proposal-applied' : ''}`}>
                      <input
                        type="checkbox"
                        checked={checked}
                        disabled={isApplied || isReadOnly}
                        onChange={(e) =>
                          setSelectedMap((prev) => ({ ...prev, [key]: e.target.checked }))
                        }
                      />
                      <div className="proposal-body">
                        <div className="proposal-top">
                          {p.action === 'upsert_spec' && <FileText size={13} />}
                          {p.action === 'upsert_entity' && <Box size={13} />}
                          <strong>{p.label}</strong>
                          {isApplied && (
                            <span className="proposal-done-pill">
                              <Check size={11} /> Appliqué
                            </span>
                          )}
                        </div>
                        <div className="proposal-reason">{p.reason}</div>
                      </div>
                    </label>
                  );
                })}
                {!isReadOnly && (
                  <button
                    className="btn-primary-sm"
                    disabled={applyingMsgId === m.id}
                    onClick={() => applySelectedProposals(m.id, m.proposals!)}
                  >
                    {applyingMsgId === m.id ? (
                      <Loader2 size={14} className="spin" />
                    ) : (
                      <Check size={14} />
                    )}
                    <span>Appliquer la sélection dans YAML</span>
                  </button>
                )}
              </div>
            )}
          </div>
        ))}
        {loading && (
          <div className="chat-bubble chat-bubble-assistant">
            <Loader2 size={14} className="spin" /> Analyse en cours...
          </div>
        )}
        {error && <div className="inline-ai-error">{error}</div>}
        <div ref={endRef} />
      </div>

      <form
        className="chat-input-bar"
        onSubmit={(e) => {
          e.preventDefault();
          sendMessage();
        }}
      >
        <textarea
          rows={3}
          value={input}
          onChange={(e) => setInput(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !e.shiftKey) {
              e.preventDefault();
              sendMessage();
            }
          }}
          placeholder="Posez une question ou collez vos notes de réunion... (Entrée pour envoyer, Maj+Entrée pour nouvelle ligne)"
        />
        <button type="submit" className="btn-primary-sm chat-send-btn" disabled={loading || !input.trim()}>
          <Send size={14} />
        </button>
      </form>
    </aside>
  );
}
