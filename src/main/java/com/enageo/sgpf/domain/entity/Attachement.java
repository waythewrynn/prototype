package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.StatutAttachement;
import com.enageo.sgpf.domain.enums.TypeAttachement;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "attachement", uniqueConstraints = @UniqueConstraint(columnNames = {"projet_id", "type", "periode_debut", "revision"}))
public class Attachement {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "attachement_seq")
    @SequenceGenerator(name = "attachement_seq", sequenceName = "SEQ_ATTACHEMENT", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "projet_id", nullable = false)
    private Projet projet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TypeAttachement type;

    @Column(name = "periode_debut", nullable = false)
    private LocalDate periodeDebut;

    @Column(name = "periode_fin", nullable = false)
    private LocalDate periodeFin;

    @Column(nullable = false)
    private int revision = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutAttachement statut = StatutAttachement.BROUILLON;

    @Column(name = "a_recalculer", nullable = false)
    private boolean aRecalculer;

    @Column(name = "montant_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal montantTotal = BigDecimal.ZERO;

    @Column(name = "motif_annulation", length = 400)
    private String motifAnnulation;

    @Column(name = "date_generation", nullable = false)
    private LocalDateTime dateGeneration;

    @Column(name = "date_emission")
    private LocalDateTime dateEmission;

    @OneToMany(mappedBy = "attachement", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("codeService ASC, dateDebut ASC")
    private List<AttachementService> lignes = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public TypeAttachement getType() { return type; }
    public void setType(TypeAttachement type) { this.type = type; }
    public LocalDate getPeriodeDebut() { return periodeDebut; }
    public void setPeriodeDebut(LocalDate periodeDebut) { this.periodeDebut = periodeDebut; }
    public LocalDate getPeriodeFin() { return periodeFin; }
    public void setPeriodeFin(LocalDate periodeFin) { this.periodeFin = periodeFin; }
    public int getRevision() { return revision; }
    public void setRevision(int revision) { this.revision = revision; }
    public StatutAttachement getStatut() { return statut; }
    public void setStatut(StatutAttachement statut) { this.statut = statut; }
    public boolean isaRecalculer() { return aRecalculer; }
    public boolean isARecalculer() { return aRecalculer; }
    public void setARecalculer(boolean aRecalculer) { this.aRecalculer = aRecalculer; }
    public BigDecimal getMontantTotal() { return montantTotal; }
    public void setMontantTotal(BigDecimal montantTotal) { this.montantTotal = montantTotal; }
    public String getMotifAnnulation() { return motifAnnulation; }
    public void setMotifAnnulation(String motifAnnulation) { this.motifAnnulation = motifAnnulation; }
    public LocalDateTime getDateGeneration() { return dateGeneration; }
    public void setDateGeneration(LocalDateTime dateGeneration) { this.dateGeneration = dateGeneration; }
    public LocalDateTime getDateEmission() { return dateEmission; }
    public void setDateEmission(LocalDateTime dateEmission) { this.dateEmission = dateEmission; }
    public List<AttachementService> getLignes() { return lignes; }
    public void setLignes(List<AttachementService> lignes) { this.lignes = lignes; }
}
