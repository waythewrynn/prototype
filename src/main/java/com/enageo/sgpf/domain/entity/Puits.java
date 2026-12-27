package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "puits")
public class Puits {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "puits_seq")
    @SequenceGenerator(name = "puits_seq", sequenceName = "SEQ_PUITS", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String nom;

    @Column(nullable = false, length = 100)
    private String bassin;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    @Column(name = "profondeur_cible", nullable = false, precision = 19, scale = 4)
    private BigDecimal profondeurCible;

    @Column(name = "historique_termine", nullable = false)
    private boolean historiqueTermine;

    @Column(name = "duree_production_jours")
    private Integer dureeProductionJours;

    @OneToMany(mappedBy = "puits", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("profondeurDe ASC")
    private List<PuitsLithologieReference> lithologiesReference = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getBassin() { return bassin; }
    public void setBassin(String bassin) { this.bassin = bassin; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public BigDecimal getProfondeurCible() { return profondeurCible; }
    public void setProfondeurCible(BigDecimal profondeurCible) { this.profondeurCible = profondeurCible; }
    public boolean isHistoriqueTermine() { return historiqueTermine; }
    public void setHistoriqueTermine(boolean historiqueTermine) { this.historiqueTermine = historiqueTermine; }
    public Integer getDureeProductionJours() { return dureeProductionJours; }
    public void setDureeProductionJours(Integer dureeProductionJours) { this.dureeProductionJours = dureeProductionJours; }
    public List<PuitsLithologieReference> getLithologiesReference() { return lithologiesReference; }
    public void setLithologiesReference(List<PuitsLithologieReference> lithologiesReference) { this.lithologiesReference = lithologiesReference; }
}
