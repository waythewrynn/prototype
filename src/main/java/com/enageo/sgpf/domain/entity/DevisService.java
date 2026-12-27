package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.ForfaitMode;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "devis_service", uniqueConstraints = @UniqueConstraint(columnNames = {"devis_id", "code"}))
public class DevisService {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "devis_srv_seq")
    @SequenceGenerator(name = "devis_srv_seq", sequenceName = "SEQ_DEVIS_SERVICE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "devis_id", nullable = false)
    private Devis devis;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false, length = 200)
    private String designation;

    @Column(nullable = false, length = 30)
    private String unite;

    @Column(name = "prix_unitaire", nullable = false, precision = 19, scale = 4)
    private BigDecimal prixUnitaire;

    @Column(length = 80)
    private String categorie;

    @Column(name = "is_forfait", nullable = false)
    private boolean forfait;

    @Enumerated(EnumType.STRING)
    @Column(name = "forfait_mode", length = 30)
    private ForfaitMode forfaitMode;

    @Column(nullable = false)
    private boolean actif = true;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Devis getDevis() { return devis; }
    public void setDevis(Devis devis) { this.devis = devis; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }
    public String getUnite() { return unite; }
    public void setUnite(String unite) { this.unite = unite; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(BigDecimal prixUnitaire) { this.prixUnitaire = prixUnitaire; }
    public String getCategorie() { return categorie; }
    public void setCategorie(String categorie) { this.categorie = categorie; }
    public boolean isForfait() { return forfait; }
    public void setForfait(boolean forfait) { this.forfait = forfait; }
    public ForfaitMode getForfaitMode() { return forfaitMode; }
    public void setForfaitMode(ForfaitMode forfaitMode) { this.forfaitMode = forfaitMode; }
    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
}
