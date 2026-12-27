package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.NatureRoche;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "rj_lithologie")
public class RjLithologie {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_litho_seq")
    @SequenceGenerator(name = "rj_litho_seq", sequenceName = "SEQ_RJ_LITHOLOGIE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rj_id", nullable = false)
    private Rj rj;

    @Column(name = "profondeur_de", nullable = false, precision = 19, scale = 4)
    private BigDecimal profondeurDe;

    @Column(name = "profondeur_a", nullable = false, precision = 19, scale = 4)
    private BigDecimal profondeurA;

    @Column(name = "nom_etage", nullable = false, length = 100)
    private String nomEtage;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature_roche", nullable = false, length = 30)
    private NatureRoche natureRoche;

    @Column(length = 400)
    private String commentaire;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rj getRj() { return rj; }
    public void setRj(Rj rj) { this.rj = rj; }
    public BigDecimal getProfondeurDe() { return profondeurDe; }
    public void setProfondeurDe(BigDecimal profondeurDe) { this.profondeurDe = profondeurDe; }
    public BigDecimal getProfondeurA() { return profondeurA; }
    public void setProfondeurA(BigDecimal profondeurA) { this.profondeurA = profondeurA; }
    public String getNomEtage() { return nomEtage; }
    public void setNomEtage(String nomEtage) { this.nomEtage = nomEtage; }
    public NatureRoche getNatureRoche() { return natureRoche; }
    public void setNatureRoche(NatureRoche natureRoche) { this.natureRoche = natureRoche; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
