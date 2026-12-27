package com.enageo.sgpf.domain.enums;

public enum StatutProjet {
    PLANIFIE("Planifié"),
    EN_COURS("En cours"),
    TERMINE("Terminé"),
    ARRETE_ANNULE("Arrêté / Annulé");

    private final String label;

    StatutProjet(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
