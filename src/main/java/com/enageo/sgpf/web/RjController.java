package com.enageo.sgpf.web;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.NatureRoche;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.domain.enums.StatutRj;
import com.enageo.sgpf.dto.RjExportDto;
import com.enageo.sgpf.dto.RjFormDto;
import com.enageo.sgpf.repository.*;
import com.enageo.sgpf.service.ProjetService;
import com.enageo.sgpf.service.RjService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/projets/{projetId}/rjs")
public class RjController {

    private final RjService rjService;
    private final ProjetService projetService;
    private final AppareilRepository appareilRepo;
    private final TypeOperationRepository typeOpRepo;
    private final CauseNptRepository causeNptRepo;
    private final EntiteResponsableRepository entiteRepo;
    private final RoleContext roleContext;
    private final ObjectMapper objectMapper;

    public RjController(
            RjService rjService,
            ProjetService projetService,
            AppareilRepository appareilRepo,
            TypeOperationRepository typeOpRepo,
            CauseNptRepository causeNptRepo,
            EntiteResponsableRepository entiteRepo,
            RoleContext roleContext,
            ObjectMapper objectMapper) {
        this.rjService = rjService;
        this.projetService = projetService;
        this.appareilRepo = appareilRepo;
        this.typeOpRepo = typeOpRepo;
        this.causeNptRepo = causeNptRepo;
        this.entiteRepo = entiteRepo;
        this.roleContext = roleContext;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/new")
    public String newRj(
            @PathVariable Long projetId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model,
            RedirectAttributes ra) {
        Projet projet = projetService.findById(projetId);
        LocalDate targetDate = date != null ? date : LocalDate.now();
        try {
            rjService.checkOdsWindow(projet, targetDate);
        } catch (Exception e) {
            if (projet.getOds() != null) {
                targetDate = projet.getOds().getDateDebut();
            } else {
                ra.addFlashAttribute("errorMsg", e.getMessage());
                return "redirect:/projets/" + projetId + "?tab=rjs";
            }
        }

        RjFormDto form = new RjFormDto();
        form.setProjetId(projetId);
        form.setDateRapport(targetDate);

        populateFormModel(model, projet, null, form);
        return "rj/form";
    }

    @GetMapping("/{rjId}")
    public String editOrViewRj(@PathVariable Long projetId, @PathVariable Long rjId, Model model) {
        Projet projet = projetService.findById(projetId);
        Rj rj = rjService.findById(rjId);
        RjFormDto form = toFormDto(rj);
        populateFormModel(model, projet, rj, form);
        return "rj/form";
    }

    @PostMapping("/save")
    public String saveRj(
            @PathVariable Long projetId,
            @ModelAttribute("rjForm") RjFormDto form,
            @RequestParam(defaultValue = "save") String action,
            RedirectAttributes ra) {
        form.setProjetId(projetId);
        try {
            Rj saved = rjService.saveDraft(form);
            if ("submit".equals(action)) {
                rjService.submit(saved.getId());
                ra.addFlashAttribute("successMsg", "RJ du " + saved.getDateRapport() + " soumis au Super Intendant pour validation.");
            } else if ("validate".equals(action)) {
                if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
                    ra.addFlashAttribute("errorMsg", "Seul le Super Intendant peut valider un RJ.");
                    return "redirect:/projets/" + projetId + "/rjs/" + saved.getId();
                }
                List<String> warnings = rjService.validate(saved.getId());
                ra.addFlashAttribute("successMsg", "RJ du " + saved.getDateRapport() + " validé et verrouillé.");
                if (!warnings.isEmpty()) {
                    ra.addFlashAttribute("warningMsg", String.join(" ", warnings));
                }
            } else {
                ra.addFlashAttribute("successMsg", "Brouillon RJ du " + saved.getDateRapport() + " enregistré.");
            }
            return "redirect:/projets/" + projetId + "/rjs/" + saved.getId();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
            if (form.getId() != null) {
                return "redirect:/projets/" + projetId + "/rjs/" + form.getId();
            }
            return "redirect:/projets/" + projetId + "/rjs/new?date=" + (form.getDateRapport() != null ? form.getDateRapport() : LocalDate.now());
        }
    }

    @PostMapping("/{rjId}/validate")
    public String validateOnly(@PathVariable Long projetId, @PathVariable Long rjId, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis pour valider.");
            return "redirect:/projets/" + projetId + "/rjs/" + rjId;
        }
        try {
            List<String> warnings = rjService.validate(rjId);
            ra.addFlashAttribute("successMsg", "RJ validé avec succès.");
            if (!warnings.isEmpty()) {
                ra.addFlashAttribute("warningMsg", String.join(" ", warnings));
            }
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + projetId + "/rjs/" + rjId;
    }

    @PostMapping("/{rjId}/unlock")
    public String unlock(
            @PathVariable Long projetId,
            @PathVariable Long rjId,
            @RequestParam String motif,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.SUPER_INTENDANT)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Super Intendant requis pour déverrouiller.");
            return "redirect:/projets/" + projetId + "/rjs/" + rjId;
        }
        try {
            rjService.unlock(rjId, motif);
            ra.addFlashAttribute("successMsg", "RJ déverrouillé. Motif enregistré dans l'audit.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/projets/" + projetId + "/rjs/" + rjId;
    }

    @GetMapping("/{rjId}/export")
    public String export(
            @PathVariable Long projetId,
            @PathVariable Long rjId,
            @RequestParam(defaultValue = "INTERNE") String type,
            Model model) {
        RjExportDto dto = rjService.buildExportDto(rjId, type, roleContext.canSeePrices());
        model.addAttribute("report", dto);
        model.addAttribute("projetId", projetId);
        return "rj/export";
    }

    private void populateFormModel(Model model, Projet projet, Rj rj, RjFormDto form) {
        LocalDate effectiveDate = form.getDateRapport() != null ? form.getDateRapport() : LocalDate.now();
        boolean readOnly = rj != null && rj.getStatut() == StatutRj.VALIDE;
        boolean restrictedMode = rj != null && rjService.isRestrictedEditMode(rj);

        List<CauseNpt> leafCauses = causeNptRepo.findAllByOrderByCodeAsc().stream()
                .filter(CauseNpt::isLeaf)
                .toList();
        List<TypeOperation> opTypes = typeOpRepo.findAllByOrderByLibelleAsc();

        model.addAttribute("projet", projet);
        model.addAttribute("rj", rj);
        model.addAttribute("rjForm", form);
        model.addAttribute("readOnly", readOnly);
        model.addAttribute("restrictedMode", restrictedMode);
        model.addAttribute("odsDebut", projet.getOds() != null ? projet.getOds().getDateDebut() : null);
        model.addAttribute("odsFinEffective", rjService.getEffectiveOdsEndDate(projet));
        model.addAttribute("expectedStartDepth", rjService.getSuggestedStartDepthBefore(projet.getId(), effectiveDate));
        model.addAttribute("appareils", appareilRepo.findAllByOrderByNomAsc());
        model.addAttribute("phases", projet.getPhases());
        model.addAttribute("devisServices", projetService.getAllActiveDevisServices(projet.getId(), effectiveDate, roleContext.canSeePrices()));
        model.addAttribute("operationTypes", opTypes);
        model.addAttribute("naturesRoche", NatureRoche.values());
        model.addAttribute("nptCauses", leafCauses);
        model.addAttribute("entitesResponsables", entiteRepo.findAllByOrderByCodeAsc());
        List<Map<String, Object>> nptHierarchy = new ArrayList<>();
        for (CauseNpt c : leafCauses) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("code", c.getCode());
            if (c.getParent() != null && c.getParent().getParent() != null) {
                m.put("origine", c.getParent().getParent().getLibelle());
                m.put("niveau1", c.getParent().getLibelle());
                m.put("niveau2", c.getLibelle());
            } else if (c.getParent() != null) {
                m.put("origine", c.getParent().getLibelle());
                m.put("niveau1", "Général");
                m.put("niveau2", c.getLibelle());
            } else {
                m.put("origine", "Autre");
                m.put("niveau1", "Général");
                m.put("niveau2", c.getLibelle());
            }
            nptHierarchy.add(m);
        }

        try {
            model.addAttribute("opTypesJson", objectMapper.writeValueAsString(opTypes));
            model.addAttribute("allServicesJson", objectMapper.writeValueAsString(
                    projetService.getAllActiveDevisServices(projet.getId(), effectiveDate, roleContext.canSeePrices())));
            model.addAttribute("initialFormJson", objectMapper.writeValueAsString(form));
            model.addAttribute("nptCausesJson", objectMapper.writeValueAsString(nptHierarchy));
        } catch (Exception e) {
            model.addAttribute("opTypesJson", "[]");
            model.addAttribute("allServicesJson", "[]");
            model.addAttribute("initialFormJson", "{}");
            model.addAttribute("nptCausesJson", "[]");
        }
    }

    private RjFormDto toFormDto(Rj rj) {
        RjFormDto form = new RjFormDto();
        form.setId(rj.getId());
        form.setProjetId(rj.getProjet().getId());
        form.setDateRapport(rj.getDateRapport());
        form.setAppareilId(rj.getAppareil() != null ? rj.getAppareil().getId() : null);
        form.setClotureType(rj.getClotureType().name());
        form.setMotifCloture(rj.getMotifCloture());
        form.setRemarques(rj.getRemarques());

        for (RjPhase rp : rj.getRjPhases()) {
            RjFormDto.PhaseEntry pe = new RjFormDto.PhaseEntry();
            pe.setProjetPhaseId(rp.getProjetPhase().getId());
            pe.setPhaseTermineeCeJour(rp.isPhaseTermineeCeJour());
            for (RjServiceLigne l : rp.getServiceLignes()) {
                RjFormDto.ServiceEntry se = new RjFormDto.ServiceEntry();
                se.setDevisServiceId(l.getDevisService().getId());
                se.setQuantite(l.getQuantite().stripTrailingZeros().toPlainString());
                pe.getServices().add(se);
            }
            form.getPhases().add(pe);
        }
        for (RjOperation op : rj.getOperations()) {
            RjFormDto.OperationEntry oe = new RjFormDto.OperationEntry();
            oe.setTypeOperationId(op.getTypeOperation().getId());
            oe.setNomOperation(op.getNomOperation());
            oe.setParametresJson(op.getParametresJson());
            oe.setCommentaire(op.getCommentaire());
            form.getOperations().add(oe);
        }
        for (RjLithologie l : rj.getLithologies()) {
            RjFormDto.LithologieEntry le = new RjFormDto.LithologieEntry();
            le.setProfondeurDe(l.getProfondeurDe().stripTrailingZeros().toPlainString());
            le.setProfondeurA(l.getProfondeurA().stripTrailingZeros().toPlainString());
            le.setNomEtage(l.getNomEtage());
            le.setNatureRoche(l.getNatureRoche().name());
            le.setCommentaire(l.getCommentaire());
            form.getLithologies().add(le);
        }
        for (RjNpt n : rj.getNpts()) {
            RjFormDto.NptEntry ne = new RjFormDto.NptEntry();
            ne.setCauseNptId(n.getCauseNpt().getId());
            ne.setEntiteResponsableId(n.getEntiteResponsable().getId());
            ne.setDureeHeures(n.getDureeHeures().stripTrailingZeros().toPlainString());
            ne.setCommentaire(n.getCommentaire());
            form.getNpts().add(ne);
        }
        for (RjImprevu i : rj.getImprevus()) {
            RjFormDto.ImprevuEntry ie = new RjFormDto.ImprevuEntry();
            ie.setTypeImprevu(i.getTypeImprevu());
            ie.setDureeHeures(i.getDureeHeures().stripTrailingZeros().toPlainString());
            ie.setJoursImpactDelai(i.getJoursImpactDelai());
            ie.setResponsable(i.getResponsable());
            ie.setAffecteDateFin(i.isAffecteDateFin());
            ie.setCommentaire(i.getCommentaire());
            form.getImprevus().add(ie);
        }
        return form;
    }
}
