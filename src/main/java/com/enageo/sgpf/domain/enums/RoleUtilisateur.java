package com.enageo.sgpf.domain.enums;

public enum RoleUtilisateur {
    CHEF_CHANTIER(1, "Chef de Chantier"),
    SUPER_INTENDANT(2, "Super Intendant"),
    CHEF_GROUPE(3, "Chef de Groupe Forage"),
    DIRECTEUR(4, "Directeur");

    private final int level;
    private final String label;

    RoleUtilisateur(int level, String label) {
        this.level = level;
        this.label = label;
    }

    public int getLevel() {
        return level;
    }

    public String getLabel() {
        return label;
    }

    public boolean hasAtLeast(RoleUtilisateur required) {
        return this.level >= required.level;
    }
}
