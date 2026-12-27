package com.enageo.sgpf.external.adapter.h2;

import jakarta.persistence.*;

@Entity
@Table(name = "ext_programme")
public class ExtProgrammeEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ext_programme_seq")
    @SequenceGenerator(name = "ext_programme_seq", sequenceName = "SEQ_EXT_PROGRAMME", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contrat_id", nullable = false)
    private ExtContratEntity contrat;

    @Column(nullable = false, length = 60)
    private String code;

    @Column(nullable = false, length = 150)
    private String libelle;

    @Column(length = 500)
    private String description;

    @Column(name = "imported_in_sgpf", nullable = false)
    private boolean importedInSgpf = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ExtContratEntity getContrat() { return contrat; }
    public void setContrat(ExtContratEntity contrat) { this.contrat = contrat; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isImportedInSgpf() { return importedInSgpf; }
    public void setImportedInSgpf(boolean importedInSgpf) { this.importedInSgpf = importedInSgpf; }
}
