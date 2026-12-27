package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.*;
import com.enageo.sgpf.dto.ServiceViewDto;
import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.model.ExternalService;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import com.enageo.sgpf.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class ProjetService {

    private final ProjetRepository projetRepo;
    private final PuitsRepository puitsRepo;
    private final PhaseTemplateRepository templateRepo;
    private final TypePhaseRepository typePhaseRepo;
    private final OdsRepository odsRepo;
    private final ProjetPhaseRepository phaseRepo;
    private final DevisRepository devisRepo;
    private final DevisServiceRepository devisServiceRepo;
    private final AppareilRepository appareilRepo;
    private final AffectationAppareilRepository affectationRepo;
    private final RjRepository rjRepo;
    private final AttachementRepository attachementRepo;
    private final ContratExternalPort contratPort;
    private final ProgrammeExternalPort programmePort;
    private final ServiceExternalPort servicePort;
    private final AuditService auditService;

    public ProjetService(
            ProjetRepository projetRepo,
            PuitsRepository puitsRepo,
            PhaseTemplateRepository templateRepo,
            TypePhaseRepository typePhaseRepo,
            OdsRepository odsRepo,
            ProjetPhaseRepository phaseRepo,
            DevisRepository devisRepo,
            DevisServiceRepository devisServiceRepo,
            AppareilRepository appareilRepo,
            AffectationAppareilRepository affectationRepo,
            RjRepository rjRepo,
            AttachementRepository attachementRepo,
            ContratExternalPort contratPort,
            ProgrammeExternalPort programmePort,
            ServiceExternalPort servicePort,
            AuditService auditService) {
        this.projetRepo = projetRepo;
        this.puitsRepo = puitsRepo;
        this.templateRepo = templateRepo;
        this.typePhaseRepo = typePhaseRepo;
        this.odsRepo = odsRepo;
        this.phaseRepo = phaseRepo;
        this.devisRepo = devisRepo;
        this.devisServiceRepo = devisServiceRepo;
        this.appareilRepo = appareilRepo;
        this.affectationRepo = affectationRepo;
        this.rjRepo = rjRepo;
        this.attachementRepo = attachementRepo;
        this.contratPort = contratPort;
        this.programmePort = programmePort;
        this.servicePort = servicePort;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Projet> findAll() {
        return projetRepo.findAllByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public Projet findById(Long id) {
        return projetRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Projet introuvable: " + id));
    }

    @Transactional(readOnly = true)
    public boolean hasValidatedRj(Long projetId) {
        return rjRepo.existsByProjetIdAndStatut(projetId, StatutRj.VALIDE);
    }

    @Transactional
    public Projet createProjetFromTemplate(
            String nom,
            Long externalContratId,
            Long externalProgrammeId,
            Long puitsId,
            Long templateId,
            LocalDate dateDebutPrevue,
            LocalDate dateFinPrevue,
            LocalDate odsDebut,
            LocalDate odsFin,
            String odsReference) {

        if (nom == null || nom.isBlank()) {
            throw new IllegalArgumentException("Le nom du projet est obligatoire.");
        }
        ExternalContrat contrat = contratPort.findById(externalContratId)
                .orElseThrow(() -> new IllegalArgumentException("Contrat externe introuvable."));
        ExternalProgramme programme = programmePort.findById(externalProgrammeId)
                .orElseThrow(() -> new IllegalArgumentException("Programme externe introuvable."));
        if (!programme.contratId().equals(contrat.id())) {
            throw new IllegalArgumentException("Le programme sélectionné n'appartient pas à ce contrat.");
        }
        Puits puits = puitsRepo.findById(puitsId)
                .orElseThrow(() -> new IllegalArgumentException("Puits introuvable."));

        List<ExternalService> extServices = servicePort.findByProgrammeId(programme.id());
        Set<String> availableServiceCodes = extServices.stream()
                .map(ExternalService::code)
                .collect(java.util.stream.Collectors.toSet());

        LocalDate prevStart = dateDebutPrevue != null ? dateDebutPrevue : LocalDate.now();
        LocalDate prevEnd = dateFinPrevue != null ? dateFinPrevue : prevStart.plusDays(45);
        LocalDate oStart = odsDebut != null ? odsDebut : prevStart;
        LocalDate oEnd = odsFin != null ? odsFin : prevEnd;
        if (oEnd.isBefore(oStart)) {
            throw new IllegalArgumentException("La date de fin ODS doit être postérieure ou égale à la date de début ODS.");
        }

        Projet projet = new Projet();
        projet.setNom(nom.trim());
        projet.setPuits(puits);
        projet.setExternalContratId(contrat.id());
        projet.setExternalContratRef(contrat.reference());
        projet.setExternalClientNom(contrat.clientNom());
        projet.setExternalProgrammeId(programme.id());
        projet.setExternalProgrammeLibelle(programme.libelle());
        projet.setModeFacturation(contrat.modeFacturation());
        projet.setDateDebutPrevue(prevStart);
        projet.setDateFinPrevue(prevEnd);
        projet.setStatut(StatutProjet.PLANIFIE);
        projet = projetRepo.save(projet);

        Ods ods = new Ods();
        ods.setProjet(projet);
        ods.setReference(odsReference != null && !odsReference.isBlank()
                ? odsReference.trim()
                : "ODS-" + contrat.reference() + "-" + projet.getId());
        ods.setDateDebut(oStart);
        ods.setDateFin(oEnd);
        odsRepo.save(ods);
        projet.setOds(ods);

        if (templateId != null) {
            PhaseTemplate tpl = templateRepo.findById(templateId)
                    .orElseThrow(() -> new IllegalArgumentException("Template introuvable: " + templateId));
            LocalDate cursor = prevStart;
            for (PhaseTemplateItem item : tpl.getItems()) {
                ProjetPhase pp = new ProjetPhase();
                pp.setProjet(projet);
                pp.setTypePhase(item.getTypePhase());
                pp.setOrdre(item.getOrdre());
                pp.setDateDebutPrevue(cursor);
                LocalDate endPhase = cursor.plusDays(Math.max(1, item.getDureeJoursDefaut()) - 1L);
                pp.setDateFinPrevue(endPhase);
                pp.setStatut(StatutPhase.PLANIFIEE);
                pp.setImprevue(false);

                List<String> mappedCodes = new ArrayList<>();
                if (item.getDefaultServiceCodesCsv() != null && !item.getDefaultServiceCodesCsv().isBlank()) {
                    for (String c : item.getDefaultServiceCodesCsv().split(",")) {
                        String trimmed = c.trim();
                        if (availableServiceCodes.contains(trimmed)) {
                            mappedCodes.add(trimmed);
                        }
                    }
                }
                pp.setServiceCodes(mappedCodes);
                phaseRepo.save(pp);
                projet.getPhases().add(pp);
                cursor = endPhase.plusDays(1);
            }
        }

        // Snapshot initial Devis v1 from ACL Programme services
        Devis devis = new Devis();
        devis.setProjet(projet);
        devis.setVersion(1);
        devis.setDateEffet(oStart.minusDays(1));
        devis.setStatut(StatutDevis.ACTIF);
        devis.setMotifAvenant("Devis initial issu du programme " + programme.code());
        for (ExternalService es : extServices) {
            DevisService ds = new DevisService();
            ds.setDevis(devis);
            ds.setCode(es.code());
            ds.setDesignation(es.designation());
            ds.setUnite(es.unite());
            ds.setPrixUnitaire(es.prixUnitaire());
            ds.setCategorie(es.categorie());
            ds.setForfait(es.forfait());
            ds.setForfaitMode(es.forfaitMode());
            ds.setActif(true);
            devis.getServices().add(ds);
        }
        devisRepo.save(devis);

        auditService.log("CREER_PROJET", "Projet", projet.getId(), projet.getId(),
                "Création via template & programme " + programme.code(), null);
        return projet;
    }

    @Transactional
    public void updatePlanification(
            Long projetId,
            LocalDate dateDebutPrevue,
            LocalDate dateFinPrevue,
            String odsRef,
            LocalDate odsDebut,
            LocalDate odsFin) {

        Projet projet = findById(projetId);
        boolean frozen = hasValidatedRj(projetId);

        projet.setDateDebutPrevue(dateDebutPrevue);
        projet.setDateFinPrevue(dateFinPrevue);
        projetRepo.save(projet);

        Ods ods = projet.getOds();
        if (ods == null) {
            ods = new Ods();
            ods.setProjet(projet);
        }
        if (!frozen) {
            if (odsDebut != null && odsFin != null && odsFin.isBefore(odsDebut)) {
                throw new IllegalArgumentException("La date de fin ODS doit être >= date de début ODS.");
            }
            if (odsRef != null && !odsRef.isBlank()) {
                ods.setReference(odsRef.trim());
            }
            if (odsDebut != null) ods.setDateDebut(odsDebut);
            if (odsFin != null) ods.setDateFin(odsFin);
            odsRepo.save(ods);
        } else if (odsDebut != null && (!odsDebut.equals(ods.getDateDebut()) || !odsFin.equals(ods.getDateFin()))) {
            // HYP-13 Option 1: ODS is frozen once 1st RJ is validated
            throw new IllegalStateException("HYP-13 : L'OSD est figé après validation du premier RJ.");
        }
        auditService.log("MAJ_PLANIFICATION", "Projet", projetId, projetId, "Mise à jour prévisions / OSD", null);
    }

    @Transactional
    public void updatePhaseDatesAndServices(
            Long projetId,
            Long phaseId,
            LocalDate dateDebutPrevue,
            LocalDate dateFinPrevue,
            List<String> serviceCodes) {

        ProjetPhase phase = phaseRepo.findById(phaseId)
                .orElseThrow(() -> new IllegalArgumentException("Phase introuvable: " + phaseId));
        if (!phase.getProjet().getId().equals(projetId)) {
            throw new IllegalArgumentException("Phase n'appartient pas au projet.");
        }
        boolean frozen = hasValidatedRj(projetId);
        boolean phaseLockedDates = frozen && (phase.getStatut() == StatutPhase.DEMARREE || phase.getStatut() == StatutPhase.TERMINEE);

        if (!phaseLockedDates) {
            if (dateDebutPrevue != null && dateFinPrevue != null && dateFinPrevue.isBefore(dateDebutPrevue)) {
                throw new IllegalArgumentException("Date fin prévue doit être >= date début prévue.");
            }
            phase.setDateDebutPrevue(dateDebutPrevue);
            phase.setDateFinPrevue(dateFinPrevue);
        }
        // Modifying associated services remains allowed throughout the project
        phase.setServiceCodes(serviceCodes != null ? new ArrayList<>(serviceCodes) : new ArrayList<>());
        phaseRepo.save(phase);
    }

    @Transactional
    public void updatePhaseDates(Long projetId, Long phaseId, LocalDate dateDebutPrevue, LocalDate dateFinPrevue) {
        ProjetPhase phase = phaseRepo.findById(phaseId)
                .orElseThrow(() -> new IllegalArgumentException("Phase introuvable: " + phaseId));
        if (!phase.getProjet().getId().equals(projetId)) {
            throw new IllegalArgumentException("Phase n'appartient pas au projet.");
        }
        boolean frozen = hasValidatedRj(projetId);
        boolean phaseLockedDates = frozen && (phase.getStatut() == StatutPhase.DEMARREE || phase.getStatut() == StatutPhase.TERMINEE);
        if (phaseLockedDates) {
            throw new IllegalStateException("HYP-13 : Les dates prévues d'une phase démarrée/terminée sont figées.");
        }
        if (dateDebutPrevue != null && dateFinPrevue != null && dateFinPrevue.isBefore(dateDebutPrevue)) {
            throw new IllegalArgumentException("Date fin prévue doit être >= date début prévue.");
        }
        phase.setDateDebutPrevue(dateDebutPrevue);
        phase.setDateFinPrevue(dateFinPrevue);
        phaseRepo.save(phase);
    }

    @Transactional
    public void updatePhaseServices(Long projetId, Long phaseId, List<String> serviceCodes) {
        ProjetPhase phase = phaseRepo.findById(phaseId)
                .orElseThrow(() -> new IllegalArgumentException("Phase introuvable: " + phaseId));
        if (!phase.getProjet().getId().equals(projetId)) {
            throw new IllegalArgumentException("Phase n'appartient pas au projet.");
        }
        phase.setServiceCodes(serviceCodes != null ? new ArrayList<>(serviceCodes) : new ArrayList<>());
        phaseRepo.save(phase);
    }

    @Transactional
    public ProjetPhase addPhase(Long projetId, Long typePhaseId, LocalDate debutPrevue, LocalDate finPrevue,
                                List<String> serviceCodes, String motifAjout) {
        Projet projet = findById(projetId);
        TypePhase tp = typePhaseRepo.findById(typePhaseId)
                .orElseThrow(() -> new IllegalArgumentException("Type de phase introuvable."));

        boolean frozen = hasValidatedRj(projetId);
        if (frozen && (motifAjout == null || motifAjout.isBlank())) {
            throw new IllegalArgumentException("HYP-13 : Un motif est obligatoire pour ajouter une phase imprévue après démarrage.");
        }

        int nextOrder = projet.getPhases().stream().mapToInt(ProjetPhase::getOrdre).max().orElse(0) + 1;
        ProjetPhase pp = new ProjetPhase();
        pp.setProjet(projet);
        pp.setTypePhase(tp);
        pp.setOrdre(nextOrder);
        pp.setDateDebutPrevue(debutPrevue);
        pp.setDateFinPrevue(finPrevue);
        pp.setStatut(StatutPhase.PLANIFIEE);
        pp.setImprevue(frozen);
        pp.setMotifAjout(motifAjout);
        pp.setServiceCodes(serviceCodes != null ? new ArrayList<>(serviceCodes) : new ArrayList<>());

        ProjetPhase saved = phaseRepo.save(pp);
        auditService.log("AJOUTER_PHASE", "ProjetPhase", saved.getId(), projetId,
                frozen ? "Phase imprévue: " + motifAjout : "Phase ajoutée en planification", null);
        return saved;
    }

    @Transactional(readOnly = true)
    public Devis getActiveDevisForDate(Long projetId, LocalDate date) {
        List<Devis> all = devisRepo.findByProjetIdOrderByVersionDesc(projetId);
        return all.stream()
                .filter(d -> d.getStatut() == StatutDevis.ACTIF || d.getStatut() == StatutDevis.HISTORISE)
                .filter(d -> !d.getDateEffet().isAfter(date))
                .max(Comparator.comparingInt(Devis::getVersion))
                .orElseGet(() -> devisRepo.findFirstByProjetIdAndStatutOrderByVersionDesc(projetId, StatutDevis.ACTIF)
                        .orElseThrow(() -> new IllegalStateException("Aucun devis actif trouvé pour le projet.")));
    }

    @Transactional(readOnly = true)
    public List<ServiceViewDto> getServicesForPhaseAndDate(Long projetId, Long phaseId, LocalDate date, boolean includePrices) {
        Devis devis = getActiveDevisForDate(projetId, date);
        ProjetPhase phase = phaseRepo.findById(phaseId)
                .orElseThrow(() -> new IllegalArgumentException("Phase introuvable: " + phaseId));
        Set<String> phaseCodes = new HashSet<>(phase.getServiceCodes());

        List<DevisService> activeServices = devis.getServices().stream()
                .filter(DevisService::isActif)
                .toList();

        List<DevisService> matched = phaseCodes.isEmpty()
                ? activeServices
                : activeServices.stream().filter(s -> phaseCodes.contains(s.getCode())).toList();

        return matched.stream()
                .map(s -> new ServiceViewDto(
                        s.getId(),
                        s.getCode(),
                        s.getDesignation(),
                        s.getUnite(),
                        includePrices ? s.getPrixUnitaire() : null,
                        s.getCategorie(),
                        s.isForfait(),
                        s.getForfaitMode()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceViewDto> getAllActiveDevisServices(Long projetId, LocalDate date, boolean includePrices) {
        Devis devis = getActiveDevisForDate(projetId, date);
        return devis.getServices().stream()
                .filter(DevisService::isActif)
                .map(s -> new ServiceViewDto(
                        s.getId(),
                        s.getCode(),
                        s.getDesignation(),
                        s.getUnite(),
                        includePrices ? s.getPrixUnitaire() : null,
                        s.getCategorie(),
                        s.isForfait(),
                        s.getForfaitMode()
                ))
                .toList();
    }

    /**
     * Assigns a drilling rig to a project. Concurrent assignments on overlapping dates
     * across different projects are ALLOWED per client feedback, returning overlapping project names as warning.
     */
    @Transactional
    public List<String> assignAppareil(Long projetId, Long appareilId, LocalDate dateDebut, LocalDate dateFin, String commentaire) {
        Projet projet = findById(projetId);
        Appareil appareil = appareilRepo.findById(appareilId)
                .orElseThrow(() -> new IllegalArgumentException("Appareil introuvable."));
        if (dateFin.isBefore(dateDebut)) {
            throw new IllegalArgumentException("La date de fin d'affectation doit être >= date de début.");
        }

        List<AffectationAppareil> overlapping = affectationRepo
                .findByAppareilIdAndDateDebutLessThanEqualAndDateFinGreaterThanEqual(appareilId, dateFin, dateDebut);
        List<String> concurrentProjects = overlapping.stream()
                .filter(a -> !a.getProjet().getId().equals(projetId))
                .map(a -> a.getProjet().getNom() + " (" + a.getDateDebut() + " → " + a.getDateFin() + ")")
                .distinct()
                .toList();

        AffectationAppareil aff = new AffectationAppareil();
        aff.setProjet(projet);
        aff.setAppareil(appareil);
        aff.setDateDebut(dateDebut);
        aff.setDateFin(dateFin);
        aff.setCommentaire(commentaire);
        affectationRepo.save(aff);

        appareil.setStatut(StatutAppareil.AFFECTE);
        appareilRepo.save(appareil);

        auditService.log("AFFECTER_APPAREIL", "AffectationAppareil", aff.getId(), projetId,
                "Appareil " + appareil.getNom() + (concurrentProjects.isEmpty() ? "" : " (affectation parallèle)"), null);
        return concurrentProjects;
    }

    @Transactional(readOnly = true)
    public Map<Long, List<String>> getConcurrencyWarningsForProject(Long projetId) {
        Map<Long, List<String>> map = new HashMap<>();
        List<AffectationAppareil> list = affectationRepo.findByProjetIdOrderByDateDebutAsc(projetId);
        for (AffectationAppareil aff : list) {
            List<String> others = affectationRepo
                    .findByAppareilIdAndDateDebutLessThanEqualAndDateFinGreaterThanEqual(
                            aff.getAppareil().getId(), aff.getDateFin(), aff.getDateDebut())
                    .stream()
                    .filter(o -> !o.getProjet().getId().equals(projetId))
                    .map(o -> o.getProjet().getNom())
                    .distinct()
                    .toList();
            map.put(aff.getId(), others);
        }
        return map;
    }

    @Transactional
    public Devis createAndActivateAvenant(Long projetId, LocalDate dateEffet, String motif,
                                          Map<String, BigDecimal> updatedPrices, Set<String> deactivatedCodes) {
        Projet projet = findById(projetId);
        if (motif == null || motif.isBlank()) {
            throw new IllegalArgumentException("Le motif de l'avenant est obligatoire.");
        }

        Optional<LocalDate> maxValidRjDate = rjRepo.findByProjetIdAndStatutOrderByDateRapportAsc(projetId, StatutRj.VALIDE)
                .stream().map(Rj::getDateRapport).max(LocalDate::compareTo);
        if (maxValidRjDate.isPresent() && !dateEffet.isAfter(maxValidRjDate.get())) {
            throw new IllegalArgumentException("Aucune rétroactivité : la date d'effet doit être postérieure au dernier RJ validé (" + maxValidRjDate.get() + ").");
        }

        Optional<LocalDate> maxEmisEnd = attachementRepo.findByProjetIdAndStatutIn(projetId, List.of(StatutAttachement.EMIS))
                .stream().map(Attachement::getPeriodeFin).max(LocalDate::compareTo);
        if (maxEmisEnd.isPresent() && !dateEffet.isAfter(maxEmisEnd.get())) {
            throw new IllegalArgumentException("Aucune rétroactivité : la date d'effet doit être postérieure au dernier attachement émis (" + maxEmisEnd.get() + ").");
        }

        Devis currentActive = devisRepo.findFirstByProjetIdAndStatutOrderByVersionDesc(projetId, StatutDevis.ACTIF)
                .orElseThrow(() -> new IllegalStateException("Aucun devis actif trouvé."));

        Devis next = new Devis();
        next.setProjet(projet);
        next.setVersion(currentActive.getVersion() + 1);
        next.setDateEffet(dateEffet);
        next.setStatut(StatutDevis.ACTIF);
        next.setMotifAvenant(motif.trim());

        Map<String, DevisService> newByCode = new HashMap<>();
        for (DevisService oldSrv : currentActive.getServices()) {
            DevisService copy = new DevisService();
            copy.setDevis(next);
            copy.setCode(oldSrv.getCode());
            copy.setDesignation(oldSrv.getDesignation());
            copy.setUnite(oldSrv.getUnite());
            BigDecimal newPrice = (updatedPrices != null && updatedPrices.containsKey(oldSrv.getCode()))
                    ? updatedPrices.get(oldSrv.getCode())
                    : oldSrv.getPrixUnitaire();
            copy.setPrixUnitaire(newPrice);
            copy.setCategorie(oldSrv.getCategorie());
            copy.setForfait(oldSrv.isForfait());
            copy.setForfaitMode(oldSrv.getForfaitMode());
            copy.setActif(deactivatedCodes == null || !deactivatedCodes.contains(oldSrv.getCode()));
            next.getServices().add(copy);
            newByCode.put(copy.getCode(), copy);
        }

        currentActive.setStatut(StatutDevis.HISTORISE);
        devisRepo.save(currentActive);
        Devis savedNext = devisRepo.save(next);

        // HYP-10 A: Auto-remap draft/submitted RJs with dateRapport >= dateEffet
        List<Rj> rjs = rjRepo.findByProjetIdOrderByDateRapportAsc(projetId);
        for (Rj rj : rjs) {
            if (rj.getStatut() != StatutRj.VALIDE && !rj.getDateRapport().isBefore(dateEffet)) {
                rj.setDevis(savedNext);
                for (RjPhase rp : rj.getRjPhases()) {
                    for (RjServiceLigne ligne : rp.getServiceLignes()) {
                        DevisService mapped = newByCode.get(ligne.getDevisService().getCode());
                        if (mapped != null) {
                            ligne.setDevisService(mapped);
                        }
                    }
                }
                rjRepo.save(rj);
            }
        }

        auditService.log("ACTIVER_AVENANT", "Devis", savedNext.getId(), projetId,
                "Avenant v" + savedNext.getVersion() + " : " + motif, null);
        return savedNext;
    }
}
