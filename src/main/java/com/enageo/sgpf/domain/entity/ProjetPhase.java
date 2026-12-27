package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.StatutPhase;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projet_phase")
public class ProjetPhase {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "projet_phase_seq")
    @SequenceGenerator(name = "projet_phase_seq", sequenceName = "SEQ_PROJET_PHASE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "projet_id", nullable = false)
    private Projet projet;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "type_phase_id", nullable = false)
    private TypePhase typePhase;

    @Column(nullable = false)
    private int ordre;

    @Column(name = "date_debut_prevue")
    private LocalDate dateDebutPrevue;

    @Column(name = "date_fin_prevue")
    private LocalDate dateFinPrevue;

    @Column(name = "date_debut_reelle")
    private LocalDate dateDebutReelle;

    @Column(name = "date_fin_reelle")
    private LocalDate dateFinReelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutPhase statut = StatutPhase.PLANIFIEE;

    @Column(nullable = false)
    private boolean imprevue;

    @Column(name = "motif_ajout", length = 300)
    private String motifAjout;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "projet_phase_service", joinColumns = @JoinColumn(name = "projet_phase_id"))
    @Column(name = "code_service", length = 40)
    private List<String> serviceCodes = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public TypePhase getTypePhase() { return typePhase; }
    public void setTypePhase(TypePhase typePhase) { this.typePhase = typePhase; }
    public int getOrdre() { return ordre; }
    public void setOrdre(int ordre) { this.ordre = ordre; }
    public LocalDate getDateDebutPrevue() { return dateDebutPrevue; }
    public void setDateDebutPrevue(LocalDate dateDebutPrevue) { this.dateDebutPrevue = dateDebutPrevue; }
    public LocalDate getDateFinPrevue() { return dateFinPrevue; }
    public void setDateFinPrevue(LocalDate dateFinPrevue) { this.dateFinPrevue = dateFinPrevue; }
    public LocalDate getDateDebutReelle() { return dateDebutReelle; }
    public void setDateDebutReelle(LocalDate dateDebutReelle) { this.dateDebutReelle = dateDebutReelle; }
    public LocalDate getDateFinReelle() { return dateFinReelle; }
    public void setDateFinReelle(LocalDate dateFinReelle) { this.dateFinReelle = dateFinReelle; }
    public StatutPhase getStatut() { return statut; }
    public void setStatut(StatutPhase statut) { this.statut = statut; }
    public boolean isImprevue() { return imprevue; }
    public void setImprevue(boolean imprevue) { this.imprevue = imprevue; }
    public String getMotifAjout() { return motifAjout; }
    public void setMotifAjout(String motifAjout) { this.motifAjout = motifAjout; }
    public List<String> getServiceCodes() { return serviceCodes; }
    public void setServiceCodes(List<String> serviceCodes) { this.serviceCodes = serviceCodes; }
}
