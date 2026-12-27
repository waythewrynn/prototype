package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "cause_npt")
public class CauseNpt {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "cause_npt_seq")
    @SequenceGenerator(name = "cause_npt_seq", sequenceName = "SEQ_CAUSE_NPT", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 220)
    private String libelle;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "parent_id")
    private CauseNpt parent;

    @OneToMany(mappedBy = "parent", fetch = FetchType.EAGER)
    private List<CauseNpt> children = new ArrayList<>();

    public boolean isLeaf() {
        return children == null || children.isEmpty();
    }

    public String getFullPath() {
        return parent != null ? parent.getFullPath() + " > " + libelle : libelle;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }
    public CauseNpt getParent() { return parent; }
    public void setParent(CauseNpt parent) { this.parent = parent; }
    public List<CauseNpt> getChildren() { return children; }
    public void setChildren(List<CauseNpt> children) { this.children = children; }
}
