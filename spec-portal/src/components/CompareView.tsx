import { useEffect, useMemo, useState } from 'react';
import { GitCompare, ArrowRight, FileText, Box, Loader2 } from 'lucide-react';
import type { GitRef, ProjectSnapshot } from '../types/spec';
import { api } from '../lib/apiClient';
import { computeSideBySideDiff } from '../lib/lineDiff';

interface CompareViewProps {
  projectId: string;
  gitRefs: GitRef[];
  hasUncommitted: boolean;
}

interface DiffEntry {
  key: string;
  kind: 'spec' | 'entity';
  label: string;
  subtitle: string;
  status: 'added' | 'removed' | 'modified';
  leftRaw: string;
  rightRaw: string;
}

export function CompareView({ projectId, gitRefs, hasUncommitted }: CompareViewProps) {
  const defaultLeft =
    hasUncommitted && gitRefs[0]
      ? gitRefs[0].ref
      : gitRefs[1]?.ref || gitRefs[0]?.ref || 'WORKING';
  const defaultRight =
    hasUncommitted ? 'WORKING' : gitRefs[0]?.ref || 'WORKING';

  const [leftRef, setLeftRef] = useState(defaultLeft);
  const [rightRef, setRightRef] = useState(defaultRight);
  const [leftSnap, setLeftSnap] = useState<ProjectSnapshot | null>(null);
  const [rightSnap, setRightSnap] = useState<ProjectSnapshot | null>(null);
  const [loading, setLoading] = useState(false);
  const [kindFilter, setKindFilter] = useState<'all' | 'spec' | 'entity'>('all');
  const [selectedKey, setSelectedKey] = useState<string>('');

  useEffect(() => {
    setLeftRef(defaultLeft);
    setRightRef(defaultRight);
  }, [projectId]);

  useEffect(() => {
    let active = true;
    setLoading(true);
    Promise.all([
      api.getSnapshot(projectId, leftRef),
      api.getSnapshot(projectId, rightRef),
    ])
      .then(([l, r]) => {
        if (!active) return;
        setLeftSnap(l);
        setRightSnap(r);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId, leftRef, rightRef]);

  const entries = useMemo<DiffEntry[]>(() => {
    if (!leftSnap || !rightSnap) return [];
    const list: DiffEntry[] = [];

    // Compare specs
    const leftSpecs = new Map(leftSnap.specs.map((s) => [s.id, s]));
    const rightSpecs = new Map(rightSnap.specs.map((s) => [s.id, s]));
    const allSpecIds = [...new Set([...leftSpecs.keys(), ...rightSpecs.keys()])].sort((a, b) =>
      a.localeCompare(b, undefined, { numeric: true })
    );

    for (const id of allSpecIds) {
      const l = leftSpecs.get(id);
      const r = rightSpecs.get(id);
      const lRaw = (l?._rawYaml || '').trim();
      const rRaw = (r?._rawYaml || '').trim();
      if (lRaw === rRaw) continue;
      list.push({
        key: `spec:${id}`,
        kind: 'spec',
        label: id,
        subtitle: (r || l)?.title || '',
        status: !l ? 'added' : !r ? 'removed' : 'modified',
        leftRaw: lRaw,
        rightRaw: rRaw,
      });
    }

    // Compare entities
    const leftEnts = new Map(leftSnap.entities.map((e) => [e.name, e]));
    const rightEnts = new Map(rightSnap.entities.map((e) => [e.name, e]));
    const allEntNames = [...new Set([...leftEnts.keys(), ...rightEnts.keys()])].sort();

    for (const name of allEntNames) {
      const l = leftEnts.get(name);
      const r = rightEnts.get(name);
      const lRaw = (l?._rawYaml || '').trim();
      const rRaw = (r?._rawYaml || '').trim();
      if (lRaw === rRaw) continue;
      list.push({
        key: `entity:${name}`,
        kind: 'entity',
        label: name,
        subtitle: (r || l)?.description || '',
        status: !l ? 'added' : !r ? 'removed' : 'modified',
        leftRaw: lRaw,
        rightRaw: rRaw,
      });
    }

    return list;
  }, [leftSnap, rightSnap]);

  const visibleEntries = useMemo(
    () => entries.filter((e) => kindFilter === 'all' || e.kind === kindFilter),
    [entries, kindFilter]
  );

  const activeEntry =
    visibleEntries.find((e) => e.key === selectedKey) || visibleEntries[0] || null;

  const sideBySideRows = useMemo(
    () => (activeEntry ? computeSideBySideDiff(activeEntry.leftRaw, activeEntry.rightRaw) : []),
    [activeEntry]
  );

  const formatRefLabel = (ref: string) => {
    if (ref === 'WORKING') return 'Working Copy (non committé)';
    const found = gitRefs.find((r) => r.ref === ref);
    if (!found) return ref;
    const tagStr = found.tags.length ? `[${found.tags.join(', ')}] ` : '';
    return `${tagStr}${found.shortHash} — ${found.message}`;
  };

  const addedCount = entries.filter((e) => e.status === 'added').length;
  const modCount = entries.filter((e) => e.status === 'modified').length;
  const remCount = entries.filter((e) => e.status === 'removed').length;

  return (
    <div className="workspace-stack">
      <div className="compare-toolbar">
        <div className="compare-toolbar-title">
          <GitCompare size={18} />
          <div>
            <h2>Comparaison Side-by-Side (Git)</h2>
            <span className="muted-text">
              Sélectionnez deux checkouts / commits / tags pour inspecter chaque spec et entité côte à côte.
            </span>
          </div>
        </div>

        <div className="compare-ref-pickers">
          <select value={leftRef} onChange={(e) => setLeftRef(e.target.value)} aria-label="Base">
            <option value="WORKING">Working Copy (Live)</option>
            {gitRefs.map((r) => (
              <option key={r.ref} value={r.ref}>
                {r.tags.length ? `[${r.tags.join(', ')}] ` : ''}
                {r.shortHash} · {r.message} ({r.date})
              </option>
            ))}
          </select>
          <ArrowRight size={16} />
          <select value={rightRef} onChange={(e) => setRightRef(e.target.value)} aria-label="Target">
            <option value="WORKING">Working Copy (Live)</option>
            {gitRefs.map((r) => (
              <option key={r.ref} value={r.ref}>
                {r.tags.length ? `[${r.tags.join(', ')}] ` : ''}
                {r.shortHash} · {r.message} ({r.date})
              </option>
            ))}
          </select>
        </div>
      </div>

      <div className="compare-summary-bar">
        <div className="compare-filter-pills">
          <button
            className={`pill-btn ${kindFilter === 'all' ? 'active' : ''}`}
            onClick={() => setKindFilter('all')}
          >
            Tout ({entries.length})
          </button>
          <button
            className={`pill-btn ${kindFilter === 'spec' ? 'active' : ''}`}
            onClick={() => setKindFilter('spec')}
          >
            Specs ({entries.filter((e) => e.kind === 'spec').length})
          </button>
          <button
            className={`pill-btn ${kindFilter === 'entity' ? 'active' : ''}`}
            onClick={() => setKindFilter('entity')}
          >
            Entités ({entries.filter((e) => e.kind === 'entity').length})
          </button>
        </div>
        <div className="compare-counts">
          <span className="diff-badge-add">+{addedCount} ajoutés</span>
          <span className="diff-badge-mod">~{modCount} modifiés</span>
          {remCount > 0 && <span className="diff-badge-rem">-{remCount} supprimés</span>}
        </div>
      </div>

      {loading ? (
        <div className="empty-state">
          <Loader2 size={18} className="spin" /> Chargement des snapshots Git...
        </div>
      ) : visibleEntries.length === 0 ? (
        <div className="empty-state">
          Aucune différence détectée entre ces deux révisions Git.
        </div>
      ) : (
        <div className="intellij-diff-layout">
          {/* Left Changed Files Tree */}
          <aside className="diff-tree-pane">
            <div className="diff-tree-head">Fichiers modifiés ({visibleEntries.length})</div>
            <div className="diff-tree-list">
              {visibleEntries.map((entry) => (
                <button
                  key={entry.key}
                  className={`diff-tree-item ${activeEntry?.key === entry.key ? 'active' : ''}`}
                  onClick={() => setSelectedKey(entry.key)}
                >
                  <span className="diff-tree-icon">
                    {entry.kind === 'spec' ? <FileText size={13} /> : <Box size={13} />}
                  </span>
                  <div className="diff-tree-meta">
                    <div className="diff-tree-name">{entry.label}</div>
                    <div className="diff-tree-sub">{entry.subtitle}</div>
                  </div>
                  <span className={`diff-letter diff-letter-${entry.status}`}>
                    {entry.status === 'added' ? 'A' : entry.status === 'removed' ? 'D' : 'M'}
                  </span>
                </button>
              ))}
            </div>
          </aside>

          {/* Right IntelliJ Two-Pane Side-by-Side Diff */}
          <section className="intellij-pane">
            {activeEntry && (
              <>
                <div className="intellij-pane-headers">
                  <div className="intellij-col-header intellij-col-left">
                    <span>
                      {activeEntry.kind === 'spec' ? 'specs/' : 'entities/'}
                      {activeEntry.label}.yaml
                    </span>
                    <span className="col-ref-tag">{formatRefLabel(leftRef)}</span>
                  </div>
                  <div className="intellij-col-header intellij-col-right">
                    <span>
                      {activeEntry.kind === 'spec' ? 'specs/' : 'entities/'}
                      {activeEntry.label}.yaml
                    </span>
                    <span className="col-ref-tag">{formatRefLabel(rightRef)}</span>
                  </div>
                </div>

                <div className="intellij-rows">
                  {sideBySideRows.map((row, idx) => (
                    <div key={idx} className={`ij-row ij-row-${row.type}`}>
                      {/* Left Cell */}
                      <div className={`ij-cell ij-left ij-left-${row.type}`}>
                        <span className="ij-lnum">{row.leftNum ?? ''}</span>
                        <div className="ij-code">
                          {row.leftTokens
                            ? row.leftTokens.map((t, ti) => (
                                <span key={ti} className={t.changed ? 'ij-word-del' : ''}>
                                  {t.text}
                                </span>
                              ))
                            : row.leftText}
                        </div>
                      </div>
                      {/* Right Cell */}
                      <div className={`ij-cell ij-right ij-right-${row.type}`}>
                        <span className="ij-lnum">{row.rightNum ?? ''}</span>
                        <div className="ij-code">
                          {row.rightTokens
                            ? row.rightTokens.map((t, ti) => (
                                <span key={ti} className={t.changed ? 'ij-word-add' : ''}>
                                  {t.text}
                                </span>
                              ))
                            : row.rightText}
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              </>
            )}
          </section>
        </div>
      )}
    </div>
  );
}
