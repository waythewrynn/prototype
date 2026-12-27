package com.enageo.sgpf;

import com.enageo.sgpf.domain.entity.Devis;
import com.enageo.sgpf.domain.entity.Projet;
import com.enageo.sgpf.domain.enums.ModeFacturation;
import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.model.ExternalService;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import com.enageo.sgpf.repository.PhaseTemplateRepository;
import com.enageo.sgpf.service.ProjetService;
import com.enageo.sgpf.service.PuitsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ExternalAclTest {

    @Autowired private ContratExternalPort contratPort;
    @Autowired private ProgrammeExternalPort programmePort;
    @Autowired private ServiceExternalPort servicePort;
    @Autowired private ProjetService projetService;
    @Autowired private PuitsService puitsService;
    @Autowired private PhaseTemplateRepository templateRepo;

    @Test
    void aclHierarchyAndSnapshotIndependence() {
        ExternalContrat c = contratPort.save(new ExternalContrat(
                null, "CTR-TEST-ACL", "Sonatrach Test", ModeFacturation.MENSUEL, "ACTIF", LocalDate.now()));
        ExternalProgramme prog = programmePort.save(new ExternalProgramme(
                null, c.id(), "PRG-ACL", "Programme Test ACL", "Desc"));
        ExternalService srv = servicePort.save(new ExternalService(
                null, prog.id(), "ACL-FOR", "Forage ACL", "m", new BigDecimal("15000"), "Forage", false, null));

        List<ExternalProgramme> progs = programmePort.findByContratId(c.id());
        assertEquals(1, progs.size());
        assertEquals("PRG-ACL", progs.get(0).code());

        Long puitsId = puitsService.findAll().get(0).getId();
        Long tplId = templateRepo.findAllByOrderByIdAsc().get(0).getId();

        Projet projet = projetService.createProjetFromTemplate(
                "Projet ACL Test", c.id(), prog.id(), puitsId, tplId,
                LocalDate.now(), LocalDate.now().plusDays(30), LocalDate.now(), LocalDate.now().plusDays(30), "ODS-ACL-1");

        Devis activeDevis = projetService.getActiveDevisForDate(projet.getId(), LocalDate.now());
        assertEquals(1, activeDevis.getServices().size());
        assertEquals(0, new BigDecimal("15000").compareTo(activeDevis.getServices().get(0).getPrixUnitaire()));

        // Modify external service price: existing project's Devis snapshot MUST remain untouched
        servicePort.save(new ExternalService(
                srv.id(), prog.id(), "ACL-FOR", "Forage ACL", "m", new BigDecimal("99999"), "Forage", false, null));

        Devis reloadedDevis = projetService.getActiveDevisForDate(projet.getId(), LocalDate.now());
        assertEquals(0, new BigDecimal("15000").compareTo(reloadedDevis.getServices().get(0).getPrixUnitaire()));
    }

    @Test
    void facturationImportFlowImportsContractWithoutProgramsThenActivatesProgramsAndDetectsReusedServices() {
        // Seeded unimported Facturation contracts must appear in findUnimported()
        List<ExternalContrat> unimported = contratPort.findUnimported();
        assertFalse(unimported.isEmpty());
        ExternalContrat ade = unimported.stream()
                .filter(c -> c.reference().equals("CTR-ADE-2026-M03"))
                .findFirst().orElseThrow();

        // Import contract only: 0 programs should be imported yet
        contratPort.importIntoSgpf(ade.id());
        assertTrue(programmePort.findImportedByContratId(ade.id()).isEmpty());
        List<ExternalProgramme> unimportedProgs = programmePort.findUnimportedByContratId(ade.id());
        assertEquals(2, unimportedProgs.size());

        // Import one program: its services load immediately and reused code MOB-RIG is detected in other programs
        ExternalProgramme chosen = unimportedProgs.get(0);
        programmePort.importIntoSgpf(chosen.id());
        assertEquals(1, programmePort.findImportedByContratId(ade.id()).size());
        assertFalse(servicePort.findByProgrammeId(chosen.id()).isEmpty());
        assertFalse(servicePort.findOtherProgrammeCodesByServiceCode("MOB-RIG", chosen.id()).isEmpty());
    }
}
