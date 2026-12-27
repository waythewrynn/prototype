package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.Projet;
import com.enageo.sgpf.domain.entity.PuitsLithologieReference;
import com.enageo.sgpf.domain.entity.Rj;
import com.enageo.sgpf.domain.entity.RjLithologie;
import com.enageo.sgpf.domain.enums.NatureRoche;
import com.enageo.sgpf.dto.LithologieCorrelationDto;
import com.enageo.sgpf.dto.LithologieCorrelationDto.CorrelationArc;
import com.enageo.sgpf.dto.LithologieCorrelationDto.LithologieStage;
import com.enageo.sgpf.dto.LithologieCorrelationDto.WellColumn;
import com.enageo.sgpf.repository.ProjetRepository;
import com.enageo.sgpf.repository.RjRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class LithologieCorrelationService {

    private final ProjetRepository projetRepo;
    private final PuitsService puitsService;
    private final RjRepository rjRepo;

    public LithologieCorrelationService(ProjetRepository projetRepo, PuitsService puitsService, RjRepository rjRepo) {
        this.projetRepo = projetRepo;
        this.puitsService = puitsService;
        this.rjRepo = rjRepo;
    }

    public LithologieCorrelationDto buildCorrelation(
            Long projetId,
            boolean includeActualWell,
            int proximityThresholdMeters,
            List<LithologieStage> extraDraftStages) {
        return buildCorrelation(projetId, includeActualWell, proximityThresholdMeters, extraDraftStages, null, null, 50.0);
    }

    public LithologieCorrelationDto buildCorrelation(
            Long projetId,
            boolean includeActualWell,
            int proximityThresholdMeters,
            List<LithologieStage> extraDraftStages,
            Long excludeRjId,
            LocalDate previewRjDate) {
        return buildCorrelation(projetId, includeActualWell, proximityThresholdMeters, extraDraftStages, excludeRjId, previewRjDate, 50.0);
    }

    public LithologieCorrelationDto buildCorrelation(
            Long projetId,
            boolean includeActualWell,
            int proximityThresholdMeters,
            List<LithologieStage> extraDraftStages,
            Long excludeRjId,
            LocalDate previewRjDate,
            Double maxRadiusKm) {

        Projet projet = projetRepo.findById(projetId)
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable: " + projetId));

        Double effectiveRadius = (maxRadiusKm != null && maxRadiusKm > 0) ? maxRadiusKm : 50.0;
        // Sorted ascending by Haversine distanceKm (closest first), capped by radius limiter & max 3 wells
        List<PuitsService.NearestWell> nearest = puitsService.findNearestCompletedWells(projet.getPuits(), 3, effectiveRadius);
        List<WellColumn> columns = new ArrayList<>();

        BigDecimal maxDepth = projet.getPuits().getProfondeurCible() != null
                ? projet.getPuits().getProfondeurCible()
                : BigDecimal.valueOf(1000);

        // 1. Place Current Actual Well FIRST (leftmost) so closest well sits immediately to its right
        if (includeActualWell) {
            List<LithologieStage> rawActual = new ArrayList<>();
            List<Rj> rjs = rjRepo.findByProjetIdOrderByDateRapportAsc(projetId);
            for (Rj rj : rjs) {
                if (excludeRjId != null && excludeRjId.equals(rj.getId())) {
                    continue;
                }
                if (previewRjDate != null && (rj.getDateRapport().equals(previewRjDate)
                        || (excludeRjId == null && rj.getDateRapport().isAfter(previewRjDate)))) {
                    continue;
                }
                for (RjLithologie l : rj.getLithologies()) {
                    if (!isValidStage(l.getProfondeurDe(), l.getProfondeurA(), l.getNatureRoche() != null ? l.getNatureRoche().name() : null)) {
                        continue;
                    }
                    rawActual.add(new LithologieStage(
                            l.getProfondeurDe(),
                            l.getProfondeurA(),
                            l.getNomEtage(),
                            l.getNatureRoche().name(),
                            l.getNatureRoche().getLabel(),
                            l.getNatureRoche().getColorHex(),
                            l.getCommentaire()
                    ));
                }
            }
            if (extraDraftStages != null) {
                for (LithologieStage draftStage : extraDraftStages) {
                    if (draftStage == null || !isValidStage(draftStage.profondeurDe(), draftStage.profondeurA(), draftStage.natureRoche())) {
                        continue;
                    }
                    boolean duplicate = rawActual.stream().anyMatch(s ->
                            s.profondeurDe().compareTo(draftStage.profondeurDe()) == 0
                            && s.profondeurA().compareTo(draftStage.profondeurA()) == 0
                            && s.natureRoche().equals(draftStage.natureRoche()));
                    if (!duplicate) {
                        rawActual.add(draftStage);
                    }
                }
            }
            rawActual.sort(Comparator.comparing(LithologieStage::profondeurDe)
                    .thenComparing(LithologieStage::profondeurA));
            List<LithologieStage> actualStages = mergeContiguousSameNature(rawActual);

            for (LithologieStage st : actualStages) {
                if (st.profondeurA().compareTo(maxDepth) > 0) {
                    maxDepth = st.profondeurA();
                }
            }

            columns.add(new WellColumn(
                    projet.getPuits().getId(),
                    projet.getPuits().getNom() + " (Réel)",
                    projet.getPuits().getBassin(),
                    0.0,
                    rjs.size(),
                    true,
                    actualStages
            ));
        }

        // 2. Append 3 nearest reference wells in ascending distance order (closest immediately to the right of actual)
        BigDecimal sumDays = BigDecimal.ZERO;
        int countWithDays = 0;

        for (PuitsService.NearestWell nw : nearest) {
            List<LithologieStage> rawStages = nw.puits().getLithologiesReference().stream()
                    .sorted(Comparator.comparing(PuitsLithologieReference::getProfondeurDe))
                    .map(l -> new LithologieStage(
                            l.getProfondeurDe(),
                            l.getProfondeurA(),
                            l.getNomEtage(),
                            l.getNatureRoche().name(),
                            l.getNatureRoche().getLabel(),
                            l.getNatureRoche().getColorHex(),
                            l.getCommentaire()))
                    .toList();

            List<LithologieStage> stages = mergeContiguousSameNature(rawStages);

            for (LithologieStage st : stages) {
                if (st.profondeurA().compareTo(maxDepth) > 0) {
                    maxDepth = st.profondeurA();
                }
            }
            if (nw.puits().getDureeProductionJours() != null) {
                sumDays = sumDays.add(BigDecimal.valueOf(nw.puits().getDureeProductionJours()));
                countWithDays++;
            }

            columns.add(new WellColumn(
                    nw.puits().getId(),
                    nw.puits().getNom(),
                    nw.puits().getBassin(),
                    nw.distanceKm(),
                    nw.puits().getDureeProductionJours(),
                    false,
                    stages
            ));
        }

        List<CorrelationArc> arcs = computeCorrelationArcs(columns, proximityThresholdMeters);

        LithologieCorrelationDto dto = new LithologieCorrelationDto();
        dto.setColumns(columns);
        dto.setArcs(arcs);
        dto.setMaxDepth(maxDepth);
        dto.setProximityThresholdMeters(proximityThresholdMeters);
        dto.setMaxRadiusKm(effectiveRadius);
        dto.setAverageProductionDays(countWithDays > 0
                ? sumDays.divide(BigDecimal.valueOf(countWithDays), 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        dto.setSummaryNote(nearest.size() + " puits comparable(s) dans un rayon de "
                + Math.round(effectiveRadius) + " km (max 3, triés par proximité — DEC-05).");
        return dto;
    }

    private boolean isValidStage(BigDecimal de, BigDecimal a, String natureRoche) {
        return de != null && a != null && a.compareTo(de) > 0 && natureRoche != null;
    }

    /**
     * Merges adjacent or overlapping lithological intervals that share the same NatureRoche
     * (next.profondeurDe <= current.profondeurA) so there is no artificial seam or duplicate arc while previewing RJs.
     */
    private List<LithologieStage> mergeContiguousSameNature(List<LithologieStage> sortedStages) {
        if (sortedStages == null || sortedStages.isEmpty()) {
            return List.of();
        }
        List<LithologieStage> merged = new ArrayList<>();
        LithologieStage current = sortedStages.get(0);

        for (int i = 1; i < sortedStages.size(); i++) {
            LithologieStage next = sortedStages.get(i);
            boolean sameNature = current.natureRoche().equals(next.natureRoche());
            boolean contiguousOrOverlapping = next.profondeurDe().compareTo(current.profondeurA()) <= 0;

            if (sameNature && contiguousOrOverlapping) {
                String combinedStage = combineText(current.nomEtage(), next.nomEtage(), " / ");
                String combinedComment = combineText(current.commentaire(), next.commentaire(), " · ");
                BigDecimal mergedEnd = current.profondeurA().max(next.profondeurA());
                current = new LithologieStage(
                        current.profondeurDe(),
                        mergedEnd,
                        combinedStage,
                        current.natureRoche(),
                        current.natureLabel(),
                        current.colorHex(),
                        combinedComment
                );
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    private String combineText(String a, String b, String sep) {
        String s1 = a != null ? a.trim() : "";
        String s2 = b != null ? b.trim() : "";
        if (s1.isEmpty()) return s2;
        if (s2.isEmpty() || s1.equalsIgnoreCase(s2)) return s1;
        return s1 + sep + s2;
    }

    private List<CorrelationArc> computeCorrelationArcs(List<WellColumn> columns, int thresholdMeters) {
        List<CorrelationArc> arcs = new ArrayList<>();
        BigDecimal threshold = BigDecimal.valueOf(thresholdMeters);

        for (int colIdx = 0; colIdx < columns.size() - 1; colIdx++) {
            WellColumn left = columns.get(colIdx);
            WellColumn right = columns.get(colIdx + 1);

            // Keep at most one best arc per target stage in `right` so crossing/duplicate arcs never stack
            Map<Integer, Integer> bestLeftForRight = new LinkedHashMap<>();
            Map<Integer, BigDecimal> bestDiffForRight = new LinkedHashMap<>();

            for (int i = 0; i < left.stages().size(); i++) {
                LithologieStage sLeft = left.stages().get(i);
                int bestMatchIdx = -1;
                BigDecimal bestDiff = null;

                for (int j = 0; j < right.stages().size(); j++) {
                    LithologieStage sRight = right.stages().get(j);
                    if (!sLeft.natureRoche().equals(sRight.natureRoche())) {
                        continue;
                    }
                    BigDecimal startDiff = sLeft.profondeurDe().subtract(sRight.profondeurDe()).abs();
                    boolean overlaps = sLeft.profondeurDe().compareTo(sRight.profondeurA()) <= 0
                            && sRight.profondeurDe().compareTo(sLeft.profondeurA()) <= 0;

                    if (overlaps || startDiff.compareTo(threshold) <= 0) {
                        if (bestDiff == null || startDiff.compareTo(bestDiff) < 0) {
                            bestDiff = startDiff;
                            bestMatchIdx = j;
                        }
                    }
                }

                if (bestMatchIdx >= 0) {
                    BigDecimal existingBestDiff = bestDiffForRight.get(bestMatchIdx);
                    if (existingBestDiff == null || bestDiff.compareTo(existingBestDiff) < 0) {
                        bestDiffForRight.put(bestMatchIdx, bestDiff);
                        bestLeftForRight.put(bestMatchIdx, i);
                    }
                }
            }

            List<Map.Entry<Integer, Integer>> orderedMatches = new ArrayList<>(bestLeftForRight.entrySet());
            orderedMatches.sort(Comparator.comparingInt(Map.Entry::getValue));
            for (Map.Entry<Integer, Integer> entry : orderedMatches) {
                int rightIdx = entry.getKey();
                int leftIdx = entry.getValue();
                LithologieStage sLeft = left.stages().get(leftIdx);
                LithologieStage matched = right.stages().get(rightIdx);
                arcs.add(new CorrelationArc(
                        colIdx, leftIdx, colIdx + 1, rightIdx,
                        sLeft.natureRoche(),
                        sLeft.colorHex(),
                        sLeft.profondeurDe(),
                        sLeft.profondeurA(),
                        matched.profondeurDe(),
                        matched.profondeurA()
                ));
            }
        }
        return arcs;
    }

    public LithologieStage buildStageDto(BigDecimal de, BigDecimal a, String etage, String natureCode, String commentaire) {
        NatureRoche nr = NatureRoche.valueOf(natureCode);
        return new LithologieStage(de, a, etage, nr.name(), nr.getLabel(), nr.getColorHex(), commentaire);
    }
}
