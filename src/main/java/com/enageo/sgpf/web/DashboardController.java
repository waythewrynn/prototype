package com.enageo.sgpf.web;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.dto.DashboardSummaryDto;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.service.DashboardService;
import com.enageo.sgpf.service.ProjetService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;

@Controller
@RequestMapping("/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final ProjetService projetService;
    private final ContratExternalPort contratPort;
    private final RoleContext roleContext;

    public DashboardController(
            DashboardService dashboardService,
            ProjetService projetService,
            ContratExternalPort contratPort,
            RoleContext roleContext) {
        this.dashboardService = dashboardService;
        this.projetService = projetService;
        this.contratPort = contratPort;
        this.roleContext = roleContext;
    }

    @GetMapping
    public String index(
            @RequestParam(required = false) Long projetId,
            @RequestParam(required = false) Long contratId,
            @RequestParam(defaultValue = "MOIS") String granularity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            Model model) {

        boolean isDirecteur = roleContext.hasAtLeast(RoleUtilisateur.DIRECTEUR);
        // Non-Directeur roles can inspect per-project monitoring; global multi-project view is Directeur's domain
        DashboardSummaryDto summary = dashboardService.computeSummary(projetId, contratId, granularity, dateFrom, dateTo);

        model.addAttribute("summary", summary);
        model.addAttribute("allProjets", projetService.findAll());
        model.addAttribute("allContrats", contratPort.findAll());
        model.addAttribute("selectedProjetId", projetId);
        model.addAttribute("selectedContratId", contratId);
        model.addAttribute("granularity", granularity);
        model.addAttribute("dateFrom", dateFrom);
        model.addAttribute("dateTo", dateTo);
        model.addAttribute("globalAccess", isDirecteur);
        return "dashboard/index";
    }
}
