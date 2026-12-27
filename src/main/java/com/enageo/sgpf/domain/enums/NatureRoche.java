package com.enageo.sgpf.domain.enums;

public enum NatureRoche {
    SABLE("Sable", "#F6D55C"),
    ARGILE("Argile", "#8D99AE"),
    CALCAIRE("Calcaire", "#6EC1E4"),
    GRES("Grès", "#E07A5F"),
    MARNE("Marne", "#A3B18A"),
    SEL("Sel / Évaporite", "#F4A261"),
    DOLOMIE("Dolomie", "#9D8189"),
    ANHYDRITE("Anhydrite", "#CDB4DB"),
    ROCHE("Roche dure / Socle", "#5C677D");

    private final String label;
    private final String colorHex;

    NatureRoche(String label, String colorHex) {
        this.label = label;
        this.colorHex = colorHex;
    }

    public String getLabel() {
        return label;
    }

    public String getColorHex() {
        return colorHex;
    }
}
