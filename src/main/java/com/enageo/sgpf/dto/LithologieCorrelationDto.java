package com.enageo.sgpf.dto;

import java.math.BigDecimal;
import java.util.List;

public class LithologieCorrelationDto {

    public record WellColumn(
            Long puitsId,
            String nomPuits,
            String bassin,
            Double distanceKm,
            Integer dureeProductionJours,
            boolean isActual,
            List<LithologieStage> stages
    ) {}

    public record LithologieStage(
            BigDecimal profondeurDe,
            BigDecimal profondeurA,
            String nomEtage,
            String natureRoche,
            String natureLabel,
            String colorHex,
            String commentaire
    ) {}

    public record CorrelationArc(
            int fromColumnIndex,
            int fromStageIndex,
            int toColumnIndex,
            int toStageIndex,
            String natureRoche,
            String colorHex,
            BigDecimal fromTop,
            BigDecimal fromBottom,
            BigDecimal toTop,
            BigDecimal toBottom
    ) {}

    private List<WellColumn> columns;
    private List<CorrelationArc> arcs;
    private BigDecimal maxDepth;
    private BigDecimal averageProductionDays;
    private int proximityThresholdMeters;
    private Double maxRadiusKm;
    private String summaryNote;

    public List<WellColumn> getColumns() { return columns; }
    public void setColumns(List<WellColumn> columns) { this.columns = columns; }
    public List<CorrelationArc> getArcs() { return arcs; }
    public void setArcs(List<CorrelationArc> arcs) { this.arcs = arcs; }
    public BigDecimal getMaxDepth() { return maxDepth; }
    public void setMaxDepth(BigDecimal maxDepth) { this.maxDepth = maxDepth; }
    public BigDecimal getAverageProductionDays() { return averageProductionDays; }
    public void setAverageProductionDays(BigDecimal averageProductionDays) { this.averageProductionDays = averageProductionDays; }
    public int getProximityThresholdMeters() { return proximityThresholdMeters; }
    public void setProximityThresholdMeters(int proximityThresholdMeters) { this.proximityThresholdMeters = proximityThresholdMeters; }
    public Double getMaxRadiusKm() { return maxRadiusKm; }
    public void setMaxRadiusKm(Double maxRadiusKm) { this.maxRadiusKm = maxRadiusKm; }
    public String getSummaryNote() { return summaryNote; }
    public void setSummaryNote(String summaryNote) { this.summaryNote = summaryNote; }
}
