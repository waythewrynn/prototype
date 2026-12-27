package com.enageo.sgpf.dto;

import com.enageo.sgpf.domain.enums.ModeFacturation;
import com.enageo.sgpf.domain.enums.StatutProjet;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DashboardSummaryDto(
        List<ProjectKpiRow> projects,
        int totalProjets,
        int projetsEnCours,
        int projetsTermines,
        BigDecimal averageAvancementPct,
        int totalRetardNetJours,
        BigDecimal totalNptHeures,
        int totalJoursImprevusDeductibles,
        BigDecimal totalMetersDrilled,
        BigDecimal totalMontantEmis,
        BigDecimal totalMontantBrouillonRevu,
        List<MonthlySeriesPoint> monthlyActivity
) {
    public record ProjectKpiRow(
            Long projetId,
            String nom,
            String puitsNom,
            String contratRef,
            String clientNom,
            ModeFacturation modeFacturation,
            StatutProjet statut,
            LocalDate dateDebutPrevue,
            LocalDate dateFinPrevue,
            LocalDate odsDebut,
            LocalDate odsFin,
            LocalDate dateFinEffectiveOuCourante,
            BigDecimal avancementPct,
            int retardBrutJours,
            int joursImprevusDeductibles,
            int retardNetJours,
            BigDecimal metersDrilled,
            BigDecimal nptHeures,
            int rjsValidesCount,
            int rjsTotalCount,
            BigDecimal montantEmis
    ) {}

    public record MonthlySeriesPoint(
            String periodeLabel,
            int rjCount,
            BigDecimal metersDrilled,
            BigDecimal nptHeures,
            BigDecimal imprevusHeures
    ) {}
}
