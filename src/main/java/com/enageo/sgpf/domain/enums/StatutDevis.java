package com.enageo.sgpf.domain.enums;

public enum StatutDevis {
    BROUILLON("Brouillon"),
    ACTIF("Actif"),
    HISTORISE("Historisé"),
    ANNULE("Annulé");

    private final String label;

    StatutDevis(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
