package com.enageo.sgpf.web;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.Attachement;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.domain.enums.TypeAttachement;
import com.enageo.sgpf.service.AttachementServiceLogic;
import com.enageo.sgpf.service.ProjetService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.YearMonth;
import java.util.Optional;

@Controller
@RequestMapping("/attachements")
public class AttachementController {

    private final AttachementServiceLogic attachementService;
    private final ProjetService projetService;
    private final RoleContext roleContext;

    public AttachementController(
            AttachementServiceLogic attachementService,
            ProjetService projetService,
            RoleContext roleContext) {
        this.attachementService = attachementService;
        this.projetService = projetService;
        this.roleContext = roleContext;
    }

    @GetMapping
    public String list(Model model) {
        if (!roleContext.canSeePrices()) {
            model.addAttribute("accessDenied", true);
        }
        model.addAttribute("attachements", attachementService.findAll());
        model.addAttribute("projets", projetService.findAll());
        model.addAttribute("currentMonth", YearMonth.now().toString());
        return "attachements/list";
    }

    @PostMapping("/generate")
    public String generate(
            @RequestParam Long projetId,
            @RequestParam TypeAttachement type,
            @RequestParam(required = false) String mois,
            RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : seul le Chef de Groupe ou Directeur peut générer/valider un attachement.");
            return "redirect:/attachements";
        }
        try {
            YearMonth ym = (mois != null && !mois.isBlank()) ? YearMonth.parse(mois) : YearMonth.now();
            Optional<Attachement> created = attachementService.generate(projetId, type, ym);
            if (created.isEmpty()) {
                ra.addFlashAttribute("warningMsg", "HYP-07 : Aucune prestation facturable validée (0 DA) pour cette période — aucun attachement généré.");
                return "redirect:/attachements";
            }
            ra.addFlashAttribute("successMsg", "Attachement généré en brouillon (rev." + created.get().getRevision() + ").");
            return "redirect:/attachements/" + created.get().getId();
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/attachements";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        if (!roleContext.canSeePrices()) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : le Chef de Chantier ne peut pas consulter les montants de facturation.");
            return "redirect:/projets";
        }
        Attachement att = attachementService.findById(id);
        model.addAttribute("attachement", att);
        model.addAttribute("completenessWarnings", attachementService.getCompletenessWarnings(att));
        return "attachements/detail";
    }

    @PostMapping("/{id}/recalculate")
    public String recalculate(@PathVariable Long id, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Chef de Groupe requis.");
            return "redirect:/attachements/" + id;
        }
        try {
            attachementService.recalculate(id);
            ra.addFlashAttribute("successMsg", "Attachement recalculé à partir des RJ validés.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/attachements/" + id;
    }

    @PostMapping("/{id}/review")
    public String review(@PathVariable Long id, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Chef de Groupe requis.");
            return "redirect:/attachements/" + id;
        }
        try {
            attachementService.markReviewed(id);
            ra.addFlashAttribute("successMsg", "Attachement marqué comme Revu.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/attachements/" + id;
    }

    @PostMapping("/{id}/emit")
    public String emit(@PathVariable Long id, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Chef de Groupe requis.");
            return "redirect:/attachements/" + id;
        }
        try {
            attachementService.emit(id);
            ra.addFlashAttribute("successMsg", "Attachement Émis et figé définitivement.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/attachements/" + id;
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam String motif, RedirectAttributes ra) {
        if (!roleContext.hasAtLeast(RoleUtilisateur.CHEF_GROUPE)) {
            ra.addFlashAttribute("errorMsg", "Accès refusé : rôle Chef de Groupe requis.");
            return "redirect:/attachements/" + id;
        }
        try {
            attachementService.cancelEmitted(id, motif);
            ra.addFlashAttribute("warningMsg", "Attachement annulé (HYP-01). Les RJ de la période peuvent être corrigés puis un nouvel attachement révisé généré.");
        } catch (Exception e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        }
        return "redirect:/attachements/" + id;
    }
}
