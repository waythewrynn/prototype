package com.enageo.sgpf.domain.enums;

public enum TypeAttachement {
    MENSUEL("Mensuel"),
    FINAL("Final");

    private final String label;

    TypeAttachement(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
