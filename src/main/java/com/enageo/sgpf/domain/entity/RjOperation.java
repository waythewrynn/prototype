package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "rj_operation")
public class RjOperation {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "rj_op_seq")
    @SequenceGenerator(name = "rj_op_seq", sequenceName = "SEQ_RJ_OPERATION", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rj_id", nullable = false)
    private Rj rj;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "type_operation_id", nullable = false)
    private TypeOperation typeOperation;

    @Column(name = "nom_operation", nullable = false, length = 160)
    private String nomOperation;

    @Column(name = "parametres_json", length = 2000)
    private String parametresJson;

    @Column(length = 1000)
    private String commentaire;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Rj getRj() { return rj; }
    public void setRj(Rj rj) { this.rj = rj; }
    public TypeOperation getTypeOperation() { return typeOperation; }
    public void setTypeOperation(TypeOperation typeOperation) { this.typeOperation = typeOperation; }
    public String getNomOperation() { return nomOperation; }
    public void setNomOperation(String nomOperation) { this.nomOperation = nomOperation; }
    public String getParametresJson() { return parametresJson; }
    public void setParametresJson(String parametresJson) { this.parametresJson = parametresJson; }
    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
