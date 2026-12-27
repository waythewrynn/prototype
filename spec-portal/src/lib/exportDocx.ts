import {
  Document,
  Packer,
  Paragraph,
  TextRun,
  HeadingLevel,
  Table,
  TableRow,
  TableCell,
  WidthType,
  BorderStyle,
  AlignmentType,
  ShadingType,
  PageBreak,
} from 'docx';
import { saveAs } from 'file-saver';
import type { ProjectSnapshot } from '../types/spec';

const NAVY = '0B2D6B';
const BLUE = '1D4ED8';
const LIGHT_BG = 'EEF4FF';
const BORDER_COLOR = 'CBD5E1';

const tableBorders = {
  top: { style: BorderStyle.SINGLE, size: 1, color: BORDER_COLOR },
  bottom: { style: BorderStyle.SINGLE, size: 1, color: BORDER_COLOR },
  left: { style: BorderStyle.SINGLE, size: 1, color: BORDER_COLOR },
  right: { style: BorderStyle.SINGLE, size: 1, color: BORDER_COLOR },
  insideHorizontal: { style: BorderStyle.SINGLE, size: 1, color: BORDER_COLOR },
  insideVertical: { style: BorderStyle.SINGLE, size: 1, color: BORDER_COLOR },
};

function headerCell(text: string, widthPct?: number) {
  return new TableCell({
    width: widthPct ? { size: widthPct, type: WidthType.PERCENTAGE } : undefined,
    shading: { type: ShadingType.CLEAR, fill: NAVY },
    children: [
      new Paragraph({
        children: [new TextRun({ text, bold: true, color: 'FFFFFF', size: 18 })],
      }),
    ],
  });
}

function bodyCell(text: string, bold = false) {
  return new TableCell({
    children: [
      new Paragraph({
        children: [new TextRun({ text: text || '—', bold, size: 18 })],
      }),
    ],
  });
}

export async function exportSnapshotToDocx(
  snapshot: ProjectSnapshot,
  refLabel: string
): Promise<void> {
  const today = new Date().toISOString().slice(0, 10);
  const children: (Paragraph | Table)[] = [];

  children.push(
    new Paragraph({
      spacing: { before: 1200, after: 200 },
      children: [new TextRun({ text: 'SPÉCIFICATION FONCTIONNELLE & MODÈLE DE DONNÉES', bold: true, color: BLUE, size: 24 })],
    }),
    new Paragraph({
      spacing: { after: 200 },
      children: [new TextRun({ text: snapshot.meta.name, bold: true, color: NAVY, size: 44 })],
    }),
    new Paragraph({
      spacing: { after: 500 },
      children: [new TextRun({ text: snapshot.meta.description || '', italics: true, color: '475569', size: 22 })],
    }),
    new Table({
      width: { size: 100, type: WidthType.PERCENTAGE },
      borders: tableBorders,
      rows: [
        new TableRow({ children: [headerCell('Version / Git Ref', 28), bodyCell(refLabel, true)] }),
        new TableRow({ children: [headerCell('Date d’export', 28), bodyCell(today)] }),
        new TableRow({ children: [headerCell('Spécifications', 28), bodyCell(`${snapshot.specs.length} exigences`)] }),
        new TableRow({ children: [headerCell('Entités structurelles', 28), bodyCell(`${snapshot.entities.length} entités`)] }),
      ],
    }),
    new Paragraph({ children: [new PageBreak()] })
  );

  // Section 1: Structural Entities
  children.push(
    new Paragraph({
      heading: HeadingLevel.HEADING_1,
      children: [new TextRun({ text: '1. Modèle Structurel (Entités)', color: NAVY })],
    })
  );

  snapshot.entities.forEach((ent, idx) => {
    children.push(
      new Paragraph({
        heading: HeadingLevel.HEADING_2,
        spacing: { before: 240, after: 80 },
        children: [new TextRun({ text: `1.${idx + 1} ${ent.name}`, color: BLUE })],
      }),
      new Paragraph({
        spacing: { after: 100 },
        children: [new TextRun({ text: ent.description, italics: true, size: 19 })],
      }),
      new Table({
        width: { size: 100, type: WidthType.PERCENTAGE },
        borders: tableBorders,
        rows: [
          new TableRow({
            tableHeader: true,
            children: [
              headerCell('Clé', 10),
              headerCell('Attribut', 24),
              headerCell('Type', 24),
              headerCell('Requis', 10),
              headerCell('Description', 32),
            ],
          }),
          ...ent.fields.map(
            (f) =>
              new TableRow({
                children: [
                  bodyCell(f.key || '—', Boolean(f.key)),
                  bodyCell(f.name, true),
                  bodyCell(f.type),
                  bodyCell(f.required ? 'Oui' : 'Non'),
                  bodyCell(f.description || '—'),
                ],
              })
          ),
        ],
      })
    );
  });

  children.push(new Paragraph({ children: [new PageBreak()] }));

  // Section 2: Functional Specs by Module
  children.push(
    new Paragraph({
      heading: HeadingLevel.HEADING_1,
      children: [new TextRun({ text: '2. Spécifications Fonctionnelles', color: NAVY })],
    })
  );

  snapshot.meta.modules.forEach((mod, idx) => {
    const reqs = snapshot.specs.filter((s) => s.moduleId === mod.id);
    if (reqs.length === 0) return;
    children.push(
      new Paragraph({
        heading: HeadingLevel.HEADING_2,
        spacing: { before: 260, after: 100 },
        children: [new TextRun({ text: `2.${idx + 1} ${mod.name} (${reqs.length})`, color: BLUE })],
      }),
      new Table({
        width: { size: 100, type: WidthType.PERCENTAGE },
        borders: tableBorders,
        rows: [
          new TableRow({
            tableHeader: true,
            children: [
              headerCell('ID', 10),
              headerCell('Sous-module', 16),
              headerCell('Comportement & Règles', 48),
              headerCell('Statut', 14),
              headerCell('Dépendances', 12),
            ],
          }),
          ...reqs.map((s) => {
            const details = [s.title, s.description !== s.title ? s.description : '', ...(s.businessRules || [])]
              .filter(Boolean)
              .join('\n');
            return new TableRow({
              children: [
                bodyCell(s.id, true),
                bodyCell(s.subModule),
                bodyCell(details),
                bodyCell(s.status, s.status === 'Validated' || s.status === 'Released'),
                bodyCell((s.dependencies || []).join(', ') || '—'),
              ],
            });
          }),
        ],
      })
    );
  });

  // Section 3: Sign-off
  children.push(
    new Paragraph({ children: [new PageBreak()] }),
    new Paragraph({
      heading: HeadingLevel.HEADING_1,
      children: [new TextRun({ text: '3. Validation & Visa', color: NAVY })],
    }),
    new Table({
      width: { size: 100, type: WidthType.PERCENTAGE },
      borders: tableBorders,
      rows: [
        new TableRow({
          children: [
            headerCell('Rôle', 28),
            headerCell('Nom & Prénom', 28),
            headerCell('Date', 18),
            headerCell('Visa / Signature', 26),
          ],
        }),
        ...['Représentant Métier', 'Responsable Projet / IT', 'Direction'].map(
          (role) =>
            new TableRow({
              children: [
                new TableCell({
                  shading: { type: ShadingType.CLEAR, fill: LIGHT_BG },
                  children: [new Paragraph({ children: [new TextRun({ text: role, bold: true, size: 18 })] })],
                }),
                bodyCell(''),
                bodyCell(''),
                new TableCell({
                  children: [new Paragraph({ spacing: { before: 240, after: 240 }, alignment: AlignmentType.CENTER, children: [new TextRun({ text: '' })] })],
                }),
              ],
            })
        ),
      ],
    })
  );

  const doc = new Document({ sections: [{ properties: {}, children }] });
  const blob = await Packer.toBlob(doc);
  const slug = snapshot.meta.name.toLowerCase().replace(/[^a-z0-9]+/g, '-');
  saveAs(blob, `${slug}-spec-${today}.docx`);
}
