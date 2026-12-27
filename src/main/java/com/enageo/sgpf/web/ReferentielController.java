package com.enageo.sgpf.web;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.Appareil;
import com.enageo.sgpf.domain.entity.PhaseTemplate;
import com.enageo.sgpf.domain.entity.PhaseTemplateItem;
import com.enageo.sgpf.domain.entity.Puits;
import com.enageo.sgpf.domain.entity.TypePhase;
import com.enageo.sgpf.domain.enums.ForfaitMode;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.domain.enums.StatutAppareil;
import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.model.ExternalService;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import com.enageo.sgpf.repository.AppareilRepository;
import com.enageo.sgpf.repository.PhaseTemplateRepository;
import com.enageo.sgpf.repository.TypePhaseRepository;
import com.enageo.sgpf.service.PuitsService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/referentiels")
public class ReferentielController {

    private final PuitsService puitsService;
    private final AppareilRepository appareilRepo;
    private final PhaseTemplateRepository templateRepo;
    private final TypePhaseRepository typePhaseRepo;
    private final ContratExternalPort contratPort;
    private final ProgrammeExternalPort programmePort;
    private final ServiceExternalPort servicePort;
    private final RoleContext roleContext;

    public ReferentielController(
            PuitsService puitsService,
            AppareilRepository appareilRepo,
            PhaseTemplateRepository templateRepo,
            TypePhaseRepository typePhaseRepo,
            ContratExternalPort contratPort,
            ProgrammeExternalPort programmePort,
            ServiceExternalPort servicePort,
            RoleContext roleContext) {
        this.puitsService = puitsService;
        this.appareilRepo = appareilRepo;
        this.templateRepo = templateRepo;
        this.typePhaseRepo = typePhaseRepo;
        this.contratPort = contratPort;
        this.programmePort = programmePort;
        this.servicePort = servicePort;
        this.roleContext = roleContext;
    }

    @GetMapping
    public String index(Model model) {
        return contrats(model);
    }

    @GetMapping("/contrats")
    public String contrats(Model model) {
        List<ExternalContrat> contrats = contratPort.findImported();
        List<ExternalContrat> unimportedContrats = contratPort.findUnimported();
        Map<Long, Integer> programmeCountByContrat = new LinkedHashMap<>();
        Map<Long, Integer> availableProgrammeCountByContrat = new LinkedHashMap<>();
        for (ExternalContrat c : contrats) {
            programmeCountByContrat.put(c.id(), programmePort.findImportedByContratId(c.id()).size());
            availableProgrammeCountByContrat.put(c.id(), programmePort.findByContratId(c.id()).size());
        }
        for (ExternalContrat uc : unimportedContrats) {
            availableProgrammeCountByContrat.put(uc.id(), programmePort.findByContratId(uc.id()).size());
        }
        model.addAttribute("contrats", contrats);
        model.addAttribute("unimportedContrats", unimportedContrats);
        model.addAttribute("programmeCountByContrat", programmeCountByContrat);
        model.addAttribute("availableProgrammeCountByContrat", availableProgrammeCountByContrat);
        return "referentiels/contrats";
    }

    @GetMapping("/contrats/{contratId}")
    public String contratDetail(@PathVariable Long contratId, Model model) {
        ExternalContrat contrat = contratPort.findById(contratId)
                .orElseThrow(() -> new IllegalArgumentException("Contrat introuvable: " + contratId));
        List<ExternalProgramme> programmes = programmePort.findImportedByContratId(contratId);
        List<ExternalProgramme> unimportedProgrammes = programmePort.findUnimportedByContratId(contratId);
        Map<Long, Integer> serviceCountByProgramme = new LinkedHashMap<>();
        for (ExternalProgramme p : programmes) {
            serviceCountByProgramme.put(p.id(), servicePort.findByProgrammeId(p.id()).size());
        }
        for (ExternalProgramme p : unimportedProgrammes) {
            serviceCountByProgramme.put(p.id(), servicePort.findByProgrammeId(p.id()).size());
        }
        model.addAttribute("contrat", contrat);
        model.addAttribute("programmes", programmes);
        model.addAttribute("unimportedProgrammes", unimportedProgrammes);
        model.addAttribute("serviceCountByProgramme", serviceCountByProgramme);
        return "referentiels/contrat-detail";
    }

    @GetMapping("/programmes/{programmeId}")
    public String programmeDetail(@PathVariable Long programmeId, Model model) {
        ExternalProgramme programme = programmePort.findById(programmeId)
                .orElseThrow(() -> new IllegalArgumentException("Programme introuvable: " + programmeId));
        ExternalContrat contrat = contratPort.findById(programme.contratId())
                .orElseThrow(() -> new IllegalArgumentException("Contrat parent introuvable: " + programme.contratId()));
        List<ExternalService> services = servicePort.findByProgrammeId(programmeId);
        Map<String, List<String>> reusedInProgrammesByCode = new LinkedHashMap<>();
        for (ExternalService s : services) {
            List<String> others = servicePort.findOtherProgrammeCodesByServiceCode(s.code(), programmeId);
            if (!others.isEmpty()) {
                reusedInProgrammesByCode.put(s.code(), others);
            }
        }

        model.addAttribute("contrat", contrat);
        model.addAttribute("programme", programme);
        model.addAttribute("services", services);
        model.addAttribute("reusedInProgrammesByCode", reusedInProgrammesByCode);
        model.addAttribute("forfaitModes", ForfaitMode.values());
        return "referentiels/programme-detail";
    }

    @GetMapping("/puits")
    public String puits(Model model) {
        model.addAttribute("puitsList", puitsService.findAll());
        return "referentiels/puits";
    }

    @GetMapping("/templates")
    public String templates(Model model) {
        model.addAttribute("templates", templateRepo.findAllByOrderByIdAsc());
        model.addAttribute("typePhases", typePhaseRepo.findAll(Sort.by("id").ascending()));
        return "referentiels/templates";
    }

    @PostMapping("/templates")
    public String createTemplate(
            @RequestParam String nom,
            @RequestParam(required = false) String description,
            @RequestParam(name = "typePhaseIds", required = false) List<Long> typePhaseIds,
            @RequestParam(name = "dureesJours", required = false) List<Integer> dureesJours,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/referentiels/templates";
        }
        try {
            if (nom == null || nom.isBlank()) {
                throw new IllegalArgumentException("Le nom du modèle est obligatoire.");
            }
            if (typePhaseIds == null || typePhaseIds.isEmpty()) {
                throw new IllegalArgumentException("Sélectionnez au moins une phase pour le modèle.");
            }
            PhaseTemplate tpl = new PhaseTemplate();
            tpl.setNom(nom.trim());
            tpl.setDescription(description != null ? description.trim() : "");
            tpl.setIcone("bi-layers");

            int ordre = 1;
            for (int i = 0; i < typePhaseIds.size(); i++) {
                Long tpId = typePhaseIds.get(i);
                if (tpId == null) continue;
                TypePhase tp = typePhaseRepo.findById(tpId)
                        .orElseThrow(() -> new IllegalArgumentException("Type de phase introuvable: " + tpId));
                int duree = (dureesJours != null && i < dureesJours.size() && dureesJours.get(i) != null && dureesJours.get(i) > 0)
                        ? dureesJours.get(i) : 3;
                PhaseTemplateItem item = new PhaseTemplateItem();
                item.setTemplate(tpl);
                item.setOrdre(ordre++);
                item.setTypePhase(tp);
                item.setDureeJoursDefaut(duree);
                item.setDefaultServiceCodesCsv(null);
                tpl.getItems().add(item);
            }
            if (tpl.getItems().isEmpty()) {
                throw new IllegalArgumentException("Sélectionnez au moins une phase valide.");
            }
            templateRepo.save(tpl);
            ra.addFlashAttribute("successMsg", "Modèle « " + tpl.getNom() + " » créé avec " + tpl.getItems().size() + " phase(s).");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Erreur : " + e.getMessage());
        }
        return "redirect:/referentiels/templates";
    }

    @GetMapping("/appareils")
    public String appareils(Model model) {
        model.addAttribute("appareils", appareilRepo.findAllByOrderByNomAsc());
        return "referentiels/appareils";
    }

    @PostMapping("/puits")
    public String createPuits(
            @RequestParam String nom,
            @RequestParam String bassin,
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam BigDecimal profondeurCible,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/referentiels/puits";
        }
        try {
            Puits p = new Puits();
            p.setNom(nom.trim());
            p.setBassin(bassin.trim());
            p.setLatitude(latitude);
            p.setLongitude(longitude);
            p.setProfondeurCible(profondeurCible);
            p.setHistoriqueTermine(false);
            puitsService.save(p);
            ra.addFlashAttribute("successMsg", "Puits " + p.getNom() + " créé.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Erreur : " + e.getMessage());
        }
        return "redirect:/referentiels/puits";
    }

    @PostMapping("/appareils")
    public String createAppareil(
            @RequestParam String nom,
            @RequestParam String typeAppareil,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/referentiels/appareils";
        }
        try {
            Appareil a = new Appareil();
            a.setNom(nom.trim());
            a.setTypeAppareil(typeAppareil.trim());
            a.setStatut(StatutAppareil.DISPONIBLE);
            appareilRepo.save(a);
            ra.addFlashAttribute("successMsg", "Appareil " + a.getNom() + " ajouté.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Erreur : " + e.getMessage());
        }
        return "redirect:/referentiels/appareils";
    }

    @PostMapping("/contrats/import")
    public String importExternalContrat(@RequestParam Long contratId, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/referentiels/contrats";
        }
        try {
            ExternalContrat imported = contratPort.importIntoSgpf(contratId);
            ra.addFlashAttribute("successMsg",
                    "Contrat " + imported.reference() + " (" + imported.clientNom()
                            + ") importé depuis Facturation. Choisissez maintenant les programmes à activer.");
            return "redirect:/referentiels/contrats/" + imported.id();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Erreur : " + e.getMessage());
            return "redirect:/referentiels/contrats";
        }
    }

    @PostMapping("/programmes/import")
    public String importExternalProgrammes(
            @RequestParam Long contratId,
            @RequestParam(name = "programmeIds", required = false) List<Long> programmeIds,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis.");
            return "redirect:/referentiels/contrats/" + contratId;
        }
        try {
            if (programmeIds == null || programmeIds.isEmpty()) {
                throw new IllegalArgumentException("Veuillez cocher au moins un programme à ajouter.");
            }
            int count = 0;
            for (Long pid : programmeIds) {
                ExternalProgramme prog = programmePort.findById(pid)
                        .orElseThrow(() -> new IllegalArgumentException("Programme introuvable: " + pid));
                if (!prog.contratId().equals(contratId)) {
                    throw new IllegalArgumentException("Programme " + prog.code() + " n'appartient pas à ce contrat.");
                }
                programmePort.importIntoSgpf(pid);
                count++;
            }
            ra.addFlashAttribute("successMsg", count + " programme(s) ajouté(s) avec leurs services synchronisés depuis Facturation.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", "Erreur : " + e.getMessage());
        }
        return "redirect:/referentiels/contrats/" + contratId;
    }
}
