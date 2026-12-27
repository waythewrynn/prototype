package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "entite_responsable")
public class EntiteResponsable {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ent_resp_seq")
    @SequenceGenerator(name = "ent_resp_seq", sequenceName = "SEQ_ENTITE_RESPONSABLE", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String libelle;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
}
