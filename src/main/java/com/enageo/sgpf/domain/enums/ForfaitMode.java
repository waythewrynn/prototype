package com.enageo.sgpf.domain.enums;

public enum ForfaitMode {
    ACHEVEMENT_100("100% achèvement"),
    AVANCEMENT_PCT("Avancement %");

    private final String label;

    ForfaitMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
