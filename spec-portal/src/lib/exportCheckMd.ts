import { saveAs } from 'file-saver';
import type { CheckFinding, CheckReport, ProjectSnapshot } from '../types/spec';

const CATEGORY_LABELS: Record<CheckFinding['category'], string> = {
  contradiction: 'Contradiction',
  gap: 'Manque / Gap',
  entity_mismatch: 'Écart Entité',
  clarity: 'Clarté / Grammaire',
};

const SEVERITY_META: {
  key: CheckFinding['severity'];
  heading: string;
  badge: string;
}[] = [
  { key: 'error', heading: 'Erreurs critiques', badge: 'ERREUR' },
  { key: 'warning', heading: 'Avertissements', badge: 'AVERTISSEMENT' },
  { key: 'info', heading: 'Notes & Clarté', badge: 'INFO' },
];

function formatDateLabel(raw: string): string {
  if (!raw) return new Date().toISOString().slice(0, 16).replace('T', ' ');
  if (raw.startsWith('ts:')) {
    const secs = Number(raw.slice(3));
    if (!Number.isNaN(secs) && secs > 0) {
      return new Date(secs * 1000).toISOString().slice(0, 16).replace('T', ' ');
    }
  }
  return raw;
}

export function buildCheckReportMarkdown(
  snapshot: ProjectSnapshot,
  report: CheckReport
): string {
  const specMap = new Map(snapshot.specs.map((s) => [s.id, s]));
  const moduleMap = new Map(snapshot.meta.modules.map((m) => [m.id, m.name]));
  const findings = report.findings || [];

  const errCount = findings.filter((f) => f.severity === 'error').length;
  const warnCount = findings.filter((f) => f.severity === 'warning').length;
  const infoCount = findings.filter((f) => f.severity === 'info').length;
  const affectedSpecs = new Set(findings.map((f) => f.specId)).size;

  const lines: string[] = [];

  lines.push(`# Rapport de Vérification des Spécifications — ${snapshot.meta.name}`);
  lines.push('');
  lines.push(`- **Date d'analyse :** ${formatDateLabel(report.checkedAt)}`);
  lines.push(`- **Périmètre audité :** ${snapshot.specs.length} spécifications · ${snapshot.entities.length} entités`);
  lines.push(`- **Specs concernées :** ${affectedSpecs} / ${snapshot.specs.length}`);
  lines.push(`- **Bilan :** ${errCount} erreur(s) · ${warnCount} avertissement(s) · ${infoCount} note(s) (${findings.length} au total)`);
  lines.push('');
  lines.push('## Synthèse globale');
  lines.push('');
  lines.push(report.summary || 'Vérification terminée.');
  lines.push('');

  // Summary table by category
  const cats: CheckFinding['category'][] = ['contradiction', 'entity_mismatch', 'gap', 'clarity'];
  lines.push('## Répartition par catégorie');
  lines.push('');
  lines.push('| Catégorie | Erreurs | Avertissements | Notes | Total |');
  lines.push('| :--- | :---: | :---: | :---: | :---: |');
  for (const cat of cats) {
    const sub = findings.filter((f) => f.category === cat);
    const e = sub.filter((f) => f.severity === 'error').length;
    const w = sub.filter((f) => f.severity === 'warning').length;
    const i = sub.filter((f) => f.severity === 'info').length;
    lines.push(`| ${CATEGORY_LABELS[cat]} | ${e} | ${w} | ${i} | **${sub.length}** |`);
  }
  lines.push('');
  lines.push('---');
  lines.push('');

  // Detailed sections grouped by severity
  for (const sev of SEVERITY_META) {
    const group = findings.filter((f) => f.severity === sev.key);
    if (group.length === 0) continue;

    lines.push(`## ${sev.heading} (${group.length})`);
    lines.push('');

    for (const f of group) {
      const spec = specMap.get(f.specId);
      const specTitle = spec ? ` — ${spec.title}` : '';
      const modName = spec ? moduleMap.get(spec.moduleId) || spec.moduleId : '';
      const metaParts = [
        `\`${sev.badge}\``,
        `**${CATEGORY_LABELS[f.category] || f.category}**`,
        spec ? `Module : ${modName} › ${spec.subModule}` : null,
        spec ? `Statut : \`${spec.status}\`` : null,
        f.relatedSpecIds && f.relatedSpecIds.length > 0
          ? `Lié à : ${f.relatedSpecIds.map((id) => `\`${id}\``).join(', ')}`
          : null,
      ].filter(Boolean);

      lines.push(`### - [ ] \`${f.specId}\`${specTitle} *(réf. ${f.id})*`);
      lines.push('');
      lines.push(`> ${metaParts.join(' · ')}`);
      lines.push('');
      lines.push(`- **Cause :** ${f.message}`);
      if (f.suggestion) {
        lines.push(`- **Suggestion :** ${f.suggestion}`);
      } else {
        lines.push(`- **Suggestion :** *À préciser lors de la revue.*`);
      }
      lines.push('');
    }
  }

  return lines.join('\n');
}

export function exportCheckReportToMd(
  snapshot: ProjectSnapshot,
  report: CheckReport
): void {
  const md = buildCheckReportMarkdown(snapshot, report);
  const slug = (snapshot.meta.name || 'project')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '');
  const today = new Date().toISOString().slice(0, 10);
  const blob = new Blob([md], { type: 'text/markdown;charset=utf-8' });
  saveAs(blob, `${slug}-check-suggestions-${today}.md`);
}
