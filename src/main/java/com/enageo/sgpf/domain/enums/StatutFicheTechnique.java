package com.enageo.sgpf.domain.enums;

public enum StatutFicheTechnique {
    BROUILLON("Brouillon"),
    VALIDEE("Validée"),
    OBSOLETE("Obsolète");

    private final String label;

    StatutFicheTechnique(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
