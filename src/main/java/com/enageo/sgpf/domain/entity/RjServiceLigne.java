package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "rj_service_ligne")
public class RjServiceLigne {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_srv_seq")
    @SequenceGenerator(name = "rj_srv_seq", sequenceName = "SEQ_RJ_SERVICE_LIGNE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rj_phase_id", nullable = false)
    private RjPhase rjPhase;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "devis_service_id", nullable = false)
    private DevisService devisService;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantite = BigDecimal.ZERO;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public RjPhase getRjPhase() { return rjPhase; }
    public void setRjPhase(RjPhase rjPhase) { this.rjPhase = rjPhase; }
    public DevisService getDevisService() { return devisService; }
    public void setDevisService(DevisService devisService) { this.devisService = devisService; }
    public BigDecimal getQuantite() { return quantite; }
    public void setQuantite(BigDecimal quantite) { this.quantite = quantite; }
}
