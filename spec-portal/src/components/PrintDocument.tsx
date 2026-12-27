import type { ProjectSnapshot } from '../types/spec';

export function PrintDocument({
  snapshot,
  refLabel,
}: {
  snapshot: ProjectSnapshot;
  refLabel: string;
}) {
  const today = new Date().toISOString().slice(0, 10);

  return (
    <div className="print-only-doc">
      <div className="print-cover">
        <div className="print-brand">SPEC STUDIO — CAHIER DE SPÉCIFICATION</div>
        <h1>{snapshot.meta.name}</h1>
        <p className="print-subtitle">{snapshot.meta.description}</p>
        <table className="print-table">
          <tbody>
            <tr>
              <th>Version / Git Ref</th>
              <td>{refLabel}</td>
              <th>Date</th>
              <td>{today}</td>
            </tr>
            <tr>
              <th>Spécifications</th>
              <td>{snapshot.specs.length}</td>
              <th>Entités</th>
              <td>{snapshot.entities.length}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <section className="print-section page-break">
        <h2>1. Modèle Structurel (Entités)</h2>
        {snapshot.entities.map((ent, idx) => (
          <div key={ent.name} className="print-module">
            <h3>
              1.{idx + 1} {ent.name}
            </h3>
            <p>{ent.description}</p>
            <table className="print-table">
              <thead>
                <tr>
                  <th style={{ width: '9%' }}>Clé</th>
                  <th style={{ width: '24%' }}>Attribut</th>
                  <th style={{ width: '24%' }}>Type</th>
                  <th style={{ width: '9%' }}>Req.</th>
                  <th>Description</th>
                </tr>
              </thead>
              <tbody>
                {ent.fields.map((f, i) => (
                  <tr key={i}>
                    <td>{f.key || '—'}</td>
                    <td><strong>{f.name}</strong></td>
                    <td>{f.type}</td>
                    <td>{f.required ? 'Oui' : 'Non'}</td>
                    <td>{f.description || '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        ))}
      </section>

      <section className="print-section page-break">
        <h2>2. Spécifications Fonctionnelles</h2>
        {snapshot.meta.modules.map((mod, idx) => {
          const reqs = snapshot.specs.filter((s) => s.moduleId === mod.id);
          if (reqs.length === 0) return null;
          return (
            <div key={mod.id} className="print-module">
              <h3>
                2.{idx + 1} {mod.name} ({reqs.length})
              </h3>
              <table className="print-table">
                <thead>
                  <tr>
                    <th style={{ width: '10%' }}>ID</th>
                    <th style={{ width: '16%' }}>Sous-module</th>
                    <th style={{ width: '48%' }}>Comportement &amp; Règles</th>
                    <th style={{ width: '14%' }}>Statut</th>
                    <th style={{ width: '12%' }}>Dépendances</th>
                  </tr>
                </thead>
                <tbody>
                  {reqs.map((s) => (
                    <tr key={s.id}>
                      <td><strong>{s.id}</strong></td>
                      <td>{s.subModule}</td>
                      <td>
                        <div><strong>{s.title}</strong></div>
                        {s.description !== s.title && <div>{s.description}</div>}
                        {s.businessRules?.length > 0 && (
                          <ul>
                            {s.businessRules.map((r, ri) => (
                              <li key={ri}>{r}</li>
                            ))}
                          </ul>
                        )}
                      </td>
                      <td><strong>{s.status}</strong></td>
                      <td>{(s.dependencies || []).join(', ') || '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          );
        })}
      </section>

      <section className="print-section page-break">
        <h2>3. Validation &amp; Visa</h2>
        <table className="print-table">
          <thead>
            <tr>
              <th>Rôle</th>
              <th>Nom &amp; Prénom</th>
              <th>Date</th>
              <th>Visa / Signature</th>
            </tr>
          </thead>
          <tbody>
            {['Représentant Métier', 'Responsable Projet / IT', 'Direction'].map((role) => (
              <tr key={role}>
                <td><strong>{role}</strong></td>
                <td></td>
                <td></td>
                <td style={{ height: '48px' }}></td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>
    </div>
  );
}
