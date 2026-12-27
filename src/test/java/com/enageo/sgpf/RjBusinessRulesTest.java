package com.enageo.sgpf;

import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.StatutRj;
import com.enageo.sgpf.dto.RjExportDto;
import com.enageo.sgpf.dto.RjFormDto;
import com.enageo.sgpf.repository.CauseNptRepository;
import com.enageo.sgpf.repository.EntiteResponsableRepository;
import com.enageo.sgpf.service.ProjetService;
import com.enageo.sgpf.service.RjService;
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
class RjBusinessRulesTest {

    @Autowired private ProjetService projetService;
    @Autowired private RjService rjService;
    @Autowired private CauseNptRepository causeRepo;
    @Autowired private EntiteResponsableRepository entiteRepo;

    @Test
    void enforcesOdsWindowNpt24hLithologyContinuityAndExports() {
        Projet p = projetService.findAll().stream()
                .filter(pr -> pr.getNom().contains("HMD-205"))
                .findFirst().orElseThrow();

        // 1. Date outside ODS window must fail
        RjFormDto badDate = new RjFormDto();
        badDate.setProjetId(p.getId());
        badDate.setDateRapport(p.getOds().getDateDebut().minusDays(5));
        assertThrows(IllegalArgumentException.class, () -> rjService.saveDraft(badDate));

        // 2. NPT > 24h must fail validation
        RjFormDto badNpt = new RjFormDto();
        badNpt.setProjetId(p.getId());
        badDate.setDateRapport(p.getOds().getDateDebut().plusDays(6));
        badNpt.setDateRapport(p.getOds().getDateDebut().plusDays(6));
        RjFormDto.NptEntry npt = new RjFormDto.NptEntry();
        npt.setCauseNptId(causeRepo.findAll().stream().filter(CauseNpt::isLeaf).findFirst().orElseThrow().getId());
        npt.setEntiteResponsableId(entiteRepo.findAll().get(0).getId());
        npt.setDureeHeures("25");
        badNpt.setNpts(List.of(npt));
        Rj savedBadNpt = rjService.saveDraft(badNpt);
        assertThrows(IllegalArgumentException.class, () -> rjService.validate(savedBadNpt.getId()));

        // 3. Lithology discontinuity (expected start is 980m, giving 1000m must fail)
        RjFormDto badLitho = new RjFormDto();
        badLitho.setProjetId(p.getId());
        badLitho.setDateRapport(p.getOds().getDateDebut().plusDays(7));
        RjFormDto.LithologieEntry le = new RjFormDto.LithologieEntry();
        le.setProfondeurDe("1000");
        le.setProfondeurA("1100");
        le.setNomEtage("Trias");
        le.setNatureRoche("SEL");
        badLitho.setLithologies(List.of(le));
        Rj savedBadLitho = rjService.saveDraft(badLitho);
        assertThrows(IllegalArgumentException.class, () -> rjService.validate(savedBadLitho.getId()));

        // 4. Internal vs Client export: Day 2 has NPT, Day 3 has Imprevu
        List<Rj> rjs = rjService.findByProjetId(p.getId());
        Rj day2 = rjs.stream().filter(r -> r.getNumeroJour() == 2).findFirst().orElseThrow();
        RjExportDto internal = rjService.buildExportDto(day2.getId(), "INTERNE", false);
        RjExportDto client = rjService.buildExportDto(day2.getId(), "CLIENT", false);

        assertTrue(internal.includeNpt());
        assertFalse(internal.npts().isEmpty());
        assertFalse(internal.includePrices()); // Chef chantier price hiding
        assertNull(internal.phases().get(0).services().get(0).prixUnitaire());

        assertFalse(client.includeNpt());
        assertTrue(client.npts().isEmpty());
        assertEquals(BigDecimal.ZERO, client.totalNptHeures());

        // 5. Suggested start depth for Day 5 must equal END of Day 4 draft stage (1200m), NOT 980m!
        BigDecimal day5Start = rjService.getSuggestedStartDepthBefore(p.getId(), p.getOds().getDateDebut().plusDays(4));
        assertEquals(0, new BigDecimal("1200").compareTo(day5Start));

        // 6. Unlocking a validated RJ sets status back to BROUILLON and logs reason
        rjService.unlock(day2.getId(), "Correction quantité boue");
        Rj unlocked = rjService.findById(day2.getId());
        assertEquals(StatutRj.BROUILLON, unlocked.getStatut());

        // 7. Reject lithology stage where end <= start
        RjFormDto invertedLitho = new RjFormDto();
        invertedLitho.setProjetId(p.getId());
        invertedLitho.setDateRapport(p.getOds().getDateDebut().plusDays(8));
        RjFormDto.LithologieEntry inv = new RjFormDto.LithologieEntry();
        inv.setProfondeurDe("1200");
        inv.setProfondeurA("1100");
        inv.setNomEtage("Trias");
        inv.setNatureRoche("SEL");
        invertedLitho.setLithologies(List.of(inv));
        assertThrows(IllegalArgumentException.class, () -> rjService.saveDraft(invertedLitho));

        // 8. Verify 3-level NPT referential hierarchy is seeded (Interne + Externe)
        List<CauseNpt> leaves = causeRepo.findAll().stream().filter(CauseNpt::isLeaf).toList();
        assertEquals(51, leaves.size(), "Expected all 38 Interne + 13 Externe Niveau 2 NPT causes");
        assertTrue(leaves.stream().allMatch(c -> c.getParent() != null && c.getParent().getParent() != null));
    }
}
