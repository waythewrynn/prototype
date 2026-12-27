package com.enageo.sgpf.api;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.dto.LithologieCorrelationDto;
import com.enageo.sgpf.dto.LithologieCorrelationDto.LithologieStage;
import com.enageo.sgpf.dto.ServiceViewDto;
import com.enageo.sgpf.repository.RjRepository;
import com.enageo.sgpf.service.LithologieCorrelationService;
import com.enageo.sgpf.service.ProjetService;
import com.enageo.sgpf.service.RjService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/projets")
public class ProjetApiController {

    private final ProjetService projetService;
    private final RjService rjService;
    private final LithologieCorrelationService lithoService;
    private final RjRepository rjRepo;
    private final RoleContext roleContext;

    public ProjetApiController(
            ProjetService projetService,
            RjService rjService,
            LithologieCorrelationService lithoService,
            RjRepository rjRepo,
            RoleContext roleContext) {
        this.projetService = projetService;
        this.rjService = rjService;
        this.lithoService = lithoService;
        this.rjRepo = rjRepo;
        this.roleContext = roleContext;
    }

    @GetMapping("/{projetId}/phases/{phaseId}/services")
    public List<ServiceViewDto> getPhaseServices(
            @PathVariable Long projetId,
            @PathVariable Long phaseId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate effectiveDate = date != null ? date : LocalDate.now();
        return projetService.getServicesForPhaseAndDate(projetId, phaseId, effectiveDate, roleContext.canSeePrices());
    }

    public record PhaseDatesRequest(
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebutPrevue,
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFinPrevue) {}

    @PostMapping("/{projetId}/phases/{phaseId}/dates")
    public ResponseEntity<Map<String, Object>> updatePhaseDates(
            @PathVariable Long projetId,
            @PathVariable Long phaseId,
            @RequestBody PhaseDatesRequest req) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            return ResponseEntity.status(403).body(Map.of("ok", false, "error", "Rôle Super Intendant requis."));
        }
        try {
            projetService.updatePhaseDates(projetId, phaseId, req.dateDebutPrevue(), req.dateFinPrevue());
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "error", e.getMessage()));
        }
    }

    @GetMapping("/{projetId}/devis-services")
    public List<ServiceViewDto> getAllActiveServices(
            @PathVariable Long projetId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate effectiveDate = date != null ? date : LocalDate.now();
        return projetService.getAllActiveDevisServices(projetId, effectiveDate, roleContext.canSeePrices());
    }

    @GetMapping("/{projetId}/expected-depth")
    public Map<String, Object> getExpectedDepth(
            @PathVariable Long projetId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        BigDecimal depth = rjService.getSuggestedStartDepthBefore(projetId, date);
        return Map.of("expectedStartDepth", depth);
    }

    @GetMapping("/{projetId}/lithologie-comparaison")
    public LithologieCorrelationDto getLithologyComparison(
            @PathVariable Long projetId,
            @RequestParam(defaultValue = "true") boolean includeActual,
            @RequestParam(defaultValue = "250") int threshold,
            @RequestParam(defaultValue = "50") double maxRadiusKm) {
        return lithoService.buildCorrelation(projetId, includeActual, threshold, null, null, null, maxRadiusKm);
    }

    public record DraftStageInput(BigDecimal de, BigDecimal a, String etage, String nature, String commentaire) {}

    @PostMapping("/{projetId}/lithologie-comparaison")
    public LithologieCorrelationDto getLithologyComparisonWithDraft(
            @PathVariable Long projetId,
            @RequestParam(defaultValue = "250") int threshold,
            @RequestParam(defaultValue = "50") double maxRadiusKm,
            @RequestParam(required = false) Long excludeRjId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate rjDate,
            @RequestBody(required = false) List<DraftStageInput> draftStages) {
        List<LithologieStage> extra = new ArrayList<>();
        if (draftStages != null) {
            for (DraftStageInput d : draftStages) {
                if (d.de() != null && d.a() != null && d.a().compareTo(d.de()) > 0 && d.nature() != null) {
                    extra.add(lithoService.buildStageDto(d.de(), d.a(),
                            d.etage() != null ? d.etage() : "Saisie en cours", d.nature(), d.commentaire()));
                }
            }
        }
        return lithoService.buildCorrelation(projetId, true, threshold, extra, excludeRjId, rjDate, maxRadiusKm);
    }

    public record RjSummaryDto(Long id, LocalDate dateRapport, int numeroJour, String statut) {}

    @GetMapping("/{projetId}/rjs")
    public List<RjSummaryDto> listRjs(@PathVariable Long projetId) {
        return rjRepo.findByProjetIdOrderByDateRapportDesc(projetId).stream()
                .map(r -> new RjSummaryDto(r.getId(), r.getDateRapport(), r.getNumeroJour(), r.getStatut().name()))
                .toList();
    }
}
