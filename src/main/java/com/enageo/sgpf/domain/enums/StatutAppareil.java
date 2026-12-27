package com.enageo.sgpf.domain.enums;

public enum StatutAppareil {
    DISPONIBLE("Disponible"),
    AFFECTE("Affecté"),
    EN_MAINTENANCE("En maintenance");

    private final String label;

    StatutAppareil(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
