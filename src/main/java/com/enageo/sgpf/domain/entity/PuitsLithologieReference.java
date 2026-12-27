package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.NatureRoche;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "puits_lithologie_ref")
public class PuitsLithologieReference {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "puits_litho_seq")
    @SequenceGenerator(name = "puits_litho_seq", sequenceName = "SEQ_PUITS_LITHO_REF", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "puits_id", nullable = false)
    private Puits puits;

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
    public Puits getPuits() { return puits; }
    public void setPuits(Puits puits) { this.puits = puits; }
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
