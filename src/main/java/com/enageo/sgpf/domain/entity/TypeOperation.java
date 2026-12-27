package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "type_operation")
public class TypeOperation {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "type_op_seq")
    @SequenceGenerator(name = "type_op_seq", sequenceName = "SEQ_TYPE_OPERATION", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String libelle;

    @Column(name = "parametres_schema_json", nullable = false, length = 2000)
    private String parametresSchemaJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public String getParametresSchemaJson() { return parametresSchemaJson; }
    public void setParametresSchemaJson(String parametresSchemaJson) { this.parametresSchemaJson = parametresSchemaJson; }
}
