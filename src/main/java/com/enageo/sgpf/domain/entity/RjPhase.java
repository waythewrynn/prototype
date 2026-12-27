package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rj_phase")
public class RjPhase {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_phase_seq")
    @SequenceGenerator(name = "rj_phase_seq", sequenceName = "SEQ_RJ_PHASE", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rj_id", nullable = false)
    private Rj rj;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "projet_phase_id", nullable = false)
    private ProjetPhase projetPhase;

    @Column(nullable = false)
    private int ordre;

    @Column(name = "phase_terminee_ce_jour", nullable = false)
    private boolean phaseTermineeCeJour;

    @OneToMany(mappedBy = "rjPhase", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RjServiceLigne> serviceLignes = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rj getRj() { return rj; }
    public void setRj(Rj rj) { this.rj = rj; }
    public ProjetPhase getProjetPhase() { return projetPhase; }
    public void setProjetPhase(ProjetPhase projetPhase) { this.projetPhase = projetPhase; }
    public int getOrdre() { return ordre; }
    public void setOrdre(int ordre) { this.ordre = ordre; }
    public boolean isPhaseTermineeCeJour() { return phaseTermineeCeJour; }
    public void setPhaseTermineeCeJour(boolean phaseTermineeCeJour) { this.phaseTermineeCeJour = phaseTermineeCeJour; }
    public List<RjServiceLigne> getServiceLignes() { return serviceLignes; }
    public void setServiceLignes(List<RjServiceLigne> serviceLignes) { this.serviceLignes = serviceLignes; }
}
