package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "type_phase")
public class TypePhase {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "type_phase_seq")
    @SequenceGenerator(name = "type_phase_seq", sequenceName = "SEQ_TYPE_PHASE", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String libelle;

    @Column(name = "est_forage", nullable = false)
    private boolean estForage;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public boolean isEstForage() { return estForage; }
    public void setEstForage(boolean estForage) { this.estForage = estForage; }
}
