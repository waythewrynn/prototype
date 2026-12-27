package com.enageo.sgpf.api;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.dto.ServiceViewDto;
import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ExternalCatalogApiController {

    private final ContratExternalPort contratPort;
    private final ProgrammeExternalPort programmePort;
    private final ServiceExternalPort servicePort;
    private final RoleContext roleContext;

    public ExternalCatalogApiController(
            ContratExternalPort contratPort,
            ProgrammeExternalPort programmePort,
            ServiceExternalPort servicePort,
            RoleContext roleContext) {
        this.contratPort = contratPort;
        this.programmePort = programmePort;
        this.servicePort = servicePort;
        this.roleContext = roleContext;
    }

    @GetMapping("/contrats")
    public List<ExternalContrat> getContrats() {
        return contratPort.findActive();
    }

    @GetMapping("/contrats/{contratId}/programmes")
    public List<ExternalProgramme> getProgrammesByContrat(@PathVariable Long contratId) {
        return programmePort.findImportedByContratId(contratId);
    }

    @GetMapping("/programmes/{programmeId}/services")
    public List<ServiceViewDto> getServicesByProgramme(@PathVariable Long programmeId) {
        boolean showPrices = roleContext.canSeePrices();
        return servicePort.findByProgrammeId(programmeId).stream()
                .map(s -> new ServiceViewDto(
                        s.id(), s.code(), s.designation(), s.unite(),
                        showPrices ? s.prixUnitaire() : null,
                        s.categorie(), s.forfait(), s.forfaitMode()))
                .toList();
    }
}
