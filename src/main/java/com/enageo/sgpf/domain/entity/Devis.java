package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.StatutDevis;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "devis", uniqueConstraints = @UniqueConstraint(columnNames = {"projet_id", "version"}))
public class Devis {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "devis_seq")
    @SequenceGenerator(name = "devis_seq", sequenceName = "SEQ_DEVIS", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "projet_id", nullable = false)
    private Projet projet;

    @Column(nullable = false)
    private int version;

    @Column(name = "date_effet", nullable = false)
    private LocalDate dateEffet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutDevis statut = StatutDevis.BROUILLON;

    @Column(name = "motif_avenant", length = 300)
    private String motifAvenant;

    @OneToMany(mappedBy = "devis", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("code ASC")
    private List<DevisService> services = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public LocalDate getDateEffet() { return dateEffet; }
    public void setDateEffet(LocalDate dateEffet) { this.dateEffet = dateEffet; }
    public StatutDevis getStatut() { return statut; }
    public void setStatut(StatutDevis statut) { this.statut = statut; }
    public String getMotifAvenant() { return motifAvenant; }
    public void setMotifAvenant(String motifAvenant) { this.motifAvenant = motifAvenant; }
    public List<DevisService> getServices() { return services; }
    public void setServices(List<DevisService> services) { this.services = services; }
}
