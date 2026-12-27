package com.enageo.sgpf.domain.entity;

import com.enageo.sgpf.domain.enums.StatutAppareil;
import jakarta.persistence.*;

@Entity
@Table(name = "appareil")
public class Appareil {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "appareil_seq")
    @SequenceGenerator(name = "appareil_seq", sequenceName = "SEQ_APPAREIL", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String nom;

    @Column(name = "type_appareil", nullable = false, length = 80)
    private String typeAppareil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutAppareil statut = StatutAppareil.DISPONIBLE;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getTypeAppareil() { return typeAppareil; }
    public void setTypeAppareil(String typeAppareil) { this.typeAppareil = typeAppareil; }
    public StatutAppareil getStatut() { return statut; }
    public void setStatut(StatutAppareil statut) { this.statut = statut; }
}
