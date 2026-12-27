package com.enageo.sgpf.service;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.*;
import com.enageo.sgpf.dto.RjExportDto;
import com.enageo.sgpf.dto.RjFormDto;
import com.enageo.sgpf.repository.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class RjService {

    private final RjRepository rjRepo;
    private final ProjetRepository projetRepo;
    private final ProjetPhaseRepository phaseRepo;
    private final DevisServiceRepository devisServiceRepo;
    private final AppareilRepository appareilRepo;
    private final AffectationAppareilRepository affectationRepo;
    private final TypeOperationRepository typeOpRepo;
    private final CauseNptRepository causeNptRepo;
    private final EntiteResponsableRepository entiteRepo;
    private final AttachementRepository attachementRepo;
    private final FicheTechniqueRepository ficheRepo;
    private final ProjetService projetService;
    private final FicheTechniqueService ficheService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final RoleContext roleContext;

    public RjService(
            RjRepository rjRepo,
            ProjetRepository projetRepo,
            ProjetPhaseRepository phaseRepo,
            DevisServiceRepository devisServiceRepo,
            AppareilRepository appareilRepo,
            AffectationAppareilRepository affectationRepo,
            TypeOperationRepository typeOpRepo,
            CauseNptRepository causeNptRepo,
            EntiteResponsableRepository entiteRepo,
            AttachementRepository attachementRepo,
            FicheTechniqueRepository ficheRepo,
            ProjetService projetService,
            FicheTechniqueService ficheService,
            AuditService auditService,
            ObjectMapper objectMapper,
            RoleContext roleContext) {
        this.rjRepo = rjRepo;
        this.projetRepo = projetRepo;
        this.phaseRepo = phaseRepo;
        this.devisServiceRepo = devisServiceRepo;
        this.appareilRepo = appareilRepo;
        this.affectationRepo = affectationRepo;
        this.typeOpRepo = typeOpRepo;
        this.causeNptRepo = causeNptRepo;
        this.entiteRepo = entiteRepo;
        this.attachementRepo = attachementRepo;
        this.ficheRepo = ficheRepo;
        this.projetService = projetService;
        this.ficheService = ficheService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.roleContext = roleContext;
    }

    @Transactional(readOnly = true)
    public Rj findById(Long id) {
        return rjRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("RJ introuvable: " + id));
    }

    @Transactional(readOnly = true)
    public List<Rj> findByProjetId(Long projetId) {
        return rjRepo.findByProjetIdOrderByDateRapportDesc(projetId);
    }

    @Transactional(readOnly = true)
    public BigDecimal getLastValidatedDepthBefore(Long projetId, LocalDate date) {
        return rjRepo.findByProjetIdAndStatutOrderByDateRapportAsc(projetId, StatutRj.VALIDE).stream()
                .filter(r -> r.getDateRapport().isBefore(date))
                .flatMap(r -> r.getLithologies().stream())
                .map(RjLithologie::getProfondeurA)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public BigDecimal getSuggestedStartDepthBefore(Long projetId, LocalDate date) {
        return rjRepo.findByProjetIdOrderByDateRapportAsc(projetId).stream()
                .filter(r -> r.getDateRapport().isBefore(date))
                .flatMap(r -> r.getLithologies().stream())
                .map(RjLithologie::getProfondeurA)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public boolean isRestrictedEditMode(Rj rj) {
        return rj.getStatut() == StatutRj.BROUILLON
                && rjRepo.existsByProjetIdAndDateRapportGreaterThanAndStatut(
                rj.getProjet().getId(), rj.getDateRapport(), StatutRj.VALIDE);
    }

    @Transactional(readOnly = true)
    public LocalDate getEffectiveOdsEndDate(Projet projet) {
        Ods ods = projet.getOds();
        if (ods == null) return LocalDate.now();
        int extraDays = rjRepo.findByProjetIdOrderByDateRapportAsc(projet.getId()).stream()
                .flatMap(r -> r.getImprevus().stream())
                .filter(RjImprevu::isAffecteDateFin)
                .mapToInt(RjImprevu::getJoursImpactDelai)
                .sum();
        return ods.getDateFin().plusDays(extraDays);
    }

    public void checkOdsWindow(Projet projet, LocalDate dateRapport) {
        Ods ods = projet.getOds();
        if (ods == null) {
            throw new IllegalStateException("Veuillez d'abord définir l'OSD du projet avant de créer un RJ.");
        }
        LocalDate effectiveEnd = getEffectiveOdsEndDate(projet);
        if (dateRapport.isBefore(ods.getDateDebut()) || dateRapport.isAfter(effectiveEnd)) {
            throw new IllegalArgumentException(
                    "Date RJ (" + dateRapport + ") hors fenêtre ODS autorisée [" + ods.getDateDebut() + " → " + effectiveEnd + "].");
        }
    }

    @Transactional
    public Rj saveDraft(RjFormDto form) {
        Projet projet = projetRepo.findById(form.getProjetId())
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable."));

        if (form.getDateRapport() == null) {
            throw new IllegalArgumentException("La date du RJ est obligatoire.");
        }

        Rj rj;
        boolean restricted = false;
        if (form.getId() != null) {
            rj = findById(form.getId());
            if (rj.getStatut() == StatutRj.VALIDE) {
                throw new IllegalStateException("Un RJ validé ne peut pas être modifié sans déverrouillage.");
            }
            restricted = isRestrictedEditMode(rj);
        } else {
            if (projet.getStatut() == StatutProjet.TERMINE || projet.getStatut() == StatutProjet.ARRETE_ANNULE) {
                throw new IllegalStateException("Le projet est déjà clôturé.");
            }
            checkOdsWindow(projet, form.getDateRapport());
            if (rjRepo.findByProjetIdAndDateRapport(projet.getId(), form.getDateRapport()).isPresent()) {
                throw new IllegalArgumentException("Un RJ existe déjà pour la date du " + form.getDateRapport() + ".");
            }
            rj = new Rj();
            rj.setProjet(projet);
            rj.setDateRapport(form.getDateRapport());
            int nextDay = rjRepo.findByProjetIdOrderByDateRapportAsc(projet.getId()).size() + 1;
            rj.setNumeroJour(nextDay);
            rj.setStatut(StatutRj.BROUILLON);
        }

        String actor = "chef.chantier";
        try {
            if (roleContext != null && roleContext.getActiveUsername() != null) {
                actor = roleContext.getActiveUsername();
            }
        } catch (Exception ignored) {}
        if (rj.getAuteur() == null) rj.setAuteur(actor);

        if (form.getAppareilId() != null) {
            rj.setAppareil(appareilRepo.findById(form.getAppareilId()).orElse(null));
        } else if (rj.getAppareil() == null) {
            // Auto-resolve assigned rig on dateRapport
            affectationRepo.findByProjetIdOrderByDateDebutAsc(projet.getId()).stream()
                    .filter(a -> !rj.getDateRapport().isBefore(a.getDateDebut()) && !rj.getDateRapport().isAfter(a.getDateFin()))
                    .findFirst()
                    .ifPresent(a -> rj.setAppareil(a.getAppareil()));
        }

        Devis activeDevis = projetService.getActiveDevisForDate(projet.getId(), rj.getDateRapport());
        rj.setDevis(activeDevis);
        rj.setRemarques(form.getRemarques());

        if (!restricted) {
            ClotureType ct = ClotureType.valueOf(form.getClotureType() != null ? form.getClotureType() : "AUCUNE");
            rj.setClotureType(ct);
            rj.setMotifCloture(form.getMotifCloture());
        }

        // Rebuild parallel phases & services
        rj.getRjPhases().clear();
        if (form.getPhases() != null) {
            int order = 1;
            for (RjFormDto.PhaseEntry pe : form.getPhases()) {
                if (pe.getProjetPhaseId() == null) continue;
                ProjetPhase pp = phaseRepo.findById(pe.getProjetPhaseId())
                        .orElseThrow(() -> new IllegalArgumentException("Phase projet introuvable."));
                RjPhase rp = new RjPhase();
                rp.setRj(rj);
                rp.setProjetPhase(pp);
                rp.setOrdre(order++);
                rp.setPhaseTermineeCeJour(pe.isPhaseTermineeCeJour());

                if (pe.getServices() != null) {
                    for (RjFormDto.ServiceEntry se : pe.getServices()) {
                        if (se.getDevisServiceId() == null) continue;
                        BigDecimal qty = parseDecimal(se.getQuantite(), BigDecimal.ZERO);
                        if (qty.compareTo(BigDecimal.ZERO) <= 0) continue;
                        DevisService ds = devisServiceRepo.findById(se.getDevisServiceId())
                                .orElseThrow(() -> new IllegalArgumentException("Service devis introuvable."));
                        if (!ds.getDevis().getId().equals(activeDevis.getId())) {
                            final String code = ds.getCode();
                            ds = devisServiceRepo.findByDevisIdAndCode(activeDevis.getId(), code)
                                    .orElseThrow(() -> new IllegalArgumentException("Service " + code + " absent du devis actif."));
                        }
                        RjServiceLigne line = new RjServiceLigne();
                        line.setRjPhase(rp);
                        line.setDevisService(ds);
                        line.setQuantite(qty);
                        rp.getServiceLignes().add(line);
                    }
                }
                rj.getRjPhases().add(rp);
            }
        }

        // Rebuild non-billable operations
        rj.getOperations().clear();
        if (form.getOperations() != null) {
            for (RjFormDto.OperationEntry oe : form.getOperations()) {
                if (oe.getTypeOperationId() == null) continue;
                TypeOperation to = typeOpRepo.findById(oe.getTypeOperationId())
                        .orElseThrow(() -> new IllegalArgumentException("Type opération introuvable."));
                RjOperation op = new RjOperation();
                op.setRj(rj);
                op.setTypeOperation(to);
                op.setNomOperation(oe.getNomOperation() != null && !oe.getNomOperation().isBlank()
                        ? oe.getNomOperation().trim() : to.getLibelle());
                op.setParametresJson(oe.getParametresJson() != null ? oe.getParametresJson() : "{}");
                op.setCommentaire(oe.getCommentaire());
                rj.getOperations().add(op);
            }
        }

        // Rebuild lithology
        BigDecimal previousFinalDepth = rj.getLithologies().stream()
                .map(RjLithologie::getProfondeurA).max(BigDecimal::compareTo).orElse(null);

        rj.getLithologies().clear();
        if (form.getLithologies() != null) {
            for (RjFormDto.LithologieEntry le : form.getLithologies()) {
                if (le.getProfondeurDe() == null || le.getProfondeurDe().isBlank()
                        || le.getProfondeurA() == null || le.getProfondeurA().isBlank()) {
                    continue;
                }
                BigDecimal de = parseDecimal(le.getProfondeurDe(), BigDecimal.ZERO);
                BigDecimal a = parseDecimal(le.getProfondeurA(), BigDecimal.ZERO);
                if (de.compareTo(BigDecimal.ZERO) < 0 || a.compareTo(de) <= 0) {
                    throw new IllegalArgumentException(
                            "Profondeur lithologique invalide : la fin (" + a + " m) doit être strictement supérieure au début (" + de + " m).");
                }
                RjLithologie litho = new RjLithologie();
                litho.setRj(rj);
                litho.setProfondeurDe(de);
                litho.setProfondeurA(a);
                litho.setNomEtage(le.getNomEtage() != null && !le.getNomEtage().isBlank() ? le.getNomEtage().trim() : "Étage");
                litho.setNatureRoche(NatureRoche.valueOf(le.getNatureRoche() != null ? le.getNatureRoche() : "ROCHE"));
                litho.setCommentaire(le.getCommentaire());
                rj.getLithologies().add(litho);
            }
        }

        if (restricted && previousFinalDepth != null && !rj.getLithologies().isEmpty()) {
            BigDecimal newFinalDepth = rj.getLithologies().stream()
                    .map(RjLithologie::getProfondeurA).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            if (newFinalDepth.compareTo(previousFinalDepth) != 0) {
                throw new IllegalStateException("HYP-03 : En correction restreinte, la profondeur finale du jour (" + previousFinalDepth + " m) doit rester inchangée.");
            }
        }

        // Rebuild NPT (internal only)
        rj.getNpts().clear();
        if (form.getNpts() != null) {
            for (RjFormDto.NptEntry ne : form.getNpts()) {
                if (ne.getCauseNptId() == null || ne.getEntiteResponsableId() == null) continue;
                BigDecimal hrs = parseDecimal(ne.getDureeHeures(), BigDecimal.ZERO);
                if (hrs.compareTo(BigDecimal.ZERO) <= 0) continue;
                CauseNpt cause = causeNptRepo.findById(ne.getCauseNptId())
                        .orElseThrow(() -> new IllegalArgumentException("Cause NPT introuvable."));
                EntiteResponsable ent = entiteRepo.findById(ne.getEntiteResponsableId())
                        .orElseThrow(() -> new IllegalArgumentException("Entité responsable introuvable."));
                RjNpt npt = new RjNpt();
                npt.setRj(rj);
                npt.setCauseNpt(cause);
                npt.setEntiteResponsable(ent);
                npt.setDureeHeures(hrs);
                npt.setCommentaire(ne.getCommentaire());
                rj.getNpts().add(npt);
            }
        }

        // Rebuild Imprévus (non-NPT, client visible)
        rj.getImprevus().clear();
        if (form.getImprevus() != null) {
            for (RjFormDto.ImprevuEntry ie : form.getImprevus()) {
                if (ie.getTypeImprevu() == null || ie.getTypeImprevu().isBlank()) continue;
                RjImprevu imp = new RjImprevu();
                imp.setRj(rj);
                imp.setTypeImprevu(ie.getTypeImprevu().trim());
                imp.setDureeHeures(parseDecimal(ie.getDureeHeures(), BigDecimal.ZERO));
                imp.setJoursImpactDelai(ie.getJoursImpactDelai() != null ? ie.getJoursImpactDelai() : 0);
                imp.setResponsable(ie.getResponsable());
                imp.setAffecteDateFin(ie.isAffecteDateFin());
                imp.setCommentaire(ie.getCommentaire());
                rj.getImprevus().add(imp);
            }
        }

        return rjRepo.save(rj);
    }

    @Transactional
    public Rj submit(Long rjId) {
        Rj rj = findById(rjId);
        if (rj.getStatut() == StatutRj.VALIDE) {
            throw new IllegalStateException("Ce RJ est déjà validé.");
        }
        validateIntegrityRules(rj);
        rj.setStatut(StatutRj.SOUMIS);
        Rj saved = rjRepo.save(rj);
        auditService.log("SOUMETTRE_RJ", "RJ", saved.getId(), saved.getProjet().getId(),
                "Soumission RJ du " + saved.getDateRapport(), null);
        return saved;
    }

    /**
     * Atomic validation by Super Intendant (or higher).
     * Returns optional non-blocking warning (e.g. HYP-14 A if Initial Fiche Technique not yet validated).
     */
    @Transactional
    public List<String> validate(Long rjId) {
        Rj rj = findById(rjId);
        if (rj.getStatut() == StatutRj.VALIDE) {
            throw new IllegalStateException("Ce RJ est déjà validé.");
        }
        Projet projet = rj.getProjet();
        checkOdsWindow(projet, rj.getDateRapport());
        validateIntegrityRules(rj);

        List<String> warnings = new ArrayList<>();
        // HYP-14 A: Non-blocking warning if Initial Fiche Technique is absent or not validated
        Optional<FicheTechnique> initFiche = ficheRepo.findFirstByProjetIdAndTypeOrderByDateGenerationDesc(
                projet.getId(), TypeFicheTechnique.INITIALE);
        if (initFiche.isEmpty() || initFiche.get().getStatut() != StatutFicheTechnique.VALIDEE) {
            warnings.add("HYP-14 : La Fiche Technique Initiale n'est pas encore validée (avertissement non bloquant).");
        }

        if (rj.getClotureType() == ClotureType.ARRETE_ANNULE
                && (rj.getMotifCloture() == null || rj.getMotifCloture().isBlank())) {
            throw new IllegalArgumentException("Un motif de clôture est obligatoire pour Arrêté / Annulé.");
        }

        String validator = "super.intendant";
        try {
            if (roleContext != null && roleContext.getActiveUsername() != null) {
                validator = roleContext.getActiveUsername();
            }
        } catch (Exception ignored) {}

        rj.setStatut(StatutRj.VALIDE);
        rj.setValidateur(validator);
        rj.setDateValidation(LocalDateTime.now());
        rjRepo.save(rj);

        // Mark covering non-emitted attachements as needing recalculation (HYP-02 A)
        flagUncoveredDraftAttachements(projet.getId(), rj.getDateRapport());

        recomputePhasesAndProjectStatus(projet.getId());

        auditService.log("VALIDER_RJ", "RJ", rj.getId(), projet.getId(),
                "Validation RJ du " + rj.getDateRapport(), null);
        return warnings;
    }

    @Transactional
    public Rj unlock(Long rjId, String motif) {
        if (motif == null || motif.isBlank()) {
            throw new IllegalArgumentException("Un motif obligatoire est requis pour déverrouiller un RJ.");
        }
        Rj rj = findById(rjId);
        if (rj.getStatut() != StatutRj.VALIDE) {
            throw new IllegalStateException("Seul un RJ validé peut être déverrouillé.");
        }
        Long projetId = rj.getProjet().getId();

        // HYP-01 B: Blocked if covered by EMIS attachement (must cancel attachement first)
        List<Attachement> covering = attachementRepo
                .findByProjetIdAndPeriodeDebutLessThanEqualAndPeriodeFinGreaterThanEqual(
                        projetId, rj.getDateRapport(), rj.getDateRapport());
        boolean hasEmis = covering.stream().anyMatch(a -> a.getStatut() == StatutAttachement.EMIS);
        if (hasEmis) {
            throw new IllegalStateException("HYP-01 : Un attachement Émis couvre cette date. Le Chef de Groupe doit d'abord annuler l'attachement Émis.");
        }

        // HYP-02 A: Downgrade BROUILLON / REVU attachements to BROUILLON (aRecalculer = true)
        for (Attachement att : covering) {
            if (att.getStatut() == StatutAttachement.BROUILLON || att.getStatut() == StatutAttachement.REVU) {
                att.setStatut(StatutAttachement.BROUILLON);
                att.setARecalculer(true);
                attachementRepo.save(att);
            }
        }

        boolean hadClosure = rj.getClotureType() != ClotureType.AUCUNE;
        rj.setStatut(StatutRj.BROUILLON);
        rj.setValidateur(null);
        rj.setDateValidation(null);
        rjRepo.save(rj);

        if (hadClosure) {
            ficheService.markFinaleObsoleteIfPresent(projetId);
        }
        recomputePhasesAndProjectStatus(projetId);

        auditService.log("DEVERROUILLER_RJ", "RJ", rj.getId(), projetId, motif.trim(),
                "{\"dateRapport\":\"" + rj.getDateRapport() + "\"}");
        return rj;
    }

    private void validateIntegrityRules(Rj rj) {
        // RG-05: Leaf-only NPT & sum <= 24h
        BigDecimal sumNpt = BigDecimal.ZERO;
        for (RjNpt npt : rj.getNpts()) {
            if (!npt.getCauseNpt().isLeaf()) {
                throw new IllegalArgumentException("RG-05 : La cause NPT '" + npt.getCauseNpt().getLibelle() + "' n'est pas une feuille.");
            }
            if (npt.getDureeHeures().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("RG-05 : La durée NPT doit être > 0.");
            }
            sumNpt = sumNpt.add(npt.getDureeHeures());
        }
        if (sumNpt.compareTo(BigDecimal.valueOf(24)) > 0) {
            throw new IllegalArgumentException("RG-05 : Le total NPT du jour (" + sumNpt + " h) dépasse 24 heures.");
        }

        // RG-02 + HYP-05 A: Lithology optional if empty (0m day), otherwise contiguous & anchored to prior depth
        List<RjLithologie> lithos = new ArrayList<>(rj.getLithologies());
        if (!lithos.isEmpty()) {
            lithos.sort(Comparator.comparing(RjLithologie::getProfondeurDe));
            BigDecimal lastValid = getLastValidatedDepthBefore(rj.getProjet().getId(), rj.getDateRapport());
            BigDecimal lastAny = getSuggestedStartDepthBefore(rj.getProjet().getId(), rj.getDateRapport());
            BigDecimal firstDe = lithos.get(0).getProfondeurDe();
            BigDecimal cursor;
            if (firstDe.compareTo(lastValid) == 0 || firstDe.compareTo(lastAny) == 0) {
                cursor = firstDe;
            } else {
                throw new IllegalArgumentException(
                        "RG-02 : Continuité géologique rompue : attendu " + lastAny + " m, saisi " + firstDe + " m.");
            }
            for (RjLithologie l : lithos) {
                if (l.getProfondeurA().compareTo(l.getProfondeurDe()) <= 0) {
                    throw new IllegalArgumentException("RG-02 : Profondeur À (" + l.getProfondeurA() + ") doit être > De (" + l.getProfondeurDe() + ").");
                }
                if (l.getProfondeurDe().compareTo(cursor) != 0) {
                    throw new IllegalArgumentException(
                            "RG-02 : Continuité géologique rompue : attendu " + cursor + " m, saisi " + l.getProfondeurDe() + " m.");
                }
                cursor = l.getProfondeurA();
            }
        }
    }

    private void flagUncoveredDraftAttachements(Long projetId, LocalDate dateRapport) {
        List<Attachement> covering = attachementRepo
                .findByProjetIdAndPeriodeDebutLessThanEqualAndPeriodeFinGreaterThanEqual(
                        projetId, dateRapport, dateRapport);
        for (Attachement att : covering) {
            if (att.getStatut() == StatutAttachement.BROUILLON || att.getStatut() == StatutAttachement.REVU) {
                att.setStatut(StatutAttachement.BROUILLON);
                att.setARecalculer(true);
                attachementRepo.save(att);
            }
        }
    }

    @Transactional
    public void recomputePhasesAndProjectStatus(Long projetId) {
        Projet projet = projetRepo.findById(projetId)
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable."));
        List<Rj> validRjs = rjRepo.findByProjetIdAndStatutOrderByDateRapportAsc(projetId, StatutRj.VALIDE);
        List<ProjetPhase> phases = phaseRepo.findByProjetIdOrderByOrdreAsc(projetId);

        if (validRjs.isEmpty()) {
            projet.setStatut(StatutProjet.PLANIFIE);
            projet.setMotifCloture(null);
            for (ProjetPhase p : phases) {
                p.setDateDebutReelle(null);
                p.setDateFinReelle(null);
                p.setStatut(StatutPhase.PLANIFIEE);
                phaseRepo.save(p);
            }
            projetRepo.save(projet);
            return;
        }

        Map<Long, LocalDate> minDateByPhase = new HashMap<>();
        Map<Long, LocalDate> maxDateByPhase = new HashMap<>();
        Set<Long> explicitlyEndedPhases = new HashSet<>();
        Rj closingRj = null;

        for (Rj r : validRjs) {
            for (RjPhase rp : r.getRjPhases()) {
                Long pid = rp.getProjetPhase().getId();
                minDateByPhase.merge(pid, r.getDateRapport(), (a, b) -> a.isBefore(b) ? a : b);
                maxDateByPhase.merge(pid, r.getDateRapport(), (a, b) -> a.isAfter(b) ? a : b);
                if (rp.isPhaseTermineeCeJour()) {
                    explicitlyEndedPhases.add(pid);
                }
            }
            if (r.getClotureType() != ClotureType.AUCUNE) {
                closingRj = r;
            }
        }

        int maxTouchedOrder = phases.stream()
                .filter(p -> minDateByPhase.containsKey(p.getId()))
                .mapToInt(ProjetPhase::getOrdre)
                .max().orElse(0);

        for (ProjetPhase p : phases) {
            LocalDate dMin = minDateByPhase.get(p.getId());
            LocalDate dMax = maxDateByPhase.get(p.getId());
            if (dMin != null) {
                p.setDateDebutReelle(dMin);
                if (explicitlyEndedPhases.contains(p.getId()) || p.getOrdre() < maxTouchedOrder || closingRj != null) {
                    p.setDateFinReelle(dMax);
                    p.setStatut(StatutPhase.TERMINEE);
                } else {
                    p.setDateFinReelle(null);
                    p.setStatut(StatutPhase.DEMARREE);
                }
            } else {
                p.setDateDebutReelle(null);
                p.setDateFinReelle(null);
                if (closingRj != null && closingRj.getClotureType() == ClotureType.ARRETE_ANNULE) {
                    p.setStatut(StatutPhase.ANNULEE);
                } else if (p.getOrdre() < maxTouchedOrder || closingRj != null) {
                    // HYP-09 A: Skipped intermediate phases marked NON_POINTEE
                    p.setStatut(StatutPhase.NON_POINTEE);
                } else {
                    p.setStatut(StatutPhase.PLANIFIEE);
                }
            }
            phaseRepo.save(p);
        }

        if (closingRj != null) {
            projet.setStatut(closingRj.getClotureType() == ClotureType.TERMINE
                    ? StatutProjet.TERMINE : StatutProjet.ARRETE_ANNULE);
            projet.setMotifCloture(closingRj.getMotifCloture());
        } else {
            projet.setStatut(StatutProjet.EN_COURS);
            projet.setMotifCloture(null);
        }
        projetRepo.save(projet);
    }

    @Transactional(readOnly = true)
    public RjExportDto buildExportDto(Long rjId, String exportType, boolean includePrices) {
        Rj rj = findById(rjId);
        boolean isClient = "CLIENT".equalsIgnoreCase(exportType);
        boolean showNpt = !isClient;

        List<RjExportDto.PhaseExport> phaseExports = new ArrayList<>();
        for (RjPhase rp : rj.getRjPhases()) {
            List<RjExportDto.ServiceLigneExport> srvExports = rp.getServiceLignes().stream()
                    .map(l -> {
                        BigDecimal pu = includePrices ? l.getDevisService().getPrixUnitaire() : null;
                        BigDecimal mnt = includePrices ? l.getQuantite().multiply(l.getDevisService().getPrixUnitaire()) : null;
                        return new RjExportDto.ServiceLigneExport(
                                l.getDevisService().getCode(),
                                l.getDevisService().getDesignation(),
                                l.getDevisService().getUnite(),
                                l.getQuantite(),
                                pu,
                                mnt
                        );
                    })
                    .toList();
            phaseExports.add(new RjExportDto.PhaseExport(
                    rp.getProjetPhase().getTypePhase().getLibelle(),
                    rp.isPhaseTermineeCeJour(),
                    srvExports
            ));
        }

        List<RjExportDto.OperationExport> opExports = rj.getOperations().stream()
                .map(op -> new RjExportDto.OperationExport(
                        op.getTypeOperation().getLibelle(),
                        op.getNomOperation(),
                        parseParamsMap(op.getParametresJson()),
                        op.getCommentaire()
                ))
                .toList();

        List<RjExportDto.LithologieExport> lithoExports = rj.getLithologies().stream()
                .map(l -> new RjExportDto.LithologieExport(
                        l.getProfondeurDe(),
                        l.getProfondeurA(),
                        l.getNomEtage(),
                        l.getNatureRoche().getLabel(),
                        l.getCommentaire()
                ))
                .toList();

        List<RjExportDto.NptExport> nptExports = showNpt
                ? rj.getNpts().stream()
                .map(n -> new RjExportDto.NptExport(
                        n.getCauseNpt().getFullPath(),
                        n.getEntiteResponsable().getLibelle(),
                        n.getDureeHeures(),
                        n.getCommentaire()))
                .toList()
                : List.of();

        BigDecimal totalNpt = showNpt
                ? rj.getNpts().stream().map(RjNpt::getDureeHeures).reduce(BigDecimal.ZERO, BigDecimal::add)
                : BigDecimal.ZERO;

        List<RjExportDto.ImprevuExport> imprevuExports = rj.getImprevus().stream()
                .map(i -> new RjExportDto.ImprevuExport(
                        i.getTypeImprevu(),
                        i.getDureeHeures(),
                        i.getJoursImpactDelai(),
                        i.getResponsable(),
                        i.isAffecteDateFin(),
                        i.getCommentaire()))
                .toList();

        int totalImprevuDays = rj.getImprevus().stream()
                .filter(RjImprevu::isAffecteDateFin)
                .mapToInt(RjImprevu::getJoursImpactDelai)
                .sum();

        Projet p = rj.getProjet();
        return new RjExportDto(
                rj.getId(),
                isClient ? "CLIENT" : "INTERNE",
                showNpt,
                includePrices,
                p.getNom(),
                p.getPuits().getNom(),
                p.getExternalContratRef(),
                p.getExternalClientNom(),
                p.getExternalProgrammeLibelle(),
                rj.getDateRapport(),
                rj.getNumeroJour(),
                rj.getAppareil() != null ? rj.getAppareil().getNom() : "Aucun",
                rj.getStatut(),
                rj.getClotureType(),
                rj.getMotifCloture(),
                rj.getAuteur(),
                rj.getValidateur(),
                rj.getDateValidation(),
                rj.getRemarques(),
                phaseExports,
                opExports,
                lithoExports,
                nptExports,
                totalNpt,
                imprevuExports,
                totalImprevuDays
        );
    }

    private BigDecimal parseDecimal(String raw, BigDecimal fallback) {
        if (raw == null || raw.isBlank()) return fallback;
        try {
            return new BigDecimal(raw.trim().replace(",", "."));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private Map<String, String> parseParamsMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Map.of("Détail", json);
        }
    }
}
