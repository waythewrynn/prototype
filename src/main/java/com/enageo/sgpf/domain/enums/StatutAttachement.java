package com.enageo.sgpf.domain.enums;

public enum StatutAttachement {
    BROUILLON("Brouillon"),
    REVU("Revu"),
    EMIS("Émis"),
    ANNULE("Annulé");

    private final String label;

    StatutAttachement(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
