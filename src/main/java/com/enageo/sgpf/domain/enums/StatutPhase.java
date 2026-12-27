package com.enageo.sgpf.domain.enums;

public enum StatutPhase {
    PLANIFIEE("Planifiée"),
    DEMARREE("Démarrée"),
    TERMINEE("Terminée"),
    NON_POINTEE("Non pointée"),
    ANNULEE("Annulée");

    private final String label;

    StatutPhase(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
