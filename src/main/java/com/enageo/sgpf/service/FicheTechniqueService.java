package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.FicheTechnique;
import com.enageo.sgpf.domain.entity.Projet;
import com.enageo.sgpf.domain.entity.Rj;
import com.enageo.sgpf.domain.enums.StatutFicheTechnique;
import com.enageo.sgpf.domain.enums.StatutProjet;
import com.enageo.sgpf.domain.enums.StatutRj;
import com.enageo.sgpf.domain.enums.TypeFicheTechnique;
import com.enageo.sgpf.dto.LithologieCorrelationDto;
import com.enageo.sgpf.repository.FicheTechniqueRepository;
import com.enageo.sgpf.repository.ProjetRepository;
import com.enageo.sgpf.repository.RjRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class FicheTechniqueService {

    private final FicheTechniqueRepository ficheRepo;
    private final ProjetRepository projetRepo;
    private final RjRepository rjRepo;
    private final LithologieCorrelationService correlationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public FicheTechniqueService(
            FicheTechniqueRepository ficheRepo,
            ProjetRepository projetRepo,
            RjRepository rjRepo,
            LithologieCorrelationService correlationService,
            AuditService auditService,
            ObjectMapper objectMapper) {
        this.ficheRepo = ficheRepo;
        this.projetRepo = projetRepo;
        this.rjRepo = rjRepo;
        this.correlationService = correlationService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public FicheTechnique generateInitiale(Long projetId) {
        Projet projet = projetRepo.findById(projetId)
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable: " + projetId));

        LithologieCorrelationDto correlation = correlationService.buildCorrelation(projetId, false, 250, null);
        String refIds = correlation.getColumns().stream()
                .map(c -> String.valueOf(c.puitsId()))
                .collect(Collectors.joining(","));

        FicheTechnique fiche = ficheRepo.findFirstByProjetIdAndTypeOrderByDateGenerationDesc(projetId, TypeFicheTechnique.INITIALE)
                .orElseGet(FicheTechnique::new);
        if (fiche.getStatut() == StatutFicheTechnique.VALIDEE && fiche.getId() != null) {
            throw new IllegalStateException("La fiche technique initiale est déjà validée et figée.");
        }

        fiche.setProjet(projet);
        fiche.setType(TypeFicheTechnique.INITIALE);
        fiche.setStatut(StatutFicheTechnique.BROUILLON);
        fiche.setPuitsReferenceIdsCsv(refIds);
        fiche.setDureeMoyennePrevueJours(correlation.getAverageProductionDays());
        fiche.setDateGeneration(LocalDateTime.now());
        fiche.setSnapshotJson(toJsonQuiet(correlation));

        FicheTechnique saved = ficheRepo.save(fiche);
        auditService.log("GENERER_FICHE_INITIALE", "FicheTechnique", saved.getId(), projetId,
                "Génération prévisionnelle depuis " + correlation.getColumns().size() + " puits proches", null);
        return saved;
    }

    @Transactional
    public FicheTechnique generateFinale(Long projetId) {
        Projet projet = projetRepo.findById(projetId)
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable: " + projetId));
        if (projet.getStatut() != StatutProjet.TERMINE && projet.getStatut() != StatutProjet.ARRETE_ANNULE) {
            throw new IllegalStateException("La fiche finale MLSE-113 nécessite un projet clôturé (Terminé ou Arrêté/Annulé).");
        }

        List<Rj> validRjs = rjRepo.findByProjetIdAndStatutOrderByDateRapportAsc(projetId, StatutRj.VALIDE);
        BigDecimal maxDepth = validRjs.stream()
                .flatMap(r -> r.getLithologies().stream())
                .map(l -> l.getProfondeurA())
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("modele", "MLSE-113");
        summary.put("projet", projet.getNom());
        summary.put("puits", projet.getPuits().getNom());
        summary.put("profondeurCible", projet.getPuits().getProfondeurCible());
        summary.put("profondeurFinaleRealisee", maxDepth);
        summary.put("nombreRjsValides", validRjs.size());
        summary.put("statutFinal", projet.getStatut().getLabel());

        FicheTechnique fiche = new FicheTechnique();
        fiche.setProjet(projet);
        fiche.setType(TypeFicheTechnique.FINALE);
        fiche.setStatut(StatutFicheTechnique.BROUILLON);
        fiche.setDureeMoyennePrevueJours(BigDecimal.valueOf(validRjs.size()));
        fiche.setDateGeneration(LocalDateTime.now());
        fiche.setSnapshotJson(toJsonQuiet(summary));

        FicheTechnique saved = ficheRepo.save(fiche);
        auditService.log("GENERER_FICHE_FINALE", "FicheTechnique", saved.getId(), projetId, "Génération MLSE-113 finale", null);
        return saved;
    }

    @Transactional
    public FicheTechnique valider(Long ficheId) {
        FicheTechnique fiche = ficheRepo.findById(ficheId)
                .orElseThrow(() -> new IllegalArgumentException("Fiche technique introuvable: " + ficheId));
        fiche.setStatut(StatutFicheTechnique.VALIDEE);
        fiche.setDateValidation(LocalDateTime.now());
        FicheTechnique saved = ficheRepo.save(fiche);
        auditService.log("VALIDER_FICHE_TECHNIQUE", "FicheTechnique", saved.getId(), fiche.getProjet().getId(),
                "Validation fiche " + fiche.getType().name(), null);
        return saved;
    }

    @Transactional
    public void markFinaleObsoleteIfPresent(Long projetId) {
        ficheRepo.findFirstByProjetIdAndTypeOrderByDateGenerationDesc(projetId, TypeFicheTechnique.FINALE)
                .ifPresent(f -> {
                    if (f.getStatut() != StatutFicheTechnique.OBSOLETE) {
                        f.setStatut(StatutFicheTechnique.OBSOLETE);
                        ficheRepo.save(f);
                    }
                });
    }

    private String toJsonQuiet(Object obj) {
        try {
            String raw = objectMapper.writeValueAsString(obj);
            return raw.length() > 3900 ? raw.substring(0, 3900) : raw;
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}
