package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.StatutAttachement;
import com.enageo.sgpf.domain.enums.StatutPhase;
import com.enageo.sgpf.domain.enums.StatutProjet;
import com.enageo.sgpf.domain.enums.StatutRj;
import com.enageo.sgpf.dto.DashboardSummaryDto;
import com.enageo.sgpf.dto.DashboardSummaryDto.MonthlySeriesPoint;
import com.enageo.sgpf.dto.DashboardSummaryDto.ProjectKpiRow;
import com.enageo.sgpf.repository.AttachementRepository;
import com.enageo.sgpf.repository.ProjetRepository;
import com.enageo.sgpf.repository.RjRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final ProjetRepository projetRepo;
    private final RjRepository rjRepo;
    private final AttachementRepository attachementRepo;

    public DashboardService(ProjetRepository projetRepo, RjRepository rjRepo, AttachementRepository attachementRepo) {
        this.projetRepo = projetRepo;
        this.rjRepo = rjRepo;
        this.attachementRepo = attachementRepo;
    }

    public DashboardSummaryDto computeSummary(
            Long projetIdFilter,
            Long contratIdFilter,
            String granularity, // TOUT, MOIS, JOUR
            LocalDate dateFrom,
            LocalDate dateTo) {

        List<Projet> projets = projetRepo.findAllByOrderByIdDesc().stream()
                .filter(p -> projetIdFilter == null || p.getId().equals(projetIdFilter))
                .filter(p -> contratIdFilter == null || p.getExternalContratId().equals(contratIdFilter))
                .toList();

        List<ProjectKpiRow> rows = new ArrayList<>();
        BigDecimal sumAvancement = BigDecimal.ZERO;
        int sumRetardNet = 0;
        BigDecimal sumNpt = BigDecimal.ZERO;
        int sumImprevusDays = 0;
        BigDecimal sumMeters = BigDecimal.ZERO;
        BigDecimal sumEmis = BigDecimal.ZERO;
        BigDecimal sumPendingBilling = BigDecimal.ZERO;
        int enCoursCount = 0;
        int terminesCount = 0;

        Map<String, SeriesAccumulator> seriesMap = new TreeMap<>();
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyy-MM");
        DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        for (Projet p : projets) {
            if (p.getStatut() == StatutProjet.EN_COURS) enCoursCount++;
            if (p.getStatut() == StatutProjet.TERMINE) terminesCount++;

            List<Rj> allRjs = rjRepo.findByProjetIdOrderByDateRapportAsc(p.getId());
            List<Rj> validRjs = allRjs.stream()
                    .filter(r -> r.getStatut() == StatutRj.VALIDE)
                    .filter(r -> dateFrom == null || !r.getDateRapport().isBefore(dateFrom))
                    .filter(r -> dateTo == null || !r.getDateRapport().isAfter(dateTo))
                    .toList();

            // DEC-03 Option B: Weighted avancement by planned phase durations
            BigDecimal avancementPct = computeWeightedProgress(p.getPhases());

            // DEC-01 Option A + handwritten note: Compare actual end (or today if active) vs OSD end,
            // deducting client Stand-by / deductible imprevus days.
            Ods ods = p.getOds();
            LocalDate odsDebut = ods != null ? ods.getDateDebut() : p.getDateDebutPrevue();
            LocalDate odsFin = ods != null ? ods.getDateFin() : p.getDateFinPrevue();
            LocalDate effectiveEnd = resolveEffectiveEndOrToday(p, validRjs);

            int retardBrut = 0;
            if (odsFin != null && effectiveEnd != null && effectiveEnd.isAfter(odsFin)) {
                retardBrut = (int) ChronoUnit.DAYS.between(odsFin, effectiveEnd);
            }
            int deductibleImprevusDays = validRjs.stream()
                    .flatMap(r -> r.getImprevus().stream())
                    .filter(RjImprevu::isAffecteDateFin)
                    .mapToInt(RjImprevu::getJoursImpactDelai)
                    .sum();
            int retardNet = Math.max(0, retardBrut - deductibleImprevusDays);

            BigDecimal meters = BigDecimal.ZERO;
            BigDecimal nptHours = BigDecimal.ZERO;
            for (Rj r : validRjs) {
                BigDecimal dayMeters = r.getLithologies().stream()
                        .map(l -> l.getProfondeurA().subtract(l.getProfondeurDe()))
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal dayNpt = r.getNpts().stream()
                        .map(RjNpt::getDureeHeures)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal dayImp = r.getImprevus().stream()
                        .map(RjImprevu::getDureeHeures)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                meters = meters.add(dayMeters);
                nptHours = nptHours.add(dayNpt);

                String key = "JOUR".equalsIgnoreCase(granularity)
                        ? r.getDateRapport().format(dayFmt)
                        : r.getDateRapport().format(monthFmt);
                seriesMap.computeIfAbsent(key, k -> new SeriesAccumulator()).add(dayMeters, dayNpt, dayImp);
            }

            List<Attachement> atts = attachementRepo.findByProjetIdOrderByPeriodeDebutDescRevisionDesc(p.getId());
            BigDecimal emis = atts.stream()
                    .filter(a -> a.getStatut() == StatutAttachement.EMIS)
                    .map(Attachement::getMontantTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal pending = atts.stream()
                    .filter(a -> a.getStatut() == StatutAttachement.BROUILLON || a.getStatut() == StatutAttachement.REVU)
                    .map(Attachement::getMontantTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            rows.add(new ProjectKpiRow(
                    p.getId(),
                    p.getNom(),
                    p.getPuits().getNom(),
                    p.getExternalContratRef(),
                    p.getExternalClientNom(),
                    p.getModeFacturation(),
                    p.getStatut(),
                    p.getDateDebutPrevue(),
                    p.getDateFinPrevue(),
                    odsDebut,
                    odsFin,
                    effectiveEnd,
                    avancementPct,
                    retardBrut,
                    deductibleImprevusDays,
                    retardNet,
                    meters,
                    nptHours,
                    validRjs.size(),
                    allRjs.size(),
                    emis
            ));

            sumAvancement = sumAvancement.add(avancementPct);
            sumRetardNet += retardNet;
            sumNpt = sumNpt.add(nptHours);
            sumImprevusDays += deductibleImprevusDays;
            sumMeters = sumMeters.add(meters);
            sumEmis = sumEmis.add(emis);
            sumPendingBilling = sumPendingBilling.add(pending);
        }

        BigDecimal avgAvancement = projets.isEmpty()
                ? BigDecimal.ZERO
                : sumAvancement.divide(BigDecimal.valueOf(projets.size()), 1, RoundingMode.HALF_UP);

        List<MonthlySeriesPoint> series = seriesMap.entrySet().stream()
                .map(e -> new MonthlySeriesPoint(
                        e.getKey(), e.getValue().rjCount, e.getValue().meters, e.getValue().npt, e.getValue().imprevus))
                .toList();

        return new DashboardSummaryDto(
                rows,
                projets.size(),
                enCoursCount,
                terminesCount,
                avgAvancement,
                sumRetardNet,
                sumNpt,
                sumImprevusDays,
                sumMeters,
                sumEmis,
                sumPendingBilling,
                series
        );
    }

    /**
     * DEC-03 Option B: Duration-weighted phase completion percentage.
     */
    public BigDecimal computeWeightedProgress(List<ProjetPhase> phases) {
        if (phases == null || phases.isEmpty()) return BigDecimal.ZERO;
        double totalWeight = 0.0;
        double completedWeight = 0.0;
        for (ProjetPhase ph : phases) {
            if (ph.getStatut() == StatutPhase.ANNULEE) continue;
            long plannedDays = (ph.getDateDebutPrevue() != null && ph.getDateFinPrevue() != null)
                    ? Math.max(1L, ChronoUnit.DAYS.between(ph.getDateDebutPrevue(), ph.getDateFinPrevue()) + 1)
                    : 5L;
            totalWeight += plannedDays;
            if (ph.getStatut() == StatutPhase.TERMINEE || ph.getStatut() == StatutPhase.NON_POINTEE) {
                completedWeight += plannedDays;
            } else if (ph.getStatut() == StatutPhase.DEMARREE && ph.getDateDebutReelle() != null) {
                long elapsed = Math.max(1L, ChronoUnit.DAYS.between(ph.getDateDebutReelle(), LocalDate.now()) + 1);
                completedWeight += Math.min(plannedDays * 0.85, elapsed);
            }
        }
        if (totalWeight == 0.0) return BigDecimal.ZERO;
        return BigDecimal.valueOf((completedWeight / totalWeight) * 100.0).setScale(1, RoundingMode.HALF_UP);
    }

    private LocalDate resolveEffectiveEndOrToday(Projet p, List<Rj> validRjs) {
        if (p.getStatut() == StatutProjet.TERMINE || p.getStatut() == StatutProjet.ARRETE_ANNULE) {
            return validRjs.stream().map(Rj::getDateRapport).max(LocalDate::compareTo).orElse(LocalDate.now());
        }
        return LocalDate.now();
    }

    private static class SeriesAccumulator {
        int rjCount = 0;
        BigDecimal meters = BigDecimal.ZERO;
        BigDecimal npt = BigDecimal.ZERO;
        BigDecimal imprevus = BigDecimal.ZERO;

        void add(BigDecimal m, BigDecimal n, BigDecimal i) {
            rjCount++;
            meters = meters.add(m);
            npt = npt.add(n);
            imprevus = imprevus.add(i);
        }
    }
}
