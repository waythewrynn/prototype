package com.enageo.sgpf.domain.enums;

public enum StatutRj {
    BROUILLON("Brouillon"),
    SOUMIS("Soumis"),
    VALIDE("Validé");

    private final String label;

    StatutRj(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
