package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.*;
import com.enageo.sgpf.repository.AttachementRepository;
import com.enageo.sgpf.repository.ProjetRepository;
import com.enageo.sgpf.repository.RjRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

@Service
public class AttachementServiceLogic {

    private final AttachementRepository attRepo;
    private final ProjetRepository projetRepo;
    private final RjRepository rjRepo;
    private final ProjetService projetService;
    private final AuditService auditService;

    public AttachementServiceLogic(
            AttachementRepository attRepo,
            ProjetRepository projetRepo,
            RjRepository rjRepo,
            ProjetService projetService,
            AuditService auditService) {
        this.attRepo = attRepo;
        this.projetRepo = projetRepo;
        this.rjRepo = rjRepo;
        this.projetService = projetService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Attachement> findAll() {
        return attRepo.findAllByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public List<Attachement> findByProjetId(Long projetId) {
        return attRepo.findByProjetIdOrderByPeriodeDebutDescRevisionDesc(projetId);
    }

    @Transactional(readOnly = true)
    public Attachement findById(Long id) {
        return attRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Attachement introuvable: " + id));
    }

    /**
     * Generates a Monthly or Final attachement in BROUILLON status.
     * Returns Optional.empty() when total billable amount is 0 DA (HYP-07 Option B).
     */
    @Transactional
    public Optional<Attachement> generate(Long projetId, TypeAttachement type, YearMonth month) {
        Projet projet = projetRepo.findById(projetId)
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable."));

        LocalDate debut;
        LocalDate fin;
        if (type == TypeAttachement.MENSUEL) {
            if (month == null) month = YearMonth.now();
            debut = month.atDay(1);
            fin = month.atEndOfMonth();
        } else {
            Ods ods = projet.getOds();
            List<Rj> allRjs = rjRepo.findByProjetIdOrderByDateRapportAsc(projetId);
            debut = allRjs.stream().map(Rj::getDateRapport).min(LocalDate::compareTo)
                    .orElse(ods != null ? ods.getDateDebut() : LocalDate.now());
            fin = allRjs.stream().map(Rj::getDateRapport).max(LocalDate::compareTo)
                    .orElse(ods != null ? ods.getDateFin() : LocalDate.now());
        }

        // Check if active (non-ANNULE) attachement already exists for same period
        List<Attachement> existing = attRepo.findByProjetIdOrderByPeriodeDebutDescRevisionDesc(projetId);
        Optional<Attachement> activeSamePeriod = existing.stream()
                .filter(a -> a.getType() == type && a.getPeriodeDebut().equals(debut) && a.getStatut() != StatutAttachement.ANNULE)
                .findFirst();
        if (activeSamePeriod.isPresent()) {
            throw new IllegalStateException("Un attachement actif existe déjà pour cette période (Statut: "
                    + activeSamePeriod.get().getStatut().getLabel() + "). Utilisez Recalculer.");
        }

        int nextRevision = existing.stream()
                .filter(a -> a.getType() == type && a.getPeriodeDebut().equals(debut))
                .mapToInt(Attachement::getRevision)
                .max().orElse(0) + 1;

        List<AttachementService> computedLines = computeLines(projet, debut, fin);
        BigDecimal total = computedLines.stream()
                .map(AttachementService::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // HYP-07 B: Do not generate an attachement when there is 0 DA billable
        if (computedLines.isEmpty() || total.compareTo(BigDecimal.ZERO) == 0) {
            return Optional.empty();
        }

        Attachement att = new Attachement();
        att.setProjet(projet);
        att.setType(type);
        att.setPeriodeDebut(debut);
        att.setPeriodeFin(fin);
        att.setRevision(nextRevision);
        att.setStatut(StatutAttachement.BROUILLON);
        att.setARecalculer(false);
        att.setMontantTotal(total.setScale(2, RoundingMode.HALF_UP));
        att.setDateGeneration(LocalDateTime.now());
        for (AttachementService line : computedLines) {
            line.setAttachement(att);
            att.getLignes().add(line);
        }
        Attachement saved = attRepo.save(att);
        auditService.log("GENERER_ATTACHEMENT", "Attachement", saved.getId(), projetId,
                "Génération " + type.getLabel() + " rev." + nextRevision, null);
        return Optional.of(saved);
    }

    @Transactional
    public Attachement recalculate(Long attachementId) {
        Attachement att = findById(attachementId);
        if (att.getStatut() == StatutAttachement.EMIS || att.getStatut() == StatutAttachement.ANNULE) {
            throw new IllegalStateException("Impossible de recalculer un attachement " + att.getStatut().getLabel() + ".");
        }
        LocalDate debut = att.getPeriodeDebut();
        LocalDate fin = att.getPeriodeFin();
        if (att.getType() == TypeAttachement.FINAL) {
            List<Rj> allRjs = rjRepo.findByProjetIdOrderByDateRapportAsc(att.getProjet().getId());
            if (!allRjs.isEmpty()) {
                debut = allRjs.get(0).getDateRapport();
                fin = allRjs.get(allRjs.size() - 1).getDateRapport();
                att.setPeriodeDebut(debut);
                att.setPeriodeFin(fin);
            }
        }

        List<AttachementService> newLines = computeLines(att.getProjet(), debut, fin);
        BigDecimal total = newLines.stream()
                .map(AttachementService::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        att.getLignes().clear();
        for (AttachementService line : newLines) {
            line.setAttachement(att);
            att.getLignes().add(line);
        }
        att.setMontantTotal(total.setScale(2, RoundingMode.HALF_UP));
        att.setARecalculer(false);
        att.setStatut(StatutAttachement.BROUILLON);
        att.setDateGeneration(LocalDateTime.now());
        Attachement saved = attRepo.save(att);
        auditService.log("RECALCULER_ATTACHEMENT", "Attachement", saved.getId(), att.getProjet().getId(),
                "Recalcul attachement rev." + saved.getRevision(), null);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<String> getCompletenessWarnings(Attachement att) {
        List<String> warnings = new ArrayList<>();
        if (att.isARecalculer()) {
            warnings.add("Un RJ de la période a été modifié/validé : veuillez cliquer sur « Recalculer ».");
        }
        List<Rj> periodRjs = rjRepo.findByProjetIdAndDateRapportBetweenOrderByDateRapportAsc(
                att.getProjet().getId(), att.getPeriodeDebut(), att.getPeriodeFin());
        List<LocalDate> nonValides = periodRjs.stream()
                .filter(r -> r.getStatut() != StatutRj.VALIDE)
                .map(Rj::getDateRapport)
                .toList();
        if (!nonValides.isEmpty()) {
            warnings.add("HYP-06 : Des RJ de la période ne sont pas encore validés : " + nonValides);
        }
        if (periodRjs.isEmpty()) {
            warnings.add("HYP-06 : Aucun RJ saisi sur la période.");
        }
        if (att.getType() == TypeAttachement.MENSUEL) {
            boolean projectClosed = att.getProjet().getStatut() == StatutProjet.TERMINE
                    || att.getProjet().getStatut() == StatutProjet.ARRETE_ANNULE;
            if (!projectClosed && att.getPeriodeFin().isAfter(LocalDate.now())) {
                warnings.add("HYP-06 : Le mois en cours n'est pas encore échu (fin le " + att.getPeriodeFin() + ").");
            }
        }
        return warnings;
    }

    @Transactional
    public Attachement markReviewed(Long attachementId) {
        Attachement att = findById(attachementId);
        if (att.getStatut() != StatutAttachement.BROUILLON) {
            throw new IllegalStateException("Seul un attachement en Brouillon peut passer à Revu.");
        }
        List<String> blockers = getCompletenessWarnings(att);
        if (!blockers.isEmpty()) {
            throw new IllegalStateException(String.join(" | ", blockers));
        }
        att.setStatut(StatutAttachement.REVU);
        Attachement saved = attRepo.save(att);
        auditService.log("REVUE_ATTACHEMENT", "Attachement", saved.getId(), att.getProjet().getId(),
                "Passage en statut Revu", null);
        return saved;
    }

    @Transactional
    public Attachement emit(Long attachementId) {
        Attachement att = findById(attachementId);
        if (att.getStatut() != StatutAttachement.REVU) {
            throw new IllegalStateException("L'attachement doit être au statut Revu avant d'être Émis.");
        }
        List<String> blockers = getCompletenessWarnings(att);
        if (!blockers.isEmpty()) {
            throw new IllegalStateException(String.join(" | ", blockers));
        }
        att.setStatut(StatutAttachement.EMIS);
        att.setDateEmission(LocalDateTime.now());
        Attachement saved = attRepo.save(att);
        auditService.log("EMETTRE_ATTACHEMENT", "Attachement", saved.getId(), att.getProjet().getId(),
                "Émission définitive de l'attachement (" + saved.getMontantTotal() + " DA)", null);
        return saved;
    }

    /**
     * HYP-01 Option B: Chef de Groupe / Directeur can cancel an EMIS attachement with mandatory reason,
     * preserving history and allowing RJ correction + revised attachement generation.
     */
    @Transactional
    public Attachement cancelEmitted(Long attachementId, String motif) {
        if (motif == null || motif.isBlank()) {
            throw new IllegalArgumentException("Un motif obligatoire est requis pour annuler un attachement Émis.");
        }
        Attachement att = findById(attachementId);
        if (att.getStatut() != StatutAttachement.EMIS) {
            throw new IllegalStateException("Seul un attachement Émis peut être annulé.");
        }
        att.setStatut(StatutAttachement.ANNULE);
        att.setMotifAnnulation(motif.trim());
        Attachement saved = attRepo.save(att);
        auditService.log("ANNULER_ATTACHEMENT", "Attachement", saved.getId(), att.getProjet().getId(),
                motif.trim(), "{\"revision\":" + saved.getRevision() + "}");
        return saved;
    }

    /**
     * Core tariff grouping engine (Annexe_Technique.md §1 & §2):
     * - Unit services: Gaps & Islands contiguous blocks by (codeService, prixUnitaire) across Devis versions.
     * - Forfaits (FT): DEC-02 case-by-case (ACHEVEMENT_100 vs AVANCEMENT_PCT cumulative catch-up).
     */
    private List<AttachementService> computeLines(Projet projet, LocalDate debut, LocalDate fin) {
        List<Rj> validRjs = rjRepo.findByProjetIdAndStatutOrderByDateRapportAsc(projet.getId(), StatutRj.VALIDE).stream()
                .filter(r -> !r.getDateRapport().isBefore(debut) && !r.getDateRapport().isAfter(fin))
                .toList();

        // Group daily quantities for non-forfait services: codeService -> (dateRapport, unitPrice) -> daily aggregate
        record DailyKey(LocalDate date, BigDecimal price) {}
        record DailyMeta(String designation, String unite, BigDecimal qty) {}

        Map<String, List<DailyEntry>> unitDailyByCode = new TreeMap<>();
        Map<String, List<ForfaitEntry>> forfaitInPeriodByCode = new TreeMap<>();

        for (Rj rj : validRjs) {
            for (RjPhase rp : rj.getRjPhases()) {
                for (RjServiceLigne l : rp.getServiceLignes()) {
                    if (l.getQuantite().compareTo(BigDecimal.ZERO) <= 0) continue;
                    DevisService ds = l.getDevisService();
                    if (ds.isForfait()) {
                        forfaitInPeriodByCode.computeIfAbsent(ds.getCode(), k -> new ArrayList<>())
                                .add(new ForfaitEntry(rj.getDateRapport(), ds, l.getQuantite()));
                    } else {
                        unitDailyByCode.computeIfAbsent(ds.getCode(), k -> new ArrayList<>())
                                .add(new DailyEntry(rj.getDateRapport(), ds.getDesignation(), ds.getUnite(),
                                        ds.getPrixUnitaire().setScale(4, RoundingMode.HALF_UP), l.getQuantite()));
                    }
                }
            }
        }

        List<AttachementService> result = new ArrayList<>();

        // 1. Gaps & Islands for unit services
        for (Map.Entry<String, List<DailyEntry>> entry : unitDailyByCode.entrySet()) {
            String code = entry.getKey();
            // Pre-aggregate same day + same price
            Map<LocalDate, DailyEntry> dailyAgg = new TreeMap<>();
            for (DailyEntry de : entry.getValue()) {
                dailyAgg.merge(de.date(), de, (a, b) -> new DailyEntry(
                        a.date(), a.designation(), a.unite(), a.price(), a.qty().add(b.qty())));
            }

            DailyEntry blockStart = null;
            LocalDate blockEnd = null;
            BigDecimal blockQty = BigDecimal.ZERO;

            for (DailyEntry day : dailyAgg.values()) {
                if (blockStart == null) {
                    blockStart = day;
                    blockEnd = day.date();
                    blockQty = day.qty();
                } else if (blockStart.price().compareTo(day.price()) == 0) {
                    blockEnd = day.date();
                    blockQty = blockQty.add(day.qty());
                } else {
                    result.add(buildLine(code, blockStart.designation(), blockStart.unite(),
                            blockQty, blockStart.price(), blockStart.date(), blockEnd, false));
                    blockStart = day;
                    blockEnd = day.date();
                    blockQty = day.qty();
                }
            }
            if (blockStart != null) {
                result.add(buildLine(code, blockStart.designation(), blockStart.unite(),
                        blockQty, blockStart.price(), blockStart.date(), blockEnd, false));
            }
        }

        // 2. Forfaits (DEC-02 Cas A vs Cas B2)
        if (!forfaitInPeriodByCode.isEmpty()) {
            List<Rj> allValidUpToFin = rjRepo.findByProjetIdAndStatutOrderByDateRapportAsc(projet.getId(), StatutRj.VALIDE)
                    .stream().filter(r -> !r.getDateRapport().isAfter(fin)).toList();

            List<Attachement> priorEmis = attRepo.findByProjetIdAndStatutIn(projet.getId(), List.of(StatutAttachement.EMIS))
                    .stream().filter(a -> a.getPeriodeFin().isBefore(debut)).toList();

            for (Map.Entry<String, List<ForfaitEntry>> entry : forfaitInPeriodByCode.entrySet()) {
                String code = entry.getKey();
                List<ForfaitEntry> entries = entry.getValue();
                ForfaitEntry latestInPeriod = entries.get(entries.size() - 1);
                DevisService dsLatest = latestInPeriod.service();
                LocalDate dStart = entries.get(0).date();
                LocalDate dEnd = latestInPeriod.date();

                ForfaitMode mode = dsLatest.getForfaitMode() != null ? dsLatest.getForfaitMode() : ForfaitMode.ACHEVEMENT_100;
                if (mode == ForfaitMode.ACHEVEMENT_100) {
                    // Cas A: 100% on completion
                    BigDecimal sumPeriod = entries.stream().map(ForfaitEntry::qty).reduce(BigDecimal.ZERO, BigDecimal::add);
                    if (sumPeriod.compareTo(BigDecimal.ZERO) > 0) {
                        result.add(buildLine(code, dsLatest.getDesignation(), dsLatest.getUnite(),
                                BigDecimal.ONE, dsLatest.getPrixUnitaire(), dStart, dEnd, true));
                    }
                } else {
                    // Cas B2: Cumulative percentage with automatic catch-up on active price
                    BigDecimal cumPct = BigDecimal.ZERO;
                    for (Rj r : allValidUpToFin) {
                        for (RjPhase rp : r.getRjPhases()) {
                            for (RjServiceLigne l : rp.getServiceLignes()) {
                                if (l.getDevisService().getCode().equals(code)) {
                                    cumPct = cumPct.add(l.getQuantite());
                                }
                            }
                        }
                    }
                    BigDecimal activePrice = projetService.getActiveDevisForDate(projet.getId(), fin).getServices().stream()
                            .filter(s -> s.getCode().equals(code))
                            .map(DevisService::getPrixUnitaire)
                            .findFirst()
                            .orElse(dsLatest.getPrixUnitaire());

                    BigDecimal alreadyBilled = priorEmis.stream()
                            .flatMap(a -> a.getLignes().stream())
                            .filter(l -> l.getCodeService().equals(code))
                            .map(AttachementService::getMontant)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    BigDecimal periodQty = entries.stream().map(ForfaitEntry::qty).reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal amount = cumPct.multiply(activePrice).subtract(alreadyBilled).setScale(2, RoundingMode.HALF_UP);
                    if (amount.compareTo(BigDecimal.ZERO) != 0) {
                        AttachementService line = new AttachementService();
                        line.setCodeService(code);
                        line.setDesignation(dsLatest.getDesignation() + " (Cumul " + cumPct.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP) + "%)");
                        line.setUnite(dsLatest.getUnite());
                        line.setQuantite(periodQty);
                        line.setPrixUnitaire(activePrice);
                        line.setMontant(amount);
                        line.setDateDebut(dStart);
                        line.setDateFin(dEnd);
                        line.setForfait(true);
                        result.add(line);
                    }
                }
            }
        }

        return result;
    }

    private AttachementService buildLine(String code, String designation, String unite,
                                         BigDecimal qty, BigDecimal pu, LocalDate dStart, LocalDate dEnd, boolean forfait) {
        AttachementService line = new AttachementService();
        line.setCodeService(code);
        line.setDesignation(designation);
        line.setUnite(unite);
        line.setQuantite(qty);
        line.setPrixUnitaire(pu);
        line.setMontant(qty.multiply(pu).setScale(2, RoundingMode.HALF_UP));
        line.setDateDebut(dStart);
        line.setDateFin(dEnd);
        line.setForfait(forfait);
        return line;
    }

    private record DailyEntry(LocalDate date, String designation, String unite, BigDecimal price, BigDecimal qty) {}
    private record ForfaitEntry(LocalDate date, DevisService service, BigDecimal qty) {}
}
