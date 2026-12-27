package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "rj_imprevu")
public class RjImprevu {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_imp_seq")
    @SequenceGenerator(name = "rj_imp_seq", sequenceName = "SEQ_RJ_IMPREVU", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rj_id", nullable = false)
    private Rj rj;

    @Column(name = "type_imprevu", nullable = false, length = 120)
    private String typeImprevu;

    @Column(name = "duree_heures", nullable = false, precision = 10, scale = 2)
    private BigDecimal dureeHeures = BigDecimal.ZERO;

    @Column(name = "jours_impact_delai", nullable = false)
    private int joursImpactDelai;

    @Column(length = 80)
    private String responsable;

    @Column(name = "affecte_date_fin", nullable = false)
    private boolean affecteDateFin = true;

    @Column(length = 500)
    private String commentaire;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rj getRj() { return rj; }
    public void setRj(Rj rj) { this.rj = rj; }
    public String getTypeImprevu() { return typeImprevu; }
    public void setTypeImprevu(String typeImprevu) { this.typeImprevu = typeImprevu; }
    public BigDecimal getDureeHeures() { return dureeHeures; }
    public void setDureeHeures(BigDecimal dureeHeures) { this.dureeHeures = dureeHeures; }
    public int getJoursImpactDelai() { return joursImpactDelai; }
    public void setJoursImpactDelai(int joursImpactDelai) { this.joursImpactDelai = joursImpactDelai; }
    public String getResponsable() { return responsable; }
    public void setResponsable(String responsable) { this.responsable = responsable; }
    public boolean isAffecteDateFin() { return affecteDateFin; }
    public void setAffecteDateFin(boolean affecteDateFin) { this.affecteDateFin = affecteDateFin; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
