package com.enageo.sgpf.external.adapter.h2;

import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.model.ExternalService;
import org.springframework.stereotype.Component;

@Component
public class ExternalCatalogTranslator {

    public ExternalContrat toDomain(ExtContratEntity e) {
        return new ExternalContrat(
                e.getId(),
                e.getReference(),
                e.getClientNom(),
                e.getModeFacturation(),
                e.getStatut(),
                e.getDateSignature()
        );
    }

    public ExternalProgramme toDomain(ExtProgrammeEntity e) {
        return new ExternalProgramme(
                e.getId(),
                e.getContrat().getId(),
                e.getCode(),
                e.getLibelle(),
                e.getDescription()
        );
    }

    public ExternalService toDomain(ExtServiceEntity e) {
        return new ExternalService(
                e.getId(),
                e.getProgramme().getId(),
                e.getCode(),
                e.getDesignation(),
                e.getUnite(),
                e.getPrixUnitaire(),
                e.getCategorie(),
                e.isForfait(),
                e.getForfaitMode()
        );
    }
}
