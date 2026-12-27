package com.enageo.sgpf;

import com.enageo.sgpf.domain.entity.Projet;
import com.enageo.sgpf.domain.entity.Rj;
import com.enageo.sgpf.dto.LithologieCorrelationDto;
import com.enageo.sgpf.repository.RjRepository;
import com.enageo.sgpf.service.LithologieCorrelationService;
import com.enageo.sgpf.service.ProjetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class LithologieCorrelationTest {

    @Autowired private ProjetService projetService;
    @Autowired private LithologieCorrelationService correlationService;
    @Autowired private RjRepository rjRepo;

    @Test
    void placesActualWellLeftSortsByDistanceAndMergesSameNature() {
        Projet p = projetService.findAll().stream()
                .filter(pr -> pr.getNom().contains("HMD-205"))
                .findFirst().orElseThrow();

        // Add a contiguous CALCAIRE stage right after Day 3's 500-980 CALCAIRE? Wait: Day 4 already has 980-1200 SEL.
        // Test merging by adding a contiguous 1200-1350 SEL stage right after Day 4's 980-1200 SEL!
        var extraSel = correlationService.buildStageDto(
                BigDecimal.valueOf(1200), BigDecimal.valueOf(1350),
                "Trias Salifère Suite", "SEL", "Banc de sel continu");

        LithologieCorrelationDto dto = correlationService.buildCorrelation(p.getId(), true, 250, List.of(extraSel));

        // 1. Current actual well at index 0 (leftmost), followed by 3 reference wells sorted ascending by distanceKm
        assertEquals(4, dto.getColumns().size());
        assertTrue(dto.getColumns().get(0).isActual());
        assertFalse(dto.getColumns().get(1).isActual());
        assertFalse(dto.getColumns().get(2).isActual());
        assertFalse(dto.getColumns().get(3).isActual());

        assertTrue(dto.getColumns().get(1).distanceKm() <= dto.getColumns().get(2).distanceKm());
        assertTrue(dto.getColumns().get(2).distanceKm() <= dto.getColumns().get(3).distanceKm());

        // Far well OMK-22 should be excluded in favor of the 3 HMD wells
        assertTrue(dto.getColumns().stream().skip(1).noneMatch(c -> c.nomPuits().equals("OMK-22")));

        // 2. Contiguous SEL stages (980-1200 + 1200-1350) must be merged into a single 980-1350 SEL stage!
        var actualStages = dto.getColumns().get(0).stages();
        assertTrue(actualStages.stream().anyMatch(s ->
                s.natureRoche().equals("SEL")
                && s.profondeurDe().compareTo(BigDecimal.valueOf(980)) == 0
                && s.profondeurA().compareTo(BigDecimal.valueOf(1350)) == 0));

        // 3. Curved dotted arcs should connect actual well (index 0) to closest well (index 1)
        assertFalse(dto.getArcs().isEmpty());
        assertTrue(dto.getArcs().stream().anyMatch(a -> a.fromColumnIndex() == 0 && a.toColumnIndex() == 1));
    }

    @Test
    void rjPreviewMergesSameNatureDuringEditCreateAndOverlapWithSingleArc() {
        Projet p = projetService.findAll().stream()
                .filter(pr -> pr.getNom().contains("HMD-205"))
                .findFirst().orElseThrow();
        List<Rj> rjs = rjRepo.findByProjetIdOrderByDateRapportAsc(p.getId());
        Rj day4 = rjs.get(rjs.size() - 1); // Draft RJ 4 with 980-1200 SEL

        // Case 1: Editing Day 4 (excludeRjId = day4.id), extending 980-1450 SEL + contiguous 1450-1600 SEL
        var editDraft1 = correlationService.buildStageDto(
                BigDecimal.valueOf(980), BigDecimal.valueOf(1450), "Trias Salifère", "SEL", "Toit");
        var editDraft2 = correlationService.buildStageDto(
                BigDecimal.valueOf(1450), BigDecimal.valueOf(1600), "Trias Suite", "SEL", "Base");
        LithologieCorrelationDto editDto = correlationService.buildCorrelation(
                p.getId(), true, 250, List.of(editDraft1, editDraft2), day4.getId(), day4.getDateRapport());

        var editSelStages = editDto.getColumns().get(0).stages().stream()
                .filter(s -> "SEL".equals(s.natureRoche())).toList();
        assertEquals(1, editSelStages.size(), "All SEL stages in RJ edit preview must merge into 1");
        assertEquals(0, BigDecimal.valueOf(980).compareTo(editSelStages.get(0).profondeurDe()));
        assertEquals(0, BigDecimal.valueOf(1600).compareTo(editSelStages.get(0).profondeurA()));
        long editSelArcs = editDto.getArcs().stream()
                .filter(a -> a.fromColumnIndex() == 0 && a.toColumnIndex() == 1 && "SEL".equals(a.natureRoche()))
                .count();
        assertEquals(1, editSelArcs, "Expected exactly 1 SEL arc from col 0 to col 1 during edit preview");

        // Case 2: Creating a new RJ (excludeRjId = null, previewRjDate after Day 4) with 1200-1450 SEL
        var newDraft = correlationService.buildStageDto(
                BigDecimal.valueOf(1200), BigDecimal.valueOf(1450), "Trias Salifère", "SEL", "Suite");
        LithologieCorrelationDto newDto = correlationService.buildCorrelation(
                p.getId(), true, 250, List.of(newDraft), null, day4.getDateRapport().plusDays(1));

        var newSelStages = newDto.getColumns().get(0).stages().stream()
                .filter(s -> "SEL".equals(s.natureRoche())).toList();
        assertEquals(1, newSelStages.size(), "New RJ preview must merge contiguous SEL with Day 4 into 1");
        assertEquals(0, BigDecimal.valueOf(980).compareTo(newSelStages.get(0).profondeurDe()));
        assertEquals(0, BigDecimal.valueOf(1450).compareTo(newSelStages.get(0).profondeurA()));
        long newSelArcs = newDto.getArcs().stream()
                .filter(a -> a.fromColumnIndex() == 0 && a.toColumnIndex() == 1 && "SEL".equals(a.natureRoche()))
                .count();
        assertEquals(1, newSelArcs, "Expected exactly 1 SEL arc from col 0 to col 1 during new RJ preview");

        // Case 3: Creating a new RJ with overlapping same-nature depth (1150-1450 SEL vs Day 4's 980-1200 SEL)
        var overlapDraft = correlationService.buildStageDto(
                BigDecimal.valueOf(1150), BigDecimal.valueOf(1450), "Trias Overlap", "SEL", "Recouvrement");
        LithologieCorrelationDto overlapDto = correlationService.buildCorrelation(
                p.getId(), true, 250, List.of(overlapDraft), null, day4.getDateRapport().plusDays(1));

        var overlapSelStages = overlapDto.getColumns().get(0).stages().stream()
                .filter(s -> "SEL".equals(s.natureRoche())).toList();
        assertEquals(1, overlapSelStages.size(), "Overlapping same-nature intervals must merge into 1");
        assertEquals(0, BigDecimal.valueOf(980).compareTo(overlapSelStages.get(0).profondeurDe()));
        assertEquals(0, BigDecimal.valueOf(1450).compareTo(overlapSelStages.get(0).profondeurA()));
        long overlapSelArcs = overlapDto.getArcs().stream()
                .filter(a -> a.fromColumnIndex() == 0 && a.toColumnIndex() == 1 && "SEL".equals(a.natureRoche()))
                .count();
        assertEquals(1, overlapSelArcs, "Expected exactly 1 SEL arc for overlapping intervals");
    }

    @Test
    void enforcesRadiusLimiterOnComparableWells() {
        Projet p = projetService.findAll().stream()
                .filter(pr -> pr.getNom().contains("HMD-205"))
                .findFirst().orElseThrow();

        // HMD-104 is ~1.28 km away; HMD-101 is ~2.11 km; HMD-112 is ~3.31 km; OMK-22 is ~73 km
        LithologieCorrelationDto tightRadius = correlationService.buildCorrelation(p.getId(), true, 250, null, null, null, 1.8);
        assertEquals(2, tightRadius.getColumns().size(), "Only actual + HMD-104 within 1.8 km");
        assertEquals("HMD-104", tightRadius.getColumns().get(1).nomPuits());

        LithologieCorrelationDto hugeRadius = correlationService.buildCorrelation(p.getId(), true, 250, null, null, null, 200.0);
        assertEquals(4, hugeRadius.getColumns().size(), "Even with 200 km radius, capped at max 3 closest wells + actual");
        assertTrue(hugeRadius.getColumns().stream().skip(1).noneMatch(c -> c.nomPuits().equals("OMK-22")));
    }
}
