package com.enageo.sgpf.api;

import com.enageo.sgpf.dto.DashboardSummaryDto;
import com.enageo.sgpf.service.DashboardService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardApiController {

    private final DashboardService dashboardService;

    public DashboardApiController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public DashboardSummaryDto summary(
            @RequestParam(required = false) Long projetId,
            @RequestParam(required = false) Long contratId,
            @RequestParam(defaultValue = "MOIS") String granularity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo) {
        return dashboardService.computeSummary(projetId, contratId, granularity, dateFrom, dateTo);
    }
}
