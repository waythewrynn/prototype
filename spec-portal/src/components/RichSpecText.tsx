import { Fragment, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { ShieldCheck, FileText, Box } from 'lucide-react';
import type { ProjectSnapshot, SpecItem } from '../types/spec';
import { SpecStatusBadge } from './SpecTags';

export interface RuleLookupEntry {
  code: string;
  text: string;
  spec: SpecItem;
}

export interface ReferenceIndex {
  specMap: Map<string, SpecItem>;
  ruleMap: Map<string, RuleLookupEntry>;
  moduleMap: Map<string, string>;
}

export function buildReferenceIndex(snapshot: ProjectSnapshot): ReferenceIndex {
  const specMap = new Map<string, SpecItem>();
  const ruleMap = new Map<string, RuleLookupEntry>();
  const moduleMap = new Map<string, string>();

  for (const m of snapshot.meta.modules || []) {
    moduleMap.set(m.id, m.name);
  }

  for (const spec of snapshot.specs || []) {
    specMap.set(spec.id.toUpperCase(), spec);
    for (const rule of spec.businessRules || []) {
      const m = rule.match(/^\s*(RG-[A-Z0-9]+-\d+)\s*[:\-–]?\s*(.*)$/i);
      if (m) {
        const code = m[1].toUpperCase();
        ruleMap.set(code, {
          code,
          text: m[2]?.trim() || rule.trim(),
          spec,
        });
      }
    }
  }

  return { specMap, ruleMap, moduleMap };
}

interface TooltipCoords {
  top: number;
  left: number;
  above: boolean;
}

function computeTooltipPosition(anchor: HTMLElement): TooltipCoords {
  const rect = anchor.getBoundingClientRect();
  const cardWidth = 370;
  const estHeight = 220;
  const margin = 12;

  let left = rect.left;
  if (left + cardWidth > window.innerWidth - margin) {
    left = Math.max(margin, window.innerWidth - cardWidth - margin);
  }
  if (left < margin) left = margin;

  const spaceBelow = window.innerHeight - rect.bottom;
  const above = spaceBelow < estHeight && rect.top > estHeight;
  const top = above ? rect.top - 8 : rect.bottom + 8;

  return { top, left, above };
}

export function RefChip({
  code,
  index,
  onJumpToSpec,
  className = '',
  prefix = '',
}: {
  code: string;
  index: ReferenceIndex;
  onJumpToSpec?: (specId: string) => void;
  className?: string;
  prefix?: string;
}) {
  const upper = code.toUpperCase();
  const rule = index.ruleMap.get(upper);
  const spec = rule ? rule.spec : index.specMap.get(upper);

  const spanRef = useRef<HTMLButtonElement>(null);
  const [coords, setCoords] = useState<TooltipCoords | null>(null);

  if (!spec && !rule) {
    return <span>{code}</span>;
  }

  const handleEnter = () => {
    if (spanRef.current) {
      setCoords(computeTooltipPosition(spanRef.current));
    }
  };

  const handleLeave = () => {
    setCoords(null);
  };

  const handleClick = (e: React.MouseEvent) => {
    e.stopPropagation();
    setCoords(null);
    if (spec && onJumpToSpec) {
      onJumpToSpec(spec.id);
    }
  };

  const rarityClass = spec
    ? `wow-rarity-${spec.status.toLowerCase().replace(/\s+/g, '-')}`
    : 'wow-rarity-new';

  return (
    <>
      <button
        ref={spanRef}
        type="button"
        className={
          className ||
          `wow-ref-chip ${rule ? 'wow-ref-rule' : 'wow-ref-spec'} ${rarityClass}`
        }
        onMouseEnter={handleEnter}
        onMouseLeave={handleLeave}
        onFocus={handleEnter}
        onBlur={handleLeave}
        onClick={handleClick}
      >
        {prefix}
        {code}
      </button>

      {coords &&
        createPortal(
          <div
            className={`wow-tooltip ${rarityClass} ${coords.above ? 'wow-tooltip-above' : ''}`}
            style={{ top: `${coords.top}px`, left: `${coords.left}px` }}
            role="tooltip"
          >
            {rule ? (
              <>
                <div className="wow-tip-head">
                  <div className="wow-tip-id-row">
                    <ShieldCheck size={14} className="wow-tip-rule-icon" />
                    <span className="wow-tip-code">{rule.code}</span>
                    <span className="wow-tip-kind">Règle de gestion</span>
                  </div>
                  <SpecStatusBadge status={rule.spec.status} />
                </div>
                <div className="wow-tip-body">{rule.text}</div>
                <div className="wow-tip-parent">
                  <FileText size={12} />
                  <span>
                    <strong>{rule.spec.id}</strong> — {rule.spec.title}
                  </span>
                </div>
                {onJumpToSpec && (
                  <div className="wow-tip-foot">Cliquer pour ouvrir {rule.spec.id}</div>
                )}
              </>
            ) : (
              spec && (
                <>
                  <div className="wow-tip-head">
                    <div className="wow-tip-id-row">
                      <FileText size={14} />
                      <span className="wow-tip-code">{spec.id}</span>
                      <span className="wow-tip-sub">
                        {index.moduleMap.get(spec.moduleId) || spec.moduleId} › {spec.subModule}
                      </span>
                    </div>
                    <SpecStatusBadge status={spec.status} />
                  </div>
                  <div className="wow-tip-title">{spec.title}</div>
                  <div className="wow-tip-body">{spec.description}</div>
                  {spec.businessRules && spec.businessRules.length > 0 && (
                    <div className="wow-tip-rules">
                      <div className="wow-tip-section-lbl">Règles de gestion</div>
                      {spec.businessRules.slice(0, 2).map((r, i) => (
                        <div key={i} className="wow-tip-rule-line">
                          • {r}
                        </div>
                      ))}
                      {spec.businessRules.length > 2 && (
                        <div className="wow-tip-more">
                          +{spec.businessRules.length - 2} autre(s) règle(s)
                        </div>
                      )}
                    </div>
                  )}
                  {spec.entities && spec.entities.length > 0 && (
                    <div className="wow-tip-entities">
                      <Box size={11} />
                      {spec.entities.map((e) => (
                        <span key={e} className="wow-tip-ent">
                          {e}
                        </span>
                      ))}
                    </div>
                  )}
                  {onJumpToSpec && (
                    <div className="wow-tip-foot">Cliquer pour ouvrir {spec.id}</div>
                  )}
                </>
              )
            )}
          </div>,
          document.body
        )}
    </>
  );
}

const TOKEN_REGEX = /\b(RG-[A-Z0-9]+-\d+|[A-Z]{2,5}-\d{2,3})\b/g;

export function RichSpecText({
  text,
  index,
  onJumpToSpec,
}: {
  text: string;
  index: ReferenceIndex;
  onJumpToSpec?: (specId: string) => void;
}) {
  const parts = useMemo(() => {
    if (!text) return [];
    const out: { text: string; isCode: boolean }[] = [];
    let last = 0;
    for (const match of text.matchAll(TOKEN_REGEX)) {
      const start = match.index ?? 0;
      if (start > last) {
        out.push({ text: text.slice(last, start), isCode: false });
      }
      const token = match[0];
      const upper = token.toUpperCase();
      const exists = index.ruleMap.has(upper) || index.specMap.has(upper);
      out.push({ text: token, isCode: exists });
      last = start + token.length;
    }
    if (last < text.length) {
      out.push({ text: text.slice(last), isCode: false });
    }
    return out;
  }, [text, index]);

  return (
    <>
      {parts.map((p, idx) =>
        p.isCode ? (
          <RefChip key={idx} code={p.text} index={index} onJumpToSpec={onJumpToSpec} />
        ) : (
          <Fragment key={idx}>{p.text}</Fragment>
        )
      )}
    </>
  );
}
