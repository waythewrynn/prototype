package com.enageo.sgpf.config;

import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;
import java.io.Serializable;

@Component
@SessionScope
public class RoleContext implements Serializable {

    private RoleUtilisateur activeRole = RoleUtilisateur.DIRECTEUR;
    private String activeUsername = "directeur";
    private String activeNomComplet = "User 4";

    public RoleUtilisateur getActiveRole() {
        return activeRole;
    }

    public void setActiveRole(RoleUtilisateur activeRole) {
        this.activeRole = activeRole;
    }

    public String getActiveUsername() {
        return activeUsername;
    }

    public void setActiveUsername(String activeUsername) {
        this.activeUsername = activeUsername;
    }

    public String getActiveNomComplet() {
        return activeNomComplet;
    }

    public void setActiveNomComplet(String activeNomComplet) {
        this.activeNomComplet = activeNomComplet;
    }

    public boolean hasAtLeast(RoleUtilisateur required) {
        return activeRole != null && activeRole.hasAtLeast(required);
    }

    public boolean canSeePrices() {
        return hasAtLeast(RoleUtilisateur.SUPER_INTENDANT);
    }
}
