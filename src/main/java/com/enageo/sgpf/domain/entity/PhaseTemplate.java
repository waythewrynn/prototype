package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "phase_template")
public class PhaseTemplate {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "phase_tpl_seq")
    @SequenceGenerator(name = "phase_tpl_seq", sequenceName = "SEQ_PHASE_TEMPLATE", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String nom;

    @Column(length = 400)
    private String description;

    @Column(length = 40)
    private String icone;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordre ASC")
    private List<PhaseTemplateItem> items = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIcone() { return icone; }
    public void setIcone(String icone) { this.icone = icone; }
    public List<PhaseTemplateItem> getItems() { return items; }
    public void setItems(List<PhaseTemplateItem> items) { this.items = items; }
}
