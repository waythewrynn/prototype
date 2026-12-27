package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.StatutFicheTechnique;
import com.enageo.sgpf.domain.enums.TypeFicheTechnique;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fiche_technique")
public class FicheTechnique {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "fiche_tech_seq")
    @SequenceGenerator(name = "fiche_tech_seq", sequenceName = "SEQ_FICHE_TECHNIQUE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "projet_id", nullable = false)
    private Projet projet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypeFicheTechnique type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutFicheTechnique statut = StatutFicheTechnique.BROUILLON;

    @Column(name = "puits_ref_ids_csv", length = 200)
    private String puitsReferenceIdsCsv;

    @Column(name = "duree_moyenne_prevue_jours", precision = 10, scale = 2)
    private BigDecimal dureeMoyennePrevueJours;

    @Column(name = "snapshot_json", length = 4000)
    private String snapshotJson;

    @Column(name = "date_generation", nullable = false)
    private LocalDateTime dateGeneration;

    @Column(name = "date_validation")
    private LocalDateTime dateValidation;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public TypeFicheTechnique getType() { return type; }
    public void setType(TypeFicheTechnique type) { this.type = type; }
    public StatutFicheTechnique getStatut() { return statut; }
    public void setStatut(StatutFicheTechnique statut) { this.statut = statut; }
    public String getPuitsReferenceIdsCsv() { return puitsReferenceIdsCsv; }
    public void setPuitsReferenceIdsCsv(String puitsReferenceIdsCsv) { this.puitsReferenceIdsCsv = puitsReferenceIdsCsv; }
    public BigDecimal getDureeMoyennePrevueJours() { return dureeMoyennePrevueJours; }
    public void setDureeMoyennePrevueJours(BigDecimal dureeMoyennePrevueJours) { this.dureeMoyennePrevueJours = dureeMoyennePrevueJours; }
    public String getSnapshotJson() { return snapshotJson; }
    public void setSnapshotJson(String snapshotJson) { this.snapshotJson = snapshotJson; }
    public LocalDateTime getDateGeneration() { return dateGeneration; }
    public void setDateGeneration(LocalDateTime dateGeneration) { this.dateGeneration = dateGeneration; }
    public LocalDateTime getDateValidation() { return dateValidation; }
    public void setDateValidation(LocalDateTime dateValidation) { this.dateValidation = dateValidation; }
}
