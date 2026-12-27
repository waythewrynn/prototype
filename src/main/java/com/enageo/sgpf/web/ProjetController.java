package com.enageo.sgpf.web;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.domain.enums.TypeFicheTechnique;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.repository.*;
import com.enageo.sgpf.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Controller
@RequestMapping("/projets")
public class ProjetController {

    private final ProjetService projetService;
    private final PuitsService puitsService;
    private final RjService rjService;
    private final FicheTechniqueService ficheService;
    private final AttachementServiceLogic attachementService;
    private final ContratExternalPort contratPort;
    private final PhaseTemplateRepository templateRepo;
    private final TypePhaseRepository typePhaseRepo;
    private final AppareilRepository appareilRepo;
    private final AffectationAppareilRepository affectationRepo;
    private final DevisRepository devisRepo;
    private final FicheTechniqueRepository ficheRepo;
    private final JournalAuditRepository auditRepo;
    private final DashboardService dashboardService;
    private final RoleContext roleContext;
    private final ObjectMapper objectMapper;

    public ProjetController(
            ProjetService projetService,
            PuitsService puitsService,
            RjService rjService,
            FicheTechniqueService ficheService,
            AttachementServiceLogic attachementService,
            ContratExternalPort contratPort,
            PhaseTemplateRepository templateRepo,
            TypePhaseRepository typePhaseRepo,
            AppareilRepository appareilRepo,
            AffectationAppareilRepository affectationRepo,
            DevisRepository devisRepo,
            FicheTechniqueRepository ficheRepo,
            JournalAuditRepository auditRepo,
            DashboardService dashboardService,
            RoleContext roleContext,
            ObjectMapper objectMapper) {
        this.projetService = projetService;
        this.puitsService = puitsService;
        this.rjService = rjService;
        this.ficheService = ficheService;
        this.attachementService = attachementService;
        this.contratPort = contratPort;
        this.templateRepo = templateRepo;
        this.typePhaseRepo = typePhaseRepo;
        this.appareilRepo = appareilRepo;
        this.affectationRepo = affectationRepo;
        this.devisRepo = devisRepo;
        this.ficheRepo = ficheRepo;
        this.auditRepo = auditRepo;
        this.dashboardService = dashboardService;
        this.roleContext = roleContext;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    public String list(Model model) {
        List<Projet> projets = projetService.findAll();
        Map<Long, BigDecimal> progressByProjet = new HashMap<>();
        for (Projet p : projets) {
            progressByProjet.put(p.getId(), dashboardService.computeWeightedProgress(p.getPhases()));
        }
        model.addAttribute("projets", projets);
        model.addAttribute("progressByProjet", progressByProjet);
        model.addAttribute("contrats", contratPort.findActive());
        model.addAttribute("puitsList", puitsService.findAll());
        model.addAttribute("templates", templateRepo.findAllByOrderByIdAsc());
        model.addAttribute("today", LocalDate.now());
        return "projets/list";
    }

    @PostMapping
    public String create(
            @RequestParam String nom,
            @RequestParam Long externalContratId,
            @RequestParam Long externalProgrammeId,
            @RequestParam Long puitsId,
            @RequestParam(required = false) Long templateId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebutPrevue,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFinPrevue,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate odsDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate odsFin,
            @RequestParam(required = false) String odsReference,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : seul un Super Intendant ou supérieur peut créer un projet.");
            return "redirect:/projets";
        }
        try {
            Projet created = projetService.createProjetFromTemplate(
                    nom, externalContratId, externalProgrammeId, puitsId, templateId,
                    dateDebutPrevue, dateFinPrevue, odsDebut, odsFin, odsReference);
            ra.addFlashAttribute("successMsg", "Projet « " + created.getNom() + " » créé avec succès.");
            return "redirect:/projets/" + created.getId();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/projets";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @RequestParam(defaultValue = "planification") String tab,
                         Model model) {
        Projet projet = projetService.findById(id);
        List<Devis> devisList = devisRepo.findByProjetIdOrderByVersionDesc(id);
        Devis activeDevis = devisList.stream().findFirst().orElse(null);

        model.addAttribute("projet", projet);
        model.addAttribute("activeTab", tab);
        model.addAttribute("frozen", projetService.hasValidatedRj(id));
        model.addAttribute("effectiveOdsEnd", rjService.getEffectiveOdsEndDate(projet));
        model.addAttribute("devisList", devisList);
        model.addAttribute("activeDevis", activeDevis);

        Map<String, String> serviceLabelsByCode = new LinkedHashMap<>();
        List<Map<String, Object>> devisServicesList = new ArrayList<>();
        if (activeDevis != null) {
            boolean showPrices = roleContext.canSeePrices();
            for (DevisService ds : activeDevis.getServices()) {
                if (!ds.isActif()) continue;
                serviceLabelsByCode.put(ds.getCode(), ds.getDesignation());
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("code", ds.getCode());
                row.put("designation", ds.getDesignation());
                row.put("categorie", ds.getCategorie() != null ? ds.getCategorie() : "Général");
                row.put("unite", ds.getUnite());
                row.put("prixUnitaire", showPrices ? ds.getPrixUnitaire() : null);
                row.put("forfait", ds.isForfait());
                devisServicesList.add(row);
            }
        }
        model.addAttribute("serviceLabelsByCode", serviceLabelsByCode);
        try {
            model.addAttribute("activeDevisServicesJson", objectMapper.writeValueAsString(devisServicesList));
        } catch (Exception e) {
            model.addAttribute("activeDevisServicesJson", "[]");
        }
        model.addAttribute("allTypePhases", typePhaseRepo.findAllByOrderByCodeAsc());
        model.addAttribute("allAppareils", appareilRepo.findAllByOrderByNomAsc());
        model.addAttribute("affectations", affectationRepo.findByProjetIdOrderByDateDebutAsc(id));
        model.addAttribute("concurrencyWarnings", projetService.getConcurrencyWarningsForProject(id));
        model.addAttribute("rjs", rjService.findByProjetId(id));
        model.addAttribute("attachements", attachementService.findByProjetId(id));
        model.addAttribute("ficheInitiale", ficheRepo.findFirstByProjetIdAndTypeOrderByDateGenerationDesc(id, TypeFicheTechnique.INITIALE).orElse(null));
        model.addAttribute("ficheFinale", ficheRepo.findFirstByProjetIdAndTypeOrderByDateGenerationDesc(id, TypeFicheTechnique.FINALE).orElse(null));
        model.addAttribute("nearestWells", puitsService.findNearestCompletedWells(projet.getPuits(), 3));
        model.addAttribute("audits", auditRepo.findByProjetIdOrderByDateActionDesc(id));
        model.addAttribute("avancementPct", dashboardService.computeWeightedProgress(projet.getPhases()));
        return "projets/detail";
    }

    @PostMapping("/{id}/planification")
    public String updatePlanification(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebutPrevue,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFinPrevue,
            @RequestParam(required = false) String odsReference,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate odsDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate odsFin,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id;
        }
        try {
            projetService.updatePlanification(id, dateDebutPrevue, dateFinPrevue, odsReference, odsDebut, odsFin);
            ra.addFlashAttribute("successMsg", "Planification et OSD mis à jour.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=planification";
    }

    @PostMapping("/{id}/phases/{phaseId}/services")
    public String updatePhaseServices(
            @PathVariable Long id,
            @PathVariable Long phaseId,
            @RequestParam(required = false) List<String> serviceCodes,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=planification";
        }
        try {
            projetService.updatePhaseServices(id, phaseId, serviceCodes);
            ra.addFlashAttribute("successMsg", "Services associés à la phase mis à jour.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=planification";
    }

    @PostMapping("/{id}/phases")
    public String addPhase(
            @PathVariable Long id,
            @RequestParam Long typePhaseId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebutPrevue,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFinPrevue,
            @RequestParam(required = false) List<String> serviceCodes,
            @RequestParam(required = false) String motifAjout,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=planification";
        }
        try {
            projetService.addPhase(id, typePhaseId, dateDebutPrevue, dateFinPrevue, serviceCodes, motifAjout);
            ra.addFlashAttribute("successMsg", "Nouvelle phase ajoutée au projet.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=planification";
    }

    @PostMapping("/{id}/appareils")
    public String assignAppareil(
            @PathVariable Long id,
            @RequestParam Long appareilId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @RequestParam(required = false) String commentaire,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=appareils";
        }
        try {
            List<String> concurrent = projetService.assignAppareil(id, appareilId, dateDebut, dateFin, commentaire);
            ra.addFlashAttribute("successMsg", "Appareil affecté au projet.");
            if (!concurrent.isEmpty()) {
                ra.addFlashAttribute("warningMsg", "Attention (affectation parallèle autorisée) : cet appareil est également affecté sur : "
                        + String.join(", ", concurrent));
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=appareils";
    }

    @PostMapping("/{id}/avenants")
    public String createAvenant(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateEffet,
            @RequestParam String motif,
            @RequestParam Map<String, String> allParams,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=devis";
        }
        try {
            Map<String, BigDecimal> updatedPrices = new HashMap<>();
            for (Map.Entry<String, String> e : allParams.entrySet()) {
                if (e.getKey().startsWith("price_") && e.getValue() != null && !e.getValue().isBlank()) {
                    String code = e.getKey().substring("price_".length());
                    updatedPrices.put(code, new BigDecimal(e.getValue().trim().replace(",", ".")));
                }
            }
            Devis created = projetService.createAndActivateAvenant(id, dateEffet, motif, updatedPrices, Set.of());
            ra.addFlashAttribute("successMsg", "Avenant v" + created.getVersion() + " activé à compter du " + dateEffet + ".");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=devis";
    }

    @PostMapping("/{id}/fiches/initiale")
    public String generateFicheInitiale(@PathVariable Long id, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=fiches";
        }
        try {
            ficheService.generateInitiale(id);
            ra.addFlashAttribute("successMsg", "Fiche technique initiale (prévisionnelle) générée depuis les 3 puits les plus proches.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=fiches";
    }

    @PostMapping("/{id}/fiches/finale")
    public String generateFicheFinale(@PathVariable Long id, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=fiches";
        }
        try {
            ficheService.generateFinale(id);
            ra.addFlashAttribute("successMsg", "Fiche technique finale MLSE-113 générée.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=fiches";
    }

    @PostMapping("/{id}/fiches/{ficheId}/valider")
    public String validerFiche(@PathVariable Long id, @PathVariable Long ficheId, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/projets/" + id + "?tab=fiches";
        }
        try {
            ficheService.valider(ficheId);
            ra.addFlashAttribute("successMsg", "Fiche technique validée et figée.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + id + "?tab=fiches";
    }
}
