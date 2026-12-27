import { useMemo, useState } from 'react';
import {
  ShieldCheck,
  AlertTriangle,
  AlertCircle,
  Info,
  CheckCircle2,
  Trash2,
  ArrowUpRight,
  Loader2,
  X,
  RefreshCw,
  FileDown,
} from 'lucide-react';
import type { AiConfig, CheckFinding, CheckReport, ProjectSnapshot } from '../types/spec';
import { SpecStatusBadge } from './SpecTags';
import { buildReferenceIndex, RefChip, RichSpecText } from './RichSpecText';
import { exportCheckReportToMd } from '../lib/exportCheckMd';

interface CheckViewProps {
  snapshot: ProjectSnapshot;
  report: CheckReport | null;
  running: boolean;
  error: string | null;
  aiConfig: AiConfig;
  onRunCheck: () => Promise<void>;
  onDismissFinding: (findingId: string) => Promise<void>;
  onClearAll: () => Promise<void>;
  onJumpToSpec: (specId: string) => void;
  onOpenAiSettings: () => void;
}

const CATEGORY_LABELS: Record<CheckFinding['category'], string> = {
  contradiction: 'Contradiction',
  gap: 'Manque / Gap',
  entity_mismatch: 'Écart Entité',
  clarity: 'Clarté / Grammaire',
};

function formatCheckedAt(raw: string): string {
  if (!raw) return '';
  if (raw.startsWith('ts:')) {
    const secs = Number(raw.slice(3));
    if (!Number.isNaN(secs) && secs > 0) {
      return new Date(secs * 1000).toLocaleString();
    }
  }
  return raw;
}

export function CheckView({
  snapshot,
  report,
  running,
  error,
  aiConfig,
  onRunCheck,
  onDismissFinding,
  onClearAll,
  onJumpToSpec,
  onOpenAiSettings,
}: CheckViewProps) {
  const [filter, setFilter] = useState<'issues' | 'all' | 'clean'>('issues');

  const refIndex = useMemo(() => buildReferenceIndex(snapshot), [snapshot]);

  const findingsBySpec = useMemo(() => {
    const map = new Map<string, CheckFinding[]>();
    for (const f of report?.findings || []) {
      const list = map.get(f.specId) || [];
      list.push(f);
      map.set(f.specId, list);
    }
    return map;
  }, [report]);

  const orphanFindings = useMemo(() => {
    const validIds = new Set(snapshot.specs.map((s) => s.id));
    return (report?.findings || []).filter((f) => !validIds.has(f.specId));
  }, [report, snapshot.specs]);

  const counts = useMemo(() => {
    const all = report?.findings || [];
    return {
      totalFindings: all.length,
      errors: all.filter((f) => f.severity === 'error').length,
      warnings: all.filter((f) => f.severity === 'warning').length,
      infos: all.filter((f) => f.severity === 'info').length,
      specsWithIssues: snapshot.specs.filter((s) => (findingsBySpec.get(s.id)?.length || 0) > 0).length,
      cleanSpecs: snapshot.specs.filter((s) => (findingsBySpec.get(s.id)?.length || 0) === 0).length,
    };
  }, [report, snapshot.specs, findingsBySpec]);

  const visibleSpecs = useMemo(() => {
    return snapshot.specs.filter((s) => {
      const count = findingsBySpec.get(s.id)?.length || 0;
      if (filter === 'issues') return count > 0;
      if (filter === 'clean') return count === 0;
      return true;
    });
  }, [snapshot.specs, findingsBySpec, filter]);

  const hasKey = Boolean(aiConfig.apiKey || aiConfig.provider === 'openai-compatible');

  return (
    <div className="workspace-stack">
      <div className="compare-toolbar">
        <div className="compare-toolbar-title">
          <ShieldCheck size={20} />
          <div>
            <h2>Vérification &amp; Cohérence des Specs (IA)</h2>
            <span className="muted-text">
              Détecte les contradictions, manques, écarts avec les entités et problèmes de clarté. Les notes sont sauvegardées automatiquement.
            </span>
          </div>
        </div>

        <div className="compare-ref-pickers">
          {report && report.findings.length > 0 && (
            <>
              <button
                className="btn-secondary-sm"
                onClick={() => exportCheckReportToMd(snapshot, report)}
                disabled={running}
                title="Exporter toutes les causes et suggestions en fichier Markdown (.md)"
              >
                <FileDown size={14} /> Exporter (.md)
              </button>
              <button className="btn-danger-sm" onClick={onClearAll} disabled={running}>
                <Trash2 size={14} /> Effacer les alertes
              </button>
            </>
          )}
          <button
            className="btn-primary-sm"
            onClick={() => (hasKey ? onRunCheck() : onOpenAiSettings())}
            disabled={running}
          >
            {running ? <Loader2 size={14} className="spin" /> : <RefreshCw size={14} />}
            <span>
              {running
                ? 'Analyse IA en cours...'
                : report
                ? 'Vérifier à nouveau (IA)'
                : 'Lancer la vérification (IA)'}
            </span>
          </button>
        </div>
      </div>

      {error && <div className="inline-ai-error">{error}</div>}

      {report ? (
        <>
          <section className="panel-card">
            <div className="check-summary-top">
              <div>
                <strong>Dernière analyse :</strong>{' '}
                <span className="muted-text">{formatCheckedAt(report.checkedAt)}</span>
              </div>
              <div className="compare-counts">
                <span className="check-pill check-pill-error">{counts.errors} erreur(s)</span>
                <span className="check-pill check-pill-warning">{counts.warnings} avertissement(s)</span>
                <span className="check-pill check-pill-info">{counts.infos} note(s)</span>
              </div>
            </div>
            <p className="detail-desc">
              <RichSpecText text={report.summary} index={refIndex} onJumpToSpec={onJumpToSpec} />
            </p>
          </section>

          <div className="compare-summary-bar">
            <div className="compare-filter-pills">
              <button
                className={`pill-btn ${filter === 'issues' ? 'active' : ''}`}
                onClick={() => setFilter('issues')}
              >
                Avec alertes ({counts.specsWithIssues})
              </button>
              <button
                className={`pill-btn ${filter === 'all' ? 'active' : ''}`}
                onClick={() => setFilter('all')}
              >
                Toutes les specs ({snapshot.specs.length})
              </button>
              <button
                className={`pill-btn ${filter === 'clean' ? 'active' : ''}`}
                onClick={() => setFilter('clean')}
              >
                Sans alerte ({counts.cleanSpecs})
              </button>
            </div>
          </div>

          {orphanFindings.length > 0 && (
            <section className="panel-card">
              <div className="detail-box-head">Notes globales projet ({orphanFindings.length})</div>
              <div className="check-findings-list">
                {orphanFindings.map((f) => (
                  <div key={f.id} className={`check-finding check-sev-${f.severity}`}>
                    <div className="check-finding-head">
                      <span className="check-cat-pill">{CATEGORY_LABELS[f.category] || f.category}</span>
                      <button
                        className="icon-btn"
                        onClick={() => onDismissFinding(f.id)}
                        title="Effacer cette note"
                      >
                        <X size={13} />
                      </button>
                    </div>
                    <div className="check-finding-msg">
                      <RichSpecText text={f.message} index={refIndex} onJumpToSpec={onJumpToSpec} />
                    </div>
                    {f.suggestion && (
                      <div className="check-finding-sug">
                        Suggestion :{' '}
                        <RichSpecText
                          text={f.suggestion}
                          index={refIndex}
                          onJumpToSpec={onJumpToSpec}
                        />
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </section>
          )}

          {visibleSpecs.length === 0 ? (
            <div className="panel-card empty-state">
              <CheckCircle2 size={20} style={{ color: 'var(--green)' }} />
              <span>
                {filter === 'issues'
                  ? 'Aucune alerte active sur les specs !'
                  : 'Aucune spec dans cette catégorie.'}
              </span>
            </div>
          ) : (
            <div className="check-spec-list">
              {visibleSpecs.map((spec) => {
                const list = findingsBySpec.get(spec.id) || [];
                return (
                  <article
                    key={spec.id}
                    className={`check-spec-row ${list.length > 0 ? 'check-spec-has-issues' : ''}`}
                  >
                    <div className="check-spec-head">
                      <div className="check-spec-left">
                        <RefChip
                          code={spec.id}
                          index={refIndex}
                          onJumpToSpec={onJumpToSpec}
                          className="spec-id-pill wow-hoverable-pill"
                        />
                        <strong className="check-spec-title">{spec.title}</strong>
                        <SpecStatusBadge status={spec.status} />
                      </div>
                      <div className="check-spec-right">
                        {list.length === 0 ? (
                          <span className="check-ok-tag">
                            <CheckCircle2 size={13} /> OK
                          </span>
                        ) : (
                          <span className="check-warn-count">{list.length} alerte(s)</span>
                        )}
                        <button
                          className="btn-secondary-sm"
                          onClick={() => onJumpToSpec(spec.id)}
                        >
                          Ouvrir <ArrowUpRight size={13} />
                        </button>
                      </div>
                    </div>

                    {list.length > 0 && (
                      <div className="check-findings-list">
                        {list.map((f) => (
                          <div key={f.id} className={`check-finding check-sev-${f.severity}`}>
                            <div className="check-finding-head">
                              <div className="check-finding-badges">
                                {f.severity === 'error' ? (
                                  <AlertCircle size={14} />
                                ) : f.severity === 'warning' ? (
                                  <AlertTriangle size={14} />
                                ) : (
                                  <Info size={14} />
                                )}
                                <span className="check-cat-pill">
                                  {CATEGORY_LABELS[f.category] || f.category}
                                </span>
                                {f.relatedSpecIds && f.relatedSpecIds.length > 0 && (
                                  <span className="check-related-wrap">
                                    <span className="muted-text">Lié à :</span>
                                    {f.relatedSpecIds.map((rid) => (
                                      <RefChip
                                        key={rid}
                                        code={rid}
                                        index={refIndex}
                                        onJumpToSpec={onJumpToSpec}
                                      />
                                    ))}
                                  </span>
                                )}
                              </div>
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
                                onJumpToSpec={onJumpToSpec}
                              />
                            </div>
                            {f.suggestion && (
                              <div className="check-finding-sug">
                                <strong>Suggestion :</strong>{' '}
                                <RichSpecText
                                  text={f.suggestion}
                                  index={refIndex}
                                  onJumpToSpec={onJumpToSpec}
                                />
                              </div>
                            )}
                          </div>
                        ))}
                      </div>
                    )}
                  </article>
                );
              })}
            </div>
          )}
        </>
      ) : (
        <div className="panel-card empty-state" style={{ flexDirection: 'column', gap: '0.75rem' }}>
          <ShieldCheck size={32} style={{ color: 'var(--navy)' }} />
          <div>
            <strong>Aucune vérification enregistrée pour ce projet</strong>
          </div>
          <p className="muted-text" style={{ maxWidth: '520px', margin: 0 }}>
            Cliquez sur <strong>Lancer la vérification (IA)</strong> pour auditer l'ensemble des{' '}
            {snapshot.specs.length} specs et {snapshot.entities.length} entités. Les résultats seront
            sauvegardés et signalés directement dans le menu Specs.
          </p>
        </div>
      )}
    </div>
  );
}
