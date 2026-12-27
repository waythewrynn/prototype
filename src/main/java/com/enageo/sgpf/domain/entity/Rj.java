package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.ClotureType;
import com.enageo.sgpf.domain.enums.StatutRj;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rj", uniqueConstraints = @UniqueConstraint(columnNames = {"projet_id", "date_rapport"}))
public class Rj {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_seq")
    @SequenceGenerator(name = "rj_seq", sequenceName = "SEQ_RJ", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "projet_id", nullable = false)
    private Projet projet;

    @Column(name = "date_rapport", nullable = false)
    private LocalDate dateRapport;

    @Column(name = "numero_jour", nullable = false)
    private int numeroJour;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "appareil_id")
    private Appareil appareil;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "devis_id")
    private Devis devis;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutRj statut = StatutRj.BROUILLON;

    @Enumerated(EnumType.STRING)
    @Column(name = "cloture_type", nullable = false, length = 30)
    private ClotureType clotureType = ClotureType.AUCUNE;

    @Column(name = "motif_cloture", length = 400)
    private String motifCloture;

    @Column(length = 100)
    private String auteur;

    @Column(length = 100)
    private String validateur;

    @Column(name = "date_validation")
    private LocalDateTime dateValidation;

    @Column(length = 1000)
    private String remarques;

    @OneToMany(mappedBy = "rj", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordre ASC")
    private List<RjPhase> rjPhases = new ArrayList<>();

    @OneToMany(mappedBy = "rj", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RjOperation> operations = new ArrayList<>();

    @OneToMany(mappedBy = "rj", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("profondeurDe ASC")
    private List<RjLithologie> lithologies = new ArrayList<>();

    @OneToMany(mappedBy = "rj", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RjNpt> npts = new ArrayList<>();

    @OneToMany(mappedBy = "rj", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RjImprevu> imprevus = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public LocalDate getDateRapport() { return dateRapport; }
    public void setDateRapport(LocalDate dateRapport) { this.dateRapport = dateRapport; }
    public int getNumeroJour() { return numeroJour; }
    public void setNumeroJour(int numeroJour) { this.numeroJour = numeroJour; }
    public Appareil getAppareil() { return appareil; }
    public void setAppareil(Appareil appareil) { this.appareil = appareil; }
    public Devis getDevis() { return devis; }
    public void setDevis(Devis devis) { this.devis = devis; }
    public StatutRj getStatut() { return statut; }
    public void setStatut(StatutRj statut) { this.statut = statut; }
    public ClotureType getClotureType() { return clotureType; }
    public void setClotureType(ClotureType clotureType) { this.clotureType = clotureType; }
    public String getMotifCloture() { return motifCloture; }
    public void setMotifCloture(String motifCloture) { this.motifCloture = motifCloture; }
    public String getAuteur() { return auteur; }
    public void setAuteur(String auteur) { this.auteur = auteur; }
    public String getValidateur() { return validateur; }
    public void setValidateur(String validateur) { this.validateur = validateur; }
    public LocalDateTime getDateValidation() { return dateValidation; }
    public void setDateValidation(LocalDateTime dateValidation) { this.dateValidation = dateValidation; }
    public String getRemarques() { return remarques; }
    public void setRemarques(String remarques) { this.remarques = remarques; }
    public List<RjPhase> getRjPhases() { return rjPhases; }
    public void setRjPhases(List<RjPhase> rjPhases) { this.rjPhases = rjPhases; }
    public List<RjOperation> getOperations() { return operations; }
    public void setOperations(List<RjOperation> operations) { this.operations = operations; }
    public List<RjLithologie> getLithologies() { return lithologies; }
    public void setLithologies(List<RjLithologie> lithologies) { this.lithologies = lithologies; }
    public List<RjNpt> getNpts() { return npts; }
    public void setNpts(List<RjNpt> npts) { this.npts = npts; }
    public List<RjImprevu> getImprevus() { return imprevus; }
    public void setImprevus(List<RjImprevu> imprevus) { this.imprevus = imprevus; }
}
