package com.enageo.sgpf.external.adapter.h2;

import com.enageo.sgpf.domain.enums.ModeFacturation;
import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "ext_contrat")
public class ExtContratEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ext_contrat_seq")
    @SequenceGenerator(name = "ext_contrat_seq", sequenceName = "SEQ_EXT_CONTRAT", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String reference;

    @Column(name = "client_nom", nullable = false, length = 120)
    private String clientNom;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_facturation", nullable = false, length = 30)
    private ModeFacturation modeFacturation;

    @Column(nullable = false, length = 30)
    private String statut;

    @Column(name = "date_signature")
    private LocalDate dateSignature;

    @Column(name = "imported_in_sgpf", nullable = false)
    private boolean importedInSgpf = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getClientNom() { return clientNom; }
    public void setClientNom(String clientNom) { this.clientNom = clientNom; }
    public ModeFacturation getModeFacturation() { return modeFacturation; }
    public void setModeFacturation(ModeFacturation modeFacturation) { this.modeFacturation = modeFacturation; }
    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }
    public LocalDate getDateSignature() { return dateSignature; }
    public void setDateSignature(LocalDate dateSignature) { this.dateSignature = dateSignature; }
    public boolean isImportedInSgpf() { return importedInSgpf; }
    public void setImportedInSgpf(boolean importedInSgpf) { this.importedInSgpf = importedInSgpf; }
}
