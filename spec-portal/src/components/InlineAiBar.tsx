import { useState } from 'react';
import { Wand2, Settings, Loader2, Check, X } from 'lucide-react';
import type { AiConfig } from '../types/spec';
import { api } from '../lib/apiClient';

interface InlineAiBarProps {
  mode: 'spec' | 'entity';
  aiConfig: AiConfig;
  context: unknown;
  quickActions: { label: string; prompt: string }[];
  onApply: (result: Record<string, unknown>) => void;
  onOpenSettings: () => void;
  onClose?: () => void;
  disabled?: boolean;
}

export function InlineAiBar({
  mode,
  aiConfig,
  context,
  quickActions,
  onApply,
  onOpenSettings,
  onClose,
  disabled,
}: InlineAiBarProps) {
  const [prompt, setPrompt] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<Record<string, unknown> | null>(null);

  const hasKey = Boolean(aiConfig.apiKey || aiConfig.provider === 'openai-compatible');

  const runPrompt = async (text: string) => {
    const clean = text.trim();
    if (!clean) return;
    if (!hasKey) {
      onOpenSettings();
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const resp = await api.aiAssist({
        config: aiConfig,
        mode,
        prompt: clean,
        context,
      });
      setResult(resp.result);
    } catch (e) {
      setError(e instanceof Error ? e.message : String(e));
    } finally {
      setLoading(false);
    }
  };

  if (disabled) return null;

  return (
    <div className="inline-ai-box">
      <div className="inline-ai-header">
        <div className="inline-ai-title">
          <Wand2 size={14} />
          <span>Assistant de rédaction</span>
          <span className="ai-provider-pill">
            {aiConfig.provider === 'gemini' ? aiConfig.model || 'gemini-2.5-flash' : aiConfig.model || 'OpenAI-compat'}
          </span>
        </div>
        <div className="inline-ai-result-actions">
          <button className="btn-ghost-sm" onClick={onOpenSettings} title="Configurer le fournisseur IA">
            <Settings size={13} /> Modèle
          </button>
          {onClose && (
            <button className="icon-btn" onClick={onClose} title="Masquer l'assistant">
              <X size={14} />
            </button>
          )}
        </div>
      </div>

      <div className="inline-ai-quick">
        {quickActions.map((qa) => (
          <button
            key={qa.label}
            className="ai-chip-btn"
            disabled={loading}
            onClick={() => runPrompt(qa.prompt)}
          >
            {qa.label}
          </button>
        ))}
      </div>

      <form
        className="inline-ai-form"
        onSubmit={(e) => {
          e.preventDefault();
          runPrompt(prompt);
        }}
      >
        <input
          type="text"
          value={prompt}
          onChange={(e) => setPrompt(e.target.value)}
          placeholder={
            mode === 'spec'
              ? 'Décrivez un besoin ou demandez à l’IA d’enrichir règles, critères, dépendances...'
              : 'Demandez à l’IA de proposer des champs, types ou relations pour cette entité...'
          }
          disabled={loading}
        />
        <button type="submit" className="btn-primary-sm" disabled={loading || !prompt.trim()}>
          {loading ? <Loader2 size={14} className="spin" /> : 'Générer'}
        </button>
      </form>

      {error && <div className="inline-ai-error">{error}</div>}

      {result && (
        <div className="inline-ai-result">
          <div className="inline-ai-result-head">
            <strong>Proposition IA</strong>
            <div className="inline-ai-result-actions">
              <button
                className="btn-primary-sm"
                onClick={() => {
                  onApply(result);
                  setResult(null);
                  setPrompt('');
                }}
              >
                <Check size={13} /> Appliquer
              </button>
              <button className="btn-ghost-sm" onClick={() => setResult(null)}>
                <X size={13} /> Ignorer
              </button>
            </div>
          </div>
          {typeof result.summary === 'string' && <p className="ai-summary">{result.summary}</p>}
          <pre className="ai-json-preview">{JSON.stringify(result, null, 2)}</pre>
        </div>
      )}
    </div>
  );
}
