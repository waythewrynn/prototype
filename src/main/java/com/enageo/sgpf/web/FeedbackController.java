package com.enageo.sgpf.web;

import com.enageo.sgpf.domain.entity.FeedbackCapture;
import com.enageo.sgpf.service.FeedbackService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) String categorie,
            @RequestParam(required = false) String statut,
            Model model) {
        List<FeedbackCapture> all = feedbackService.findAll();
        List<FeedbackCapture> filtered = feedbackService.findFiltered(categorie, statut);

        long ouvertCount = all.stream().filter(f -> "OUVERT".equals(f.getStatut())).count();
        long enCoursCount = all.stream().filter(f -> "EN_COURS".equals(f.getStatut())).count();
        long resoluCount = all.stream().filter(f -> "RESOLU".equals(f.getStatut())).count();

        model.addAttribute("captures", filtered);
        model.addAttribute("totalCount", all.size());
        model.addAttribute("ouvertCount", ouvertCount);
        model.addAttribute("enCoursCount", enCoursCount);
        model.addAttribute("resoluCount", resoluCount);
        model.addAttribute("selectedCategorie", categorie != null ? categorie : "");
        model.addAttribute("selectedStatut", statut != null ? statut : "");
        return "feedback/list";
    }

    @PostMapping("/{id}/statut")
    public String updateStatut(@PathVariable Long id,
                               @RequestParam String statut,
                               RedirectAttributes ra) {
        feedbackService.updateStatut(id, statut);
        ra.addFlashAttribute("successMsg", "Statut du feedback #" + id + " mis à jour.");
        return "redirect:/feedback";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        feedbackService.delete(id);
        ra.addFlashAttribute("successMsg", "Capture #" + id + " supprimée du journal.");
        return "redirect:/feedback";
    }
}
