package com.enageo.sgpf;

import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.ModeFacturation;
import com.enageo.sgpf.domain.enums.StatutAttachement;
import com.enageo.sgpf.domain.enums.TypeAttachement;
import com.enageo.sgpf.dto.RjFormDto;
import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.model.ExternalService;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import com.enageo.sgpf.repository.PhaseTemplateRepository;
import com.enageo.sgpf.service.AttachementServiceLogic;
import com.enageo.sgpf.service.ProjetService;
import com.enageo.sgpf.service.PuitsService;
import com.enageo.sgpf.service.RjService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AttachementBillingTest {

    @Autowired private ContratExternalPort contratPort;
    @Autowired private ProgrammeExternalPort programmePort;
    @Autowired private ServiceExternalPort servicePort;
    @Autowired private PuitsService puitsService;
    @Autowired private PhaseTemplateRepository templateRepo;
    @Autowired private ProjetService projetService;
    @Autowired private RjService rjService;
    @Autowired private AttachementServiceLogic attachementService;

    @Test
    void gapsAndIslandsGroupingAcrossAvenantsAndHyp07AndHyp01() {
        ExternalContrat c = contratPort.save(new ExternalContrat(
                null, "CTR-BILL-01", "Client Facturation", ModeFacturation.MENSUEL, "ACTIF", LocalDate.of(2025, 12, 1)));
        ExternalProgramme prog = programmePort.save(new ExternalProgramme(
                null, c.id(), "PRG-BILL", "Programme Facturation", "Test Gaps & Islands"));
        servicePort.save(new ExternalService(null, prog.id(), "S1", "Service 1", "m", new BigDecimal("100"), "Forage", false, null));
        servicePort.save(new ExternalService(null, prog.id(), "S2", "Service 2", "m", new BigDecimal("1200"), "Forage", false, null));

        LocalDate d1 = LocalDate.of(2026, 1, 1);
        LocalDate d2 = LocalDate.of(2026, 1, 2);
        LocalDate d3 = LocalDate.of(2026, 1, 3);

        Projet p = projetService.createProjetFromTemplate(
                "Projet Facturation Test", c.id(), prog.id(),
                puitsService.findAll().get(0).getId(),
                templateRepo.findAllByOrderByIdAsc().get(0).getId(),
                d1, LocalDate.of(2026, 1, 31), d1, LocalDate.of(2026, 1, 31), "ODS-BILL-1");
        ProjetPhase ph = p.getPhases().get(0);

        // Day 1 (v1): S1=10 @ 100, S2=10 @ 1200
        Devis v1 = projetService.getActiveDevisForDate(p.getId(), d1);
        Long s1v1 = v1.getServices().stream().filter(s -> s.getCode().equals("S1")).findFirst().orElseThrow().getId();
        Long s2v1 = v1.getServices().stream().filter(s -> s.getCode().equals("S2")).findFirst().orElseThrow().getId();

        RjFormDto f1 = new RjFormDto();
        f1.setProjetId(p.getId());
        f1.setDateRapport(d1);
        RjFormDto.PhaseEntry pe1 = new RjFormDto.PhaseEntry();
        pe1.setProjetPhaseId(ph.getId());
        pe1.setServices(List.of(entry(s1v1, "10"), entry(s2v1, "10")));
        f1.setPhases(List.of(pe1));
        Rj rj1 = rjService.saveDraft(f1);
        rjService.validate(rj1.getId());

        // Avenant v2 at Day 2: S1 stays 100, S2 changes to 1300
        Devis v2 = projetService.createAndActivateAvenant(p.getId(), d2, "Hausse S2",
                Map.of("S2", new BigDecimal("1300")), Set.of());
        Long s1v2 = v2.getServices().stream().filter(s -> s.getCode().equals("S1")).findFirst().orElseThrow().getId();
        Long s2v2 = v2.getServices().stream().filter(s -> s.getCode().equals("S2")).findFirst().orElseThrow().getId();

        RjFormDto f2 = new RjFormDto();
        f2.setProjetId(p.getId());
        f2.setDateRapport(d2);
        RjFormDto.PhaseEntry pe2 = new RjFormDto.PhaseEntry();
        pe2.setProjetPhaseId(ph.getId());
        pe2.setServices(List.of(entry(s1v2, "12"), entry(s2v2, "9")));
        f2.setPhases(List.of(pe2));
        Rj rj2 = rjService.saveDraft(f2);
        rjService.validate(rj2.getId());

        // Avenant v3 at Day 3: S2 returns to 1200 -> 1200 -> 1300 -> 1200 must produce 3 separate lines for S2!
        Devis v3 = projetService.createAndActivateAvenant(p.getId(), d3, "Retour S2 à 1200",
                Map.of("S2", new BigDecimal("1200")), Set.of());
        Long s2v3 = v3.getServices().stream().filter(s -> s.getCode().equals("S2")).findFirst().orElseThrow().getId();
        RjFormDto f3 = new RjFormDto();
        f3.setProjetId(p.getId());
        f3.setDateRapport(d3);
        RjFormDto.PhaseEntry pe3 = new RjFormDto.PhaseEntry();
        pe3.setProjetPhaseId(ph.getId());
        pe3.setServices(List.of(entry(s2v3, "5")));
        f3.setPhases(List.of(pe3));
        Rj rj3 = rjService.saveDraft(f3);
        rjService.validate(rj3.getId());

        // HYP-07 B: Month with 0 DA billable produces empty Optional
        Optional<Attachement> emptyMonth = attachementService.generate(p.getId(), TypeAttachement.MENSUEL, YearMonth.of(2026, 2));
        assertTrue(emptyMonth.isEmpty());

        // January 2026 Attachement
        Attachement att = attachementService.generate(p.getId(), TypeAttachement.MENSUEL, YearMonth.of(2026, 1)).orElseThrow();
        List<AttachementService> s1Lines = att.getLignes().stream().filter(l -> l.getCodeService().equals("S1")).toList();
        List<AttachementService> s2Lines = att.getLignes().stream().filter(l -> l.getCodeService().equals("S2")).toList();

        // S1 price unchanged -> merged into 1 row of qty 22
        assertEquals(1, s1Lines.size());
        assertEquals(0, new BigDecimal("22").compareTo(s1Lines.get(0).getQuantite()));

        // S2 went 1200 -> 1300 -> 1200 -> 3 contiguous blocks
        assertEquals(3, s2Lines.size());

        // Review -> Emit -> Cancel (HYP-01 B)
        attachementService.markReviewed(att.getId());
        attachementService.emit(att.getId());
        assertEquals(StatutAttachement.EMIS, attachementService.findById(att.getId()).getStatut());

        // Unlocking RJ while attachement is EMIS must be blocked
        assertThrows(IllegalStateException.class, () -> rjService.unlock(rj1.getId(), "Test"));

        // Cancel emitted attachement, then unlocking RJ succeeds and revision 2 can be generated
        attachementService.cancelEmitted(att.getId(), "Erreur quantité jour 1");
        assertEquals(StatutAttachement.ANNULE, attachementService.findById(att.getId()).getStatut());

        rjService.unlock(rj1.getId(), "Correction suite annulation attachement");
        rjService.validate(rj1.getId());

        Attachement rev2 = attachementService.generate(p.getId(), TypeAttachement.MENSUEL, YearMonth.of(2026, 1)).orElseThrow();
        assertEquals(2, rev2.getRevision());
    }

    private RjFormDto.ServiceEntry entry(Long devisSrvId, String qty) {
        RjFormDto.ServiceEntry se = new RjFormDto.ServiceEntry();
        se.setDevisServiceId(devisSrvId);
        se.setQuantite(qty);
        return se;
    }
}
