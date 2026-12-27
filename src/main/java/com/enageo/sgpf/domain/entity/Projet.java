package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.ModeFacturation;
import com.enageo.sgpf.domain.enums.StatutProjet;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "projet")
public class Projet {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "projet_seq")
    @SequenceGenerator(name = "projet_seq", sequenceName = "SEQ_PROJET", allocationSize = 1)
    private Long id;

    @Column(nullable = false, length = 140)
    private String nom;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "puits_id", nullable = false)
    private Puits puits;

    @Column(name = "ext_contrat_id", nullable = false)
    private Long externalContratId;

    @Column(name = "ext_contrat_ref", nullable = false, length = 80)
    private String externalContratRef;

    @Column(name = "ext_client_nom", nullable = false, length = 120)
    private String externalClientNom;

    @Column(name = "ext_programme_id", nullable = false)
    private Long externalProgrammeId;

    @Column(name = "ext_programme_libelle", nullable = false, length = 150)
    private String externalProgrammeLibelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode_facturation", nullable = false, length = 30)
    private ModeFacturation modeFacturation;

    @Column(name = "date_debut_prevue")
    private LocalDate dateDebutPrevue;

    @Column(name = "date_fin_prevue")
    private LocalDate dateFinPrevue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutProjet statut = StatutProjet.PLANIFIE;

    @Column(name = "motif_cloture", length = 400)
    private String motifCloture;

    @OneToOne(mappedBy = "projet", cascade = CascadeType.ALL, orphanRemoval = true)
    private Ods ods;

    @OneToMany(mappedBy = "projet", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordre ASC")
    private List<ProjetPhase> phases = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public Puits getPuits() { return puits; }
    public void setPuits(Puits puits) { this.puits = puits; }
    public Long getExternalContratId() { return externalContratId; }
    public void setExternalContratId(Long externalContratId) { this.externalContratId = externalContratId; }
    public String getExternalContratRef() { return externalContratRef; }
    public void setExternalContratRef(String externalContratRef) { this.externalContratRef = externalContratRef; }
    public String getExternalClientNom() { return externalClientNom; }
    public void setExternalClientNom(String externalClientNom) { this.externalClientNom = externalClientNom; }
    public Long getExternalProgrammeId() { return externalProgrammeId; }
    public void setExternalProgrammeId(Long externalProgrammeId) { this.externalProgrammeId = externalProgrammeId; }
    public String getExternalProgrammeLibelle() { return externalProgrammeLibelle; }
    public void setExternalProgrammeLibelle(String externalProgrammeLibelle) { this.externalProgrammeLibelle = externalProgrammeLibelle; }
    public ModeFacturation getModeFacturation() { return modeFacturation; }
    public void setModeFacturation(ModeFacturation modeFacturation) { this.modeFacturation = modeFacturation; }
    public LocalDate getDateDebutPrevue() { return dateDebutPrevue; }
    public void setDateDebutPrevue(LocalDate dateDebutPrevue) { this.dateDebutPrevue = dateDebutPrevue; }
    public LocalDate getDateFinPrevue() { return dateFinPrevue; }
    public void setDateFinPrevue(LocalDate dateFinPrevue) { this.dateFinPrevue = dateFinPrevue; }
    public StatutProjet getStatut() { return statut; }
    public void setStatut(StatutProjet statut) { this.statut = statut; }
    public String getMotifCloture() { return motifCloture; }
    public void setMotifCloture(String motifCloture) { this.motifCloture = motifCloture; }
    public Ods getOds() { return ods; }
    public void setOds(Ods ods) { this.ods = ods; }
    public List<ProjetPhase> getPhases() { return phases; }
    public void setPhases(List<ProjetPhase> phases) { this.phases = phases; }
}
