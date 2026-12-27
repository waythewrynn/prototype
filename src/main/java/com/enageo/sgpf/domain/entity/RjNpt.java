package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "rj_npt")
public class RjNpt {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_npt_seq")
    @SequenceGenerator(name = "rj_npt_seq", sequenceName = "SEQ_RJ_NPT", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rj_id", nullable = false)
    private Rj rj;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cause_npt_id", nullable = false)
    private CauseNpt causeNpt;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "entite_responsable_id", nullable = false)
    private EntiteResponsable entiteResponsable;

    @Column(name = "duree_heures", nullable = false, precision = 10, scale = 2)
    private BigDecimal dureeHeures;

    @Column(length = 400)
    private String commentaire;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rj getRj() { return rj; }
    public void setRj(Rj rj) { this.rj = rj; }
    public CauseNpt getCauseNpt() { return causeNpt; }
    public void setCauseNpt(CauseNpt causeNpt) { this.causeNpt = causeNpt; }
    public EntiteResponsable getEntiteResponsable() { return entiteResponsable; }
    public void setEntiteResponsable(EntiteResponsable entiteResponsable) { this.entiteResponsable = entiteResponsable; }
    public BigDecimal getDureeHeures() { return dureeHeures; }
    public void setDureeHeures(BigDecimal dureeHeures) { this.dureeHeures = dureeHeures; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
