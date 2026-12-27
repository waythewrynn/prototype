package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "attachement_service")
public class AttachementService {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "att_srv_seq")
    @SequenceGenerator(name = "att_srv_seq", sequenceName = "SEQ_ATTACHEMENT_SERVICE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attachement_id", nullable = false)
    private Attachement attachement;

    @Column(name = "code_service", nullable = false, length = 40)
    private String codeService;

    @Column(nullable = false, length = 200)
    private String designation;

    @Column(nullable = false, length = 30)
    private String unite;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantite;

    @Column(name = "prix_unitaire", nullable = false, precision = 19, scale = 4)
    private BigDecimal prixUnitaire;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal montant;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "is_forfait", nullable = false)
    private boolean forfait;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Attachement getAttachement() { return attachement; }
    public void setAttachement(Attachement attachement) { this.attachement = attachement; }
    public String getCodeService() { return codeService; }
    public void setCodeService(String codeService) { this.codeService = codeService; }
    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }
    public String getUnite() { return unite; }
    public void setUnite(String unite) { this.unite = unite; }
    public BigDecimal getQuantite() { return quantite; }
    public void setQuantite(BigDecimal quantite) { this.quantite = quantite; }
    public BigDecimal getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(BigDecimal prixUnitaire) { this.prixUnitaire = prixUnitaire; }
    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }
    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }
    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }
    public boolean isForfait() { return forfait; }
    public void setForfait(boolean forfait) { this.forfait = forfait; }
}
