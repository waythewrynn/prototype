package com.enageo.sgpf.domain.enums;

public enum ModeFacturation {
    MENSUEL("Mensuel"),
    FIN_PROJET("Fin de projet");

    private final String label;

    ModeFacturation(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
