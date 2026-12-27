package com.enageo.sgpf.domain.enums;

public enum TypeFicheTechnique {
    INITIALE("Initiale (Prévisionnelle)"),
    FINALE("Finale (MLSE-113)");

    private final String label;

    TypeFicheTechnique(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
