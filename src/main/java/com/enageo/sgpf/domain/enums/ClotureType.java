package com.enageo.sgpf.domain.enums;

public enum ClotureType {
    AUCUNE("Aucune"),
    TERMINE("Clôturé : Terminé"),
    ARRETE_ANNULE("Clôturé : Arrêté / Annulé");

    private final String label;

    ClotureType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
