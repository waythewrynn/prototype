package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "phase_template_item")
public class PhaseTemplateItem {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "phase_tpl_item_seq")
    @SequenceGenerator(name = "phase_tpl_item_seq", sequenceName = "SEQ_PHASE_TEMPLATE_ITEM", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private PhaseTemplate template;

    @Column(nullable = false)
    private int ordre;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "type_phase_id", nullable = false)
    private TypePhase typePhase;

    @Column(name = "duree_jours_defaut", nullable = false)
    private int dureeJoursDefaut;

    @Column(name = "default_service_codes", length = 300)
    private String defaultServiceCodesCsv;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public PhaseTemplate getTemplate() { return template; }
    public void setTemplate(PhaseTemplate template) { this.template = template; }
    public int getOrdre() { return ordre; }
    public void setOrdre(int ordre) { this.ordre = ordre; }
    public TypePhase getTypePhase() { return typePhase; }
    public void setTypePhase(TypePhase typePhase) { this.typePhase = typePhase; }
    public int getDureeJoursDefaut() { return dureeJoursDefaut; }
    public void setDureeJoursDefaut(int dureeJoursDefaut) { this.dureeJoursDefaut = dureeJoursDefaut; }
    public String getDefaultServiceCodesCsv() { return defaultServiceCodesCsv; }
    public void setDefaultServiceCodesCsv(String defaultServiceCodesCsv) { this.defaultServiceCodesCsv = defaultServiceCodesCsv; }
}
