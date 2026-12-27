package com.enageo.sgpf.external.adapter.h2;

import com.enageo.sgpf.domain.enums.ForfaitMode;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "ext_service", uniqueConstraints = @UniqueConstraint(columnNames = {"programme_id", "code"}))
public class ExtServiceEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ext_service_seq")
    @SequenceGenerator(name = "ext_service_seq", sequenceName = "SEQ_EXT_SERVICE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "programme_id", nullable = false)
    private ExtProgrammeEntity programme;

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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public ExtProgrammeEntity getProgramme() { return programme; }
    public void setProgramme(ExtProgrammeEntity programme) { this.programme = programme; }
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
}
