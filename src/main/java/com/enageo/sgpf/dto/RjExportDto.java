package com.enageo.sgpf.dto;

import com.enageo.sgpf.domain.enums.ClotureType;
import com.enageo.sgpf.domain.enums.StatutRj;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record RjExportDto(
        Long rjId,
        String exportType, // INTERNE or CLIENT
        boolean includeNpt,
        boolean includePrices,
        String projetNom,
        String puitsNom,
        String contratRef,
        String clientNom,
        String programmeLibelle,
        LocalDate dateRapport,
        int numeroJour,
        String appareilNom,
        StatutRj statut,
        ClotureType clotureType,
        String motifCloture,
        String auteur,
        String validateur,
        LocalDateTime dateValidation,
        String remarques,
        List<PhaseExport> phases,
        List<OperationExport> operations,
        List<LithologieExport> lithologies,
        List<NptExport> npts,
        BigDecimal totalNptHeures,
        List<ImprevuExport> imprevus,
        int totalJoursImprevusDeductibles
) {
    public record PhaseExport(String phaseLibelle, boolean termineeCeJour, List<ServiceLigneExport> services) {}
    public record ServiceLigneExport(String code, String designation, String unite, BigDecimal quantite, BigDecimal prixUnitaire, BigDecimal montant) {}
    public record OperationExport(String typeLibelle, String nomOperation, Map<String, String> parametres, String commentaire) {}
    public record LithologieExport(BigDecimal de, BigDecimal a, String etage, String nature, String commentaire) {}
    public record NptExport(String causePath, String entite, BigDecimal dureeHeures, String commentaire) {}
    public record ImprevuExport(String typeImprevu, BigDecimal dureeHeures, int joursImpactDelai, String responsable, boolean affecteDateFin, String commentaire) {}
}
