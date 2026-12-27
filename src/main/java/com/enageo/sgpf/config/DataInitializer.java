package com.enageo.sgpf.config;

import com.enageo.sgpf.domain.entity.*;
import com.enageo.sgpf.domain.enums.*;
import com.enageo.sgpf.dto.RjFormDto;
import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.model.ExternalService;
import com.enageo.sgpf.external.port.ContratExternalPort;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import com.enageo.sgpf.repository.*;
import com.enageo.sgpf.service.AttachementServiceLogic;
import com.enageo.sgpf.service.FicheTechniqueService;
import com.enageo.sgpf.service.ProjetService;
import com.enageo.sgpf.service.RjService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UtilisateurRepository userRepo;
    private final PuitsRepository puitsRepo;
    private final TypePhaseRepository typePhaseRepo;
    private final PhaseTemplateRepository templateRepo;
    private final AppareilRepository appareilRepo;
    private final TypeOperationRepository typeOpRepo;
    private final CauseNptRepository causeNptRepo;
    private final EntiteResponsableRepository entiteRepo;
    private final ContratExternalPort contratPort;
    private final ProgrammeExternalPort programmePort;
    private final ServiceExternalPort servicePort;
    private final ProjetService projetService;
    private final RjService rjService;
    private final FicheTechniqueService ficheService;
    private final AttachementServiceLogic attachementService;
    private final ProjetRepository projetRepo;

    public DataInitializer(
            UtilisateurRepository userRepo,
            PuitsRepository puitsRepo,
            TypePhaseRepository typePhaseRepo,
            PhaseTemplateRepository templateRepo,
            AppareilRepository appareilRepo,
            TypeOperationRepository typeOpRepo,
            CauseNptRepository causeNptRepo,
            EntiteResponsableRepository entiteRepo,
            ContratExternalPort contratPort,
            ProgrammeExternalPort programmePort,
            ServiceExternalPort servicePort,
            ProjetService projetService,
            RjService rjService,
            FicheTechniqueService ficheService,
            AttachementServiceLogic attachementService,
            ProjetRepository projetRepo) {
        this.userRepo = userRepo;
        this.puitsRepo = puitsRepo;
        this.typePhaseRepo = typePhaseRepo;
        this.templateRepo = templateRepo;
        this.appareilRepo = appareilRepo;
        this.typeOpRepo = typeOpRepo;
        this.causeNptRepo = causeNptRepo;
        this.entiteRepo = entiteRepo;
        this.contratPort = contratPort;
        this.programmePort = programmePort;
        this.servicePort = servicePort;
        this.projetService = projetService;
        this.rjService = rjService;
        this.ficheService = ficheService;
        this.attachementService = attachementService;
        this.projetRepo = projetRepo;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (projetRepo.count() > 0) {
            return;
        }

        seedUsers();
        seedExternalCatalog();
        seedTypePhasesAndTemplates();
        seedAppareils();
        seedOperationTypes();
        seedNptReferentials();
        List<Puits> puitsList = seedWells();
        seedDemoProject(puitsList.get(4)); // HMD-205
    }

    private void seedUsers() {
        createUser("chef.chantier", "User 1", RoleUtilisateur.CHEF_CHANTIER);
        createUser("super.intendant", "User 2", RoleUtilisateur.SUPER_INTENDANT);
        createUser("chef.groupe", "User 3", RoleUtilisateur.CHEF_GROUPE);
        createUser("directeur", "User 4", RoleUtilisateur.DIRECTEUR);
    }

    private void createUser(String username, String nom, RoleUtilisateur role) {
        Utilisateur u = new Utilisateur();
        u.setUsername(username);
        u.setNomComplet(nom);
        u.setRole(role);
        userRepo.save(u);
    }

    private void seedExternalCatalog() {
        // 1. Contrats déjà importés dans SGPF (avec quelques programmes importés et d'autres encore en attente dans Facturation)
        ExternalContrat c1 = contratPort.saveToFacturation(new ExternalContrat(
                null, "CTR-SH-2026-M01", "Sonatrach DP Hassi Messaoud",
                ModeFacturation.MENSUEL, "ACTIF", LocalDate.now().minusMonths(2)), true);

        ExternalContrat c2 = contratPort.saveToFacturation(new ExternalContrat(
                null, "CTR-SH-2026-FP02", "Sonatrach Exploration Berkine",
                ModeFacturation.FIN_PROJET, "ACTIF", LocalDate.now().minusMonths(1)), true);

        // 2. Contrats présents dans Facturation mais pas encore importés dans SGPF
        ExternalContrat c3 = contratPort.saveToFacturation(new ExternalContrat(
                null, "CTR-ADE-2026-M03", "Algérienne des Eaux — Direction Sud",
                ModeFacturation.MENSUEL, "ACTIF", LocalDate.now().minusDays(20)), false);

        ExternalContrat c4 = contratPort.saveToFacturation(new ExternalContrat(
                null, "CTR-ANRH-2026-FP04", "ANRH — Agence Nationale des Ressources Hydrauliques",
                ModeFacturation.FIN_PROJET, "ACTIF", LocalDate.now().minusDays(10)), false);

        // Programmes du Contrat c1 (PRG-HMD-STD importé; PRG-HMD-EAU et PRG-HMD-WO en attente dans Facturation)
        ExternalProgramme p1 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c1.id(), "PRG-HMD-STD", "Programme Développement Standard HMD",
                "Forage développement 2800m avec phases complètes mobilisation, forage, tubage et complétion"), true);
        ExternalProgramme p2 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c1.id(), "PRG-HMD-EAU", "Programme Forage d'Eau Profond HMD",
                "Forage hydraulique deux phases avec captage inox, massif filtrant et pompe immergée"), false);
        ExternalProgramme p3 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c1.id(), "PRG-HMD-WO", "Programme Reprise / Workover",
                "Intervention légère et reprise de puits"), false);

        // Programme du Contrat c2
        ExternalProgramme p4 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c2.id(), "PRG-BRK-EXPL", "Programme Exploration Profonde Berkine",
                "Forage exploration haute pression jusqu'à 3600m"), true);

        // Programmes des Contrats non importés c3 & c4 (tous non importés au départ)
        ExternalProgramme p5 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c3.id(), "PRG-ADE-MONO", "Forage d'Eau Monophasé AEP",
                "Forage avec un seul diamètre jusqu'à la profondeur finale et équipement complet"), false);
        ExternalProgramme p6 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c3.id(), "PRG-ADE-BI", "Forage d'Eau en Deux Phases AEP",
                "Avant-puits, première phase, alésage, tubage, deuxième phase et complétion captage"), false);
        ExternalProgramme p7 = programmePort.saveToFacturation(new ExternalProgramme(
                null, c4.id(), "PRG-ANRH-PIEZ", "Forage Piézométrique & Diagraphie",
                "Forage de reconnaissance avec diagraphie et endoscopie de contrôle"), false);

        // Services pour PRG-HMD-STD (auto-chargés depuis Facturation; codes partagés avec d'autres programmes)
        addExtService(p1.id(), "MOB-RIG", "Mobilisation et installation appareil", "FT", "2500000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p1.id(), "FOR-26", "Forage phase surface 26\"", "m", "18500", "Forage", false, null);
        addExtService(p1.id(), "FOR-12", "Forage phase intermédiaire 12\" 1/4", "m", "24000", "Forage", false, null);
        addExtService(p1.id(), "TUB-20", "Descente et cimentation tubage 20\"", "m", "9500", "Tubage", false, null);
        addExtService(p1.id(), "TUB-9", "Descente et cimentation tubage 9\" 5/8", "m", "11200", "Tubage", false, null);
        addExtService(p1.id(), "BOUE-J", "Traitement et maintien boue de forage", "Jour", "145000", "Fluides", false, null);
        addExtService(p1.id(), "COMP-FT", "Complétion et test final puits", "FT", "1800000", "Complétion", true, ForfaitMode.AVANCEMENT_PCT);
        addExtService(p1.id(), "STBY-H", "Stand-by client facturable", "Heure", "32000", "Stand-by", false, null);

        // Services pour PRG-HMD-EAU (réutilise MOB-RIG, FOR-26, TUB-20, BOUE-J + équipements forage d'eau)
        addExtService(p2.id(), "MOB-RIG", "Mobilisation et installation appareil", "FT", "2500000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p2.id(), "FOR-26", "Forage première phase", "m", "18500", "Forage", false, null);
        addExtService(p2.id(), "TUB-20", "Descente du tubage (casing) et cimentation", "m", "9500", "Tubage", false, null);
        addExtService(p2.id(), "BOUE-J", "Traitement et maintien boue de forage", "Jour", "145000", "Fluides", false, null);
        addExtService(p2.id(), "CREP-INOX", "Descente colonne de captage (tubages pleins et crépinés)", "m", "16800", "Captage", false, null);
        addExtService(p2.id(), "GRAV-FILT", "Mise en place du massif filtrant (gravel packing)", "m³", "14200", "Captage", false, null);
        addExtService(p2.id(), "DEV-COMP", "Développement du puits au compresseur", "Heure", "28000", "Développement", false, null);
        addExtService(p2.id(), "DIAG-EAU", "Diagraphie électrique et gamma-ray", "FT", "420000", "Diagraphie", true, ForfaitMode.ACHEVEMENT_100);

        // Services pour PRG-HMD-WO
        addExtService(p3.id(), "MOB-WO", "Mobilisation unité Workover", "FT", "950000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p3.id(), "WO-J", "Prestation journalière Workover", "Jour", "280000", "Intervention", false, null);
        addExtService(p3.id(), "BOUE-J", "Traitement et maintien boue de forage", "Jour", "145000", "Fluides", false, null);

        // Services pour PRG-BRK-EXPL
        addExtService(p4.id(), "MOB-EXP", "Mobilisation rig lourd 2000 HP", "FT", "4200000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p4.id(), "FOR-EXP", "Forage exploration profonde", "m", "31000", "Forage", false, null);
        addExtService(p4.id(), "BOUE-J", "Traitement et maintien boue de forage", "Jour", "165000", "Fluides", false, null);
        addExtService(p4.id(), "TUB-9", "Descente et cimentation tubage 9\" 5/8", "m", "11800", "Tubage", false, null);

        // Services pour PRG-ADE-MONO
        addExtService(p5.id(), "MOB-RIG", "Mobilisation et installation appareil", "FT", "1950000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p5.id(), "FOR-26", "Forage monophasé diamètre unique", "m", "17200", "Forage", false, null);
        addExtService(p5.id(), "CREP-INOX", "Descente colonne de captage (tubages pleins et crépinés)", "m", "16500", "Captage", false, null);
        addExtService(p5.id(), "GRAV-FILT", "Mise en place du massif filtrant (gravel packing)", "m³", "13800", "Captage", false, null);
        addExtService(p5.id(), "DEV-COMP", "Développement du puits au compresseur", "Heure", "26500", "Développement", false, null);
        addExtService(p5.id(), "POMP-IMM", "Installation pompe immergée et colonne de production", "FT", "640000", "Équipement", true, ForfaitMode.ACHEVEMENT_100);

        // Services pour PRG-ADE-BI
        addExtService(p6.id(), "MOB-RIG", "Mobilisation et installation appareil", "FT", "2100000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p6.id(), "FOR-26", "Forage première phase", "m", "18000", "Forage", false, null);
        addExtService(p6.id(), "FOR-12", "Forage deuxième phase", "m", "22500", "Forage", false, null);
        addExtService(p6.id(), "TUB-20", "Descente du tubage (casing) et cimentation", "m", "9800", "Tubage", false, null);
        addExtService(p6.id(), "CREP-INOX", "Descente colonne de captage (tubages pleins et crépinés)", "m", "16500", "Captage", false, null);
        addExtService(p6.id(), "GRAV-FILT", "Mise en place du massif filtrant (gravel packing)", "m³", "13800", "Captage", false, null);
        addExtService(p6.id(), "TETE-PUITS", "Installation tête de puits et raccordements", "FT", "480000", "Équipement", true, ForfaitMode.ACHEVEMENT_100);

        // Services pour PRG-ANRH-PIEZ
        addExtService(p7.id(), "MOB-RIG", "Mobilisation et installation appareil", "FT", "1600000", "Mobilisation", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p7.id(), "FOR-12", "Forage piézométrique", "m", "15400", "Forage", false, null);
        addExtService(p7.id(), "DIAG-EAU", "Diagraphie complète", "FT", "390000", "Diagraphie", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p7.id(), "ENDO-CAM", "Endoscopie caméra fond de puits", "FT", "275000", "Contrôle", true, ForfaitMode.ACHEVEMENT_100);
        addExtService(p7.id(), "BOUE-J", "Traitement et maintien boue de forage", "Jour", "130000", "Fluides", false, null);
    }

    private void addExtService(Long progId, String code, String des, String unite, String pu, String cat, boolean forfait, ForfaitMode fm) {
        servicePort.save(new ExternalService(null, progId, code, des, unite, new BigDecimal(pu), cat, forfait, fm));
    }

    private void seedTypePhasesAndTemplates() {
        // Logigramme — Déroulement des opérations de forage d'eau (sans préfixe "Phase ")
        TypePhase dtmCamp   = createTypePhase("DTM-CAMP",   "DTM et installation du camp de vie", false);
        TypePhase genieCiv  = createTypePhase("GENIE-CIV",  "Travaux de génie civil", false);
        TypePhase instRig   = createTypePhase("INST-RIG",   "Installation de l'appareil de forage", false);
        TypePhase avantPuit = createTypePhase("AVANT-PUITS","Réalisation de l'avant-puits", true);
        TypePhase forMono   = createTypePhase("FOR-MONO",   "Forage monophasé (un seul diamètre jusqu'à la profondeur finale)", true);
        TypePhase forP1     = createTypePhase("FOR-P1",     "Forage de la première phase", true);
        TypePhase alesP1    = createTypePhase("ALES-P1",    "Alésage de la première phase", true);
        TypePhase tubCim    = createTypePhase("TUB-CIM",    "Descente du tubage (casing) et cimentation", false);
        TypePhase forP2     = createTypePhase("FOR-P2",     "Forage de la deuxième phase", true);
        TypePhase diag      = createTypePhase("DIAG",       "Diagraphie", false);
        TypePhase colCapt   = createTypePhase("COL-CAPT",   "Descente de la colonne de captage (tubages pleins et crépinés)", false);
        TypePhase gravel    = createTypePhase("GRAVEL",     "Mise en place du massif filtrant (gravel packing)", false);
        TypePhase devComp   = createTypePhase("DEV-COMP",   "Développement du puits au compresseur", false);
        TypePhase endo      = createTypePhase("ENDO",       "Endoscopie (intervention optionnelle)", false);
        TypePhase pompeProd = createTypePhase("POMPE-PROD", "Installation de la pompe immergée et de la colonne de production", false);
        TypePhase tetePuits = createTypePhase("TETE-PUITS", "Installation de la tête de puits", false);
        TypePhase raccHe    = createTypePhase("RACC-HE",    "Raccordements hydrauliques / électriques", false);
        TypePhase repli     = createTypePhase("REPLI",      "Remise en état des lieux et repli du chantier", false);
        // Keep endo referenced seamlessly
        if (endo.getId() == null) throw new IllegalStateException("Endo non initialisé");

        PhaseTemplate tDeuxPhases = new PhaseTemplate();
        tDeuxPhases.setNom("Forage d'Eau — Deux Phases");
        tDeuxPhases.setDescription("Parcours standard à deux diamètres avec alésage, tubage, captage, développement et équipements.");
        tDeuxPhases.setIcone("bi-layers");
        int o = 1;
        addTplItem(tDeuxPhases, o++, dtmCamp,   3, null);
        addTplItem(tDeuxPhases, o++, genieCiv,  3, null);
        addTplItem(tDeuxPhases, o++, instRig,   2, null);
        addTplItem(tDeuxPhases, o++, avantPuit, 2, null);
        addTplItem(tDeuxPhases, o++, forP1,     6, null);
        addTplItem(tDeuxPhases, o++, alesP1,    3, null);
        addTplItem(tDeuxPhases, o++, tubCim,    3, null);
        addTplItem(tDeuxPhases, o++, forP2,     8, null);
        addTplItem(tDeuxPhases, o++, diag,      2, null);
        addTplItem(tDeuxPhases, o++, colCapt,   3, null);
        addTplItem(tDeuxPhases, o++, gravel,    2, null);
        addTplItem(tDeuxPhases, o++, devComp,   3, null);
        addTplItem(tDeuxPhases, o++, pompeProd, 2, null);
        addTplItem(tDeuxPhases, o++, tetePuits, 1, null);
        addTplItem(tDeuxPhases, o++, raccHe,    2, null);
        addTplItem(tDeuxPhases, o,   repli,     2, null);
        templateRepo.save(tDeuxPhases);

        PhaseTemplate tMono = new PhaseTemplate();
        tMono.setNom("Forage d'Eau — Monophasé");
        tMono.setDescription("Parcours direct avec un seul diamètre du haut jusqu'à la profondeur finale.");
        tMono.setIcone("bi-lightning-charge");
        o = 1;
        addTplItem(tMono, o++, dtmCamp,   3, null);
        addTplItem(tMono, o++, genieCiv,  3, null);
        addTplItem(tMono, o++, instRig,   2, null);
        addTplItem(tMono, o++, avantPuit, 2, null);
        addTplItem(tMono, o++, forMono,  10, null);
        addTplItem(tMono, o++, diag,      2, null);
        addTplItem(tMono, o++, colCapt,   3, null);
        addTplItem(tMono, o++, gravel,    2, null);
        addTplItem(tMono, o++, devComp,   3, null);
        addTplItem(tMono, o++, pompeProd, 2, null);
        addTplItem(tMono, o++, tetePuits, 1, null);
        addTplItem(tMono, o++, raccHe,    2, null);
        addTplItem(tMono, o,   repli,     2, null);
        templateRepo.save(tMono);
    }

    private TypePhase createTypePhase(String code, String libelle, boolean estForage) {
        TypePhase tp = new TypePhase();
        tp.setCode(code);
        tp.setLibelle(libelle);
        tp.setEstForage(estForage);
        return typePhaseRepo.save(tp);
    }

    private void addTplItem(PhaseTemplate t, int ordre, TypePhase tp, int days, String codes) {
        PhaseTemplateItem item = new PhaseTemplateItem();
        item.setTemplate(t);
        item.setOrdre(ordre);
        item.setTypePhase(tp);
        item.setDureeJoursDefaut(days);
        item.setDefaultServiceCodesCsv(codes);
        t.getItems().add(item);
    }

    private void seedAppareils() {
        createAppareil("ENA-RIG-04", "National 1320 UE (1500 HP)", StatutAppareil.AFFECTE);
        createAppareil("ENA-RIG-07", "Bentec 2000 HP", StatutAppareil.DISPONIBLE);
        createAppareil("ENA-RIG-11", "IDECO H-725 (Workover)", StatutAppareil.DISPONIBLE);
    }

    private void createAppareil(String nom, String type, StatutAppareil statut) {
        Appareil a = new Appareil();
        a.setNom(nom);
        a.setTypeAppareil(type);
        a.setStatut(statut);
        appareilRepo.save(a);
    }

    private void seedOperationTypes() {
        createOpType("FORAGE", "Forage Rotary / Turbinage",
                "[{\"key\":\"diametreOutil\",\"label\":\"Diamètre outil (pouces)\",\"type\":\"text\",\"placeholder\":\"12 1/4\"},"
                        + "{\"key\":\"wob\",\"label\":\"Poids sur outil WOB (t)\",\"type\":\"number\",\"placeholder\":\"14\"},"
                        + "{\"key\":\"rpm\",\"label\":\"Vitesse rotation (RPM)\",\"type\":\"number\",\"placeholder\":\"110\"},"
                        + "{\"key\":\"densiteBoue\",\"label\":\"Densité boue (g/cm³)\",\"type\":\"number\",\"placeholder\":\"1.28\"}]");
        createOpType("TUBAGE", "Descente de Tubage (Casing)",
                "[{\"key\":\"diametre\",\"label\":\"Diamètre tubage (pouces)\",\"type\":\"text\",\"placeholder\":\"9 5/8\"},"
                        + "{\"key\":\"grade\",\"label\":\"Grade acier\",\"type\":\"text\",\"placeholder\":\"N80\"},"
                        + "{\"key\":\"profondeurSabot\",\"label\":\"Profondeur sabot (m)\",\"type\":\"number\",\"placeholder\":\"1250\"}]");
        createOpType("CIMENTATION", "Cimentation",
                "[{\"key\":\"volumeLaitier\",\"label\":\"Volume laitier (m³)\",\"type\":\"number\",\"placeholder\":\"32\"},"
                        + "{\"key\":\"densiteLaitier\",\"label\":\"Densité laitier (g/cm³)\",\"type\":\"number\",\"placeholder\":\"1.90\"},"
                        + "{\"key\":\"pressionFinale\",\"label\":\"Pression fin chasse (bar)\",\"type\":\"number\",\"placeholder\":\"140\"}]");
        createOpType("DIAGRAPHIE", "Diagraphie (Logging)",
                "[{\"key\":\"outils\",\"label\":\"Train d'outils\",\"type\":\"text\",\"placeholder\":\"GR-RES-SONIC\"},"
                        + "{\"key\":\"intervalle\",\"label\":\"Intervalle mesuré (m)\",\"type\":\"text\",\"placeholder\":\"600 - 1400\"}]");
        createOpType("MANOEUVRE", "Manœuvre (Tripping)",
                "[{\"key\":\"sens\",\"label\":\"Type manœuvre\",\"type\":\"text\",\"placeholder\":\"Remontée / Descente\"},"
                        + "{\"key\":\"duree\",\"label\":\"Durée manœuvre (h)\",\"type\":\"number\",\"placeholder\":\"4.5\"}]");
        createOpType("TEST_BOP", "Test d'étanchéité BOP",
                "[{\"key\":\"pressionBasse\",\"label\":\"Pression basse (bar)\",\"type\":\"number\",\"placeholder\":\"20\"},"
                        + "{\"key\":\"pressionHaute\",\"label\":\"Pression haute (bar)\",\"type\":\"number\",\"placeholder\":\"350\"},"
                        + "{\"key\":\"resultat\",\"label\":\"Résultat\",\"type\":\"text\",\"placeholder\":\"Conforme\"}]");
    }

    private void createOpType(String code, String libelle, String schemaJson) {
        TypeOperation to = new TypeOperation();
        to.setCode(code);
        to.setLibelle(libelle);
        to.setParametresSchemaJson(schemaJson);
        typeOpRepo.save(to);
    }

    private void seedNptReferentials() {
        createEntite("ENAGEO", "ENAGEO (Entrepreneur)");
        createEntite("CLIENT", "Client (Sonatrach / Maître d'ouvrage)");
        createEntite("SOUS_TRAITANT", "Sous-traitant / Prestataire");
        createEntite("ADMIN", "Administrations & Autorités");
        createEntite("METEO", "Intempéries / Force Majeure");

        // Origine 1 : INTERNE
        CauseNpt interne = createCause("INT", "Interne", null);

        CauseNpt mec = createCause("INT-MEC", "Panne Mécanique", interne);
        createCause("MEC-APP", "Appareil de forage", mec);
        createCause("MEC-POMPE", "Pompe à boue", mec);
        createCause("MEC-CIRC", "Circuit de Boue", mec);
        createCause("MEC-COMP", "Compresseur", mec);
        createCause("MEC-GE", "Groupe Électrogène", mec);
        createCause("MEC-ADF", "Camion ADF", mec);
        createCause("MEC-CIT", "Camion citerne", mec);
        createCause("MEC-RETRO", "Rétro chargeur", mec);
        createCause("MEC-GRUE", "Grue", mec);

        CauseNpt garn = createCause("INT-GARN", "Garniture et matériels tubulaires de forage", interne);
        createCause("GARN-BACKUP", "Manque d'outils de forage backup", garn);
        createCause("GARN-TIGES", "Manque tiges / masse-tiges de forage", garn);
        createCause("GARN-CREP", "Manque crépines / tubages", garn);
        createCause("GARN-RACC", "Manque raccords / porte-outil / aléseur de forage", garn);

        CauseNpt stock = createCause("INT-STOCK", "Rupture de Stock & Consommables", interne);
        createCause("STK-PDR", "Rupture pièces de rechange (PDR)", stock);
        createCause("STK-BENT", "Rupture stock bentonite", stock);
        createCause("STK-CIM", "Rupture stock ciment", stock);
        createCause("STK-GRAV", "Rupture gravier siliceux", stock);
        createCause("STK-GAS", "Rupture de gasoil", stock);
        createCause("STK-HUILE", "Rupture d'huile / graisses", stock);
        createCause("STK-BOUE", "Rupture produits de boue", stock);

        CauseNpt rh = createCause("INT-RH", "Ressources Humaines", interne);
        createCause("RH-REFUS", "Refus de travailler", rh);
        createCause("RH-MAL", "Maladie d'un élément du personnel", rh);
        createCause("RH-EFF", "Manque d'effectif", rh);

        CauseNpt inst = createCause("INT-INST", "Instrumentation", interne);
        createCause("INST-CHUTE", "Chute d'objet / tige dans le puits", inst);
        createCause("INST-COINC", "Coincement", inst);
        createCause("INST-REPECH", "Opération de repêchage", inst);

        CauseNpt trans = createCause("INT-TRANS", "Moyens de transport et de manutention", interne);
        createCause("TR-PORTE", "Retard dans la mise à disposition du porte-engin pour les opérations de DTM", trans);
        createCause("TR-SOLO", "Retard dans la mise à disposition du solo tracteur pour les opérations de DTM", trans);
        createCause("TR-MANUT", "Retard dans la mise à disposition de moyens de manutention (camion grue) pour les opérations de DTM", trans);
        createCause("TR-PLAT", "Retard dans la mise à disposition des camions plateaux pour les opérations de DTM", trans);
        createCause("TR-GRUE", "Indisponibilité de la Grue", trans);
        createCause("TR-RETRO", "Indisponibilité du Rétro-chargeur", trans);
        createCause("TR-ACHEM", "Manque de moyens pour l'acheminement du matériels ou fournitures", trans);

        CauseNpt gc = createCause("INT-GC", "Travaux génie civil", interne);
        createCause("GC-BASSIN", "Éboulement des bassins", gc);
        createCause("GC-PLAT", "Fissuration ou endommagement du plateforme", gc);

        CauseNpt prest = createCause("INT-PREST", "Prestation", interne);
        createCause("PREST-RET", "Indisponibilité / retard du prestataire", prest);

        CauseNpt sec = createCause("INT-SEC", "Dispositif de sécurité", interne);
        createCause("SEC-RET", "Retard dans l'installation du dispositif de sécurité", sec);
        createCause("SEC-INC", "Incident lié à la sécurité", sec);

        // Origine 2 : EXTERNE
        CauseNpt externe = createCause("EXT", "Externe", null);

        CauseNpt attCli = createCause("EXT-CLI", "Attente & Instructions Client", externe);
        createCause("CLI-ARRET", "Arrêt / Suspension de chantier par le client", attCli);
        createCause("CLI-EMPL", "Attente confirmation de l'emplacement du point de forage", attCli);
        createCause("CLI-PROG", "Attente modification du programme de forage", attCli);
        createCause("CLI-GEOL", "Attente décision client sur problème géologique", attCli);

        CauseNpt fournCli = createCause("EXT-FOURN", "Fournitures & Services Client", externe);
        createCause("FC-TUB", "Retard livraison de tubage", fournCli);
        createCause("FC-POMP", "Retard livraison de la pompe immergée client", fournCli);

        CauseNpt admin = createCause("EXT-ADMIN", "Administrations & Autorités", externe);
        createCause("ADM-PERMIS", "Attente permis de travail", admin);
        createCause("ADM-ESC", "Attente autorisation / escorte militaire", admin);

        CauseNpt site = createCause("EXT-SITE", "Aménagement Site & Pistes", externe);
        createCause("SITE-PISTE", "Retard réfection piste d'accès (piste inaccessible)", site);
        createCause("SITE-TUF", "Retard préparation plateforme en tuf", site);

        CauseNpt meteo = createCause("EXT-METEO", "Intempéries", externe);
        createCause("MET-SABLE", "Tempête de sable majeure", meteo);
        createCause("MET-CHAL", "Chaleur extrême", meteo);
        createCause("MET-PLUIE", "Fortes pluies", meteo);
    }

    private void createEntite(String code, String libelle) {
        EntiteResponsable e = new EntiteResponsable();
        e.setCode(code);
        e.setLibelle(libelle);
        entiteRepo.save(e);
    }

    private CauseNpt createCause(String code, String libelle, CauseNpt parent) {
        CauseNpt c = new CauseNpt();
        c.setCode(code);
        c.setLibelle(libelle);
        c.setParent(parent);
        return causeNptRepo.save(c);
    }

    private List<Puits> seedWells() {
        // 4 completed historical wells around Hassi Messaoud (approx 31.68 N, 6.07 E)
        Puits p1 = createHistoricalWell("HMD-101", "Hassi Messaoud Nord", 31.710, 6.085, 2800, 44);
        addLitho(p1, 0, 110, "Quaternaire", NatureRoche.SABLE, "Sables superficiels meubles");
        addLitho(p1, 110, 480, "Mio-Pliocène", NatureRoche.ARGILE, "Argiles plastiques rouges");
        addLitho(p1, 480, 960, "Sénonien Carbonaté", NatureRoche.CALCAIRE, "Calcaires dolomitiques fracturés");
        addLitho(p1, 960, 1650, "Trias Salifère", NatureRoche.SEL, "Bancs de sel massif");
        addLitho(p1, 1650, 2350, "Trias Argilo-Gréseux", NatureRoche.GRES, "Grès réservoir à bonne porosité");
        addLitho(p1, 2350, 2800, "Cambrien Ra", NatureRoche.ROCHE, "Quartzites dures du socle");
        puitsRepo.save(p1);

        Puits p2 = createHistoricalWell("HMD-104", "Hassi Messaoud Centre", 31.695, 6.065, 2850, 49);
        addLitho(p2, 0, 130, "Quaternaire", NatureRoche.SABLE, "Dunes et sables grossiers");
        addLitho(p2, 130, 520, "Mio-Pliocène", NatureRoche.ARGILE, "Argiles silteuses avec gypse");
        addLitho(p2, 520, 1020, "Sénonien", NatureRoche.CALCAIRE, "Calcaires compacts, légères pertes");
        addLitho(p2, 1020, 1720, "Trias Salifère", NatureRoche.SEL, "Sel massif + anhydrite");
        addLitho(p2, 1720, 2410, "TAGI", NatureRoche.GRES, "Grès fins imprégnés");
        addLitho(p2, 2410, 2850, "Cambrien", NatureRoche.ROCHE, "Grès quartzitiques très durs");
        puitsRepo.save(p2);

        Puits p3 = createHistoricalWell("HMD-112", "Hassi Messaoud Est", 31.680, 6.110, 2760, 42);
        addLitho(p3, 0, 100, "Quaternaire", NatureRoche.SABLE, "Sables fins secs");
        addLitho(p3, 100, 460, "Mio-Pliocène", NatureRoche.ARGILE, "Argiles sableuses");
        addLitho(p3, 460, 940, "Sénonien", NatureRoche.CALCAIRE, "Calcaires bioclastiques");
        addLitho(p3, 940, 1600, "Lias / Trias", NatureRoche.SEL, "Évaporites et sel");
        addLitho(p3, 1600, 2300, "Trias Gréseux", NatureRoche.GRES, "Grès moyens productifs");
        addLitho(p3, 2300, 2760, "Socle Cambrien", NatureRoche.ROCHE, "Quartzite compacte");
        puitsRepo.save(p3);

        // Farther well so HMD-101, HMD-104, HMD-112 win the top-3 proximity ranking for HMD-205
        Puits p4 = createHistoricalWell("OMK-22", "Oued Mya", 31.350, 5.420, 3100, 58);
        addLitho(p4, 0, 200, "Surface", NatureRoche.SABLE, "Sable continental");
        addLitho(p4, 200, 3100, "Série profonde", NatureRoche.CALCAIRE, "Série carbonatée");
        puitsRepo.save(p4);

        // Target active well
        Puits active = new Puits();
        active.setNom("HMD-205");
        active.setBassin("Hassi Messaoud");
        active.setLatitude(31.692);
        active.setLongitude(6.078);
        active.setProfondeurCible(BigDecimal.valueOf(2800));
        active.setHistoriqueTermine(false);
        puitsRepo.save(active);

        return List.of(p1, p2, p3, p4, active);
    }

    private Puits createHistoricalWell(String nom, String bassin, double lat, double lon, int depth, int prodDays) {
        Puits p = new Puits();
        p.setNom(nom);
        p.setBassin(bassin);
        p.setLatitude(lat);
        p.setLongitude(lon);
        p.setProfondeurCible(BigDecimal.valueOf(depth));
        p.setHistoriqueTermine(true);
        p.setDureeProductionJours(prodDays);
        return p;
    }

    private void addLitho(Puits p, int de, int a, String etage, NatureRoche nature, String comment) {
        PuitsLithologieReference ref = new PuitsLithologieReference();
        ref.setPuits(p);
        ref.setProfondeurDe(BigDecimal.valueOf(de));
        ref.setProfondeurA(BigDecimal.valueOf(a));
        ref.setNomEtage(etage);
        ref.setNatureRoche(nature);
        ref.setCommentaire(comment);
        p.getLithologiesReference().add(ref);
    }

    private void seedDemoProject(Puits targetWell) {
        ExternalContrat c1 = contratPort.findImported().stream()
                .filter(c -> c.reference().equals("CTR-SH-2026-M01")).findFirst().orElseThrow();
        ExternalProgramme prog = programmePort.findImportedByContratId(c1.id()).stream()
                .filter(p -> p.code().equals("PRG-HMD-STD")).findFirst().orElseThrow();
        PhaseTemplate tpl = templateRepo.findAllByOrderByIdAsc().get(0);

        LocalDate start = LocalDate.now().minusDays(14);
        Projet projet = projetService.createProjetFromTemplate(
                "Projet Forage HMD-205",
                c1.id(),
                prog.id(),
                targetWell.getId(),
                tpl.getId(),
                start,
                start.plusDays(44),
                start,
                start.plusDays(40),
                "ODS-2026-HMD205"
        );

        Appareil rig4 = appareilRepo.findAllByOrderByNomAsc().stream()
                .filter(a -> a.getNom().equals("ENA-RIG-04")).findFirst().orElseThrow();
        projetService.assignAppareil(projet.getId(), rig4.getId(), start, start.plusDays(45), "Affectation initiale rig lourd");

        // Generate & validate Initial Fiche Technique
        FicheTechnique ftInit = ficheService.generateInitiale(projet.getId());
        ficheService.valider(ftInit.getId());

        // Refresh phases and devis services (associate initial services to demo phases)
        Projet reloaded = projetService.findById(projet.getId());
        ProjetPhase ph1 = reloaded.getPhases().stream()
                .filter(ph -> ph.getTypePhase().getCode().equals("DTM-CAMP")).findFirst().orElse(reloaded.getPhases().get(0));
        ProjetPhase ph2 = reloaded.getPhases().stream()
                .filter(ph -> ph.getTypePhase().getCode().equals("FOR-P1")).findFirst().orElse(reloaded.getPhases().get(1));
        ProjetPhase ph3 = reloaded.getPhases().stream()
                .filter(ph -> ph.getTypePhase().getCode().equals("FOR-P2")).findFirst().orElse(reloaded.getPhases().get(2));
        projetService.updatePhaseServices(reloaded.getId(), ph1.getId(), List.of("MOB-RIG"));
        projetService.updatePhaseServices(reloaded.getId(), ph2.getId(), List.of("FOR-26", "TUB-20", "BOUE-J"));
        projetService.updatePhaseServices(reloaded.getId(), ph3.getId(), List.of("FOR-12", "TUB-9", "BOUE-J", "STBY-H"));
        Devis devis = projetService.getActiveDevisForDate(projet.getId(), start);
        Long mobSrvId = devis.getServices().stream().filter(s -> s.getCode().equals("MOB-RIG")).findFirst().orElseThrow().getId();
        Long for26Id = devis.getServices().stream().filter(s -> s.getCode().equals("FOR-26")).findFirst().orElseThrow().getId();
        Long boueId = devis.getServices().stream().filter(s -> s.getCode().equals("BOUE-J")).findFirst().orElseThrow().getId();
        Long for12Id = devis.getServices().stream().filter(s -> s.getCode().equals("FOR-12")).findFirst().orElseThrow().getId();

        TypeOperation opForage = typeOpRepo.findAllByOrderByLibelleAsc().stream()
                .filter(t -> t.getCode().equals("FORAGE")).findFirst().orElseThrow();
        TypeOperation opTestBop = typeOpRepo.findAllByOrderByLibelleAsc().stream()
                .filter(t -> t.getCode().equals("TEST_BOP")).findFirst().orElseThrow();
        CauseNpt nptPompe = causeNptRepo.findAllByOrderByCodeAsc().stream()
                .filter(c -> c.getCode().equals("MEC-POMPE")).findFirst().orElseThrow();
        EntiteResponsable entEnageo = entiteRepo.findAllByOrderByCodeAsc().stream()
                .filter(e -> e.getCode().equals("ENAGEO")).findFirst().orElseThrow();

        // Day 1 RJ: Mobilisation (0m drilled -> lithology empty per HYP-05)
        RjFormDto d1 = new RjFormDto();
        d1.setProjetId(projet.getId());
        d1.setDateRapport(start);
        d1.setAppareilId(rig4.getId());
        d1.setRemarques("Fin montage mât et réception appareil sur plateforme HMD-205.");
        RjFormDto.PhaseEntry pe1 = new RjFormDto.PhaseEntry();
        pe1.setProjetPhaseId(ph1.getId());
        pe1.setPhaseTermineeCeJour(true);
        RjFormDto.ServiceEntry seMob = new RjFormDto.ServiceEntry();
        seMob.setDevisServiceId(mobSrvId);
        seMob.setQuantite("1");
        pe1.setServices(List.of(seMob));
        d1.setPhases(List.of(pe1));
        RjFormDto.OperationEntry oeBop = new RjFormDto.OperationEntry();
        oeBop.setTypeOperationId(opTestBop.getId());
        oeBop.setNomOperation("Test BOP avant démarrage");
        oeBop.setParametresJson("{\"pressionBasse\":\"20\",\"pressionHaute\":\"350\",\"resultat\":\"Conforme\"}");
        oeBop.setCommentaire("Test d'étanchéité validé par superviseur client.");
        d1.setOperations(List.of(oeBop));
        Rj rj1 = rjService.saveDraft(d1);
        rjService.validate(rj1.getId());

        // Day 2 RJ: Forage 26" (0 -> 120m Sable) + NPT 2.5h
        RjFormDto d2 = new RjFormDto();
        d2.setProjetId(projet.getId());
        d2.setDateRapport(start.plusDays(1));
        d2.setAppareilId(rig4.getId());
        d2.setRemarques("Démarrage forage 26\" dans les sables quaternaires.");
        RjFormDto.PhaseEntry pe2 = new RjFormDto.PhaseEntry();
        pe2.setProjetPhaseId(ph2.getId());
        RjFormDto.ServiceEntry seFor26 = new RjFormDto.ServiceEntry();
        seFor26.setDevisServiceId(for26Id);
        seFor26.setQuantite("120");
        RjFormDto.ServiceEntry seBoue = new RjFormDto.ServiceEntry();
        seBoue.setDevisServiceId(boueId);
        seBoue.setQuantite("1");
        pe2.setServices(List.of(seFor26, seBoue));
        d2.setPhases(List.of(pe2));
        RjFormDto.OperationEntry oeFor2 = new RjFormDto.OperationEntry();
        oeFor2.setTypeOperationId(opForage.getId());
        oeFor2.setNomOperation("Forage 26\" 0-120m");
        oeFor2.setParametresJson("{\"diametreOutil\":\"26\",\"wob\":\"8\",\"rpm\":\"95\",\"densiteBoue\":\"1.12\"}");
        oeFor2.setCommentaire("Avancement fluide sans pertes.");
        d2.setOperations(List.of(oeFor2));
        RjFormDto.LithologieEntry l2 = new RjFormDto.LithologieEntry();
        l2.setProfondeurDe("0");
        l2.setProfondeurA("120");
        l2.setNomEtage("Quaternaire");
        l2.setNatureRoche("SABLE");
        l2.setCommentaire("Sables fins jaunes");
        d2.setLithologies(List.of(l2));
        RjFormDto.NptEntry npt2 = new RjFormDto.NptEntry();
        npt2.setCauseNptId(nptPompe.getId());
        npt2.setEntiteResponsableId(entEnageo.getId());
        npt2.setDureeHeures("2.5");
        npt2.setCommentaire("Remplacement chemise pompe à boue #2");
        d2.setNpts(List.of(npt2));
        Rj rj2 = rjService.saveDraft(d2);
        rjService.validate(rj2.getId());

        // Day 3 RJ: Parallel phases (ph2 + ph3), Lithology 120->500m Argile & 500->980m Calcaire, Client Stand-by Imprevu 1 day
        RjFormDto d3 = new RjFormDto();
        d3.setProjetId(projet.getId());
        d3.setDateRapport(start.plusDays(2));
        d3.setAppareilId(rig4.getId());
        d3.setRemarques("Traversée argiles Mio-Pliocène puis calcaires Sénoniens. Stand-by client suite attente programme diagraphie.");
        RjFormDto.PhaseEntry pe2b = new RjFormDto.PhaseEntry();
        pe2b.setProjetPhaseId(ph2.getId());
        pe2b.setPhaseTermineeCeJour(true);
        RjFormDto.ServiceEntry seFor26b = new RjFormDto.ServiceEntry();
        seFor26b.setDevisServiceId(for26Id);
        seFor26b.setQuantite("380");
        pe2b.setServices(List.of(seFor26b));

        RjFormDto.PhaseEntry pe3 = new RjFormDto.PhaseEntry();
        pe3.setProjetPhaseId(ph3.getId());
        RjFormDto.ServiceEntry seFor12 = new RjFormDto.ServiceEntry();
        seFor12.setDevisServiceId(for12Id);
        seFor12.setQuantite("480");
        pe3.setServices(List.of(seFor12));
        d3.setPhases(List.of(pe2b, pe3));

        RjFormDto.LithologieEntry l3a = new RjFormDto.LithologieEntry();
        l3a.setProfondeurDe("120");
        l3a.setProfondeurA("500");
        l3a.setNomEtage("Mio-Pliocène");
        l3a.setNatureRoche("ARGILE");
        l3a.setCommentaire("Argiles compactes");
        RjFormDto.LithologieEntry l3b = new RjFormDto.LithologieEntry();
        l3b.setProfondeurDe("500");
        l3b.setProfondeurA("980");
        l3b.setNomEtage("Sénonien");
        l3b.setNatureRoche("CALCAIRE");
        l3b.setCommentaire("Calcaires dolomitiques");
        d3.setLithologies(List.of(l3a, l3b));

        RjFormDto.ImprevuEntry imp3 = new RjFormDto.ImprevuEntry();
        imp3.setTypeImprevu("Stand-by Client (Attente décision diagraphie)");
        imp3.setDureeHeures("6");
        imp3.setJoursImpactDelai(1);
        imp3.setResponsable("Sonatrach (Client)");
        imp3.setAffecteDateFin(true);
        imp3.setCommentaire("Arrêt demandé par représentant client avant entrée dans le Trias Salifère.");
        d3.setImprevus(List.of(imp3));

        Rj rj3 = rjService.saveDraft(d3);
        rjService.validate(rj3.getId());

        // Day 4 Draft RJ ready for editing/demo
        RjFormDto d4 = new RjFormDto();
        d4.setProjetId(projet.getId());
        d4.setDateRapport(start.plusDays(3));
        d4.setAppareilId(rig4.getId());
        d4.setRemarques("Brouillon en cours de saisie par le Chef de Chantier.");
        RjFormDto.PhaseEntry pe3b = new RjFormDto.PhaseEntry();
        pe3b.setProjetPhaseId(ph3.getId());
        RjFormDto.ServiceEntry seFor12b = new RjFormDto.ServiceEntry();
        seFor12b.setDevisServiceId(for12Id);
        seFor12b.setQuantite("220");
        pe3b.setServices(List.of(seFor12b));
        d4.setPhases(List.of(pe3b));
        RjFormDto.LithologieEntry l4 = new RjFormDto.LithologieEntry();
        l4.setProfondeurDe("980");
        l4.setProfondeurA("1200");
        l4.setNomEtage("Trias Salifère");
        l4.setNatureRoche("SEL");
        l4.setCommentaire("Toit du sel traversé");
        d4.setLithologies(List.of(l4));
        rjService.saveDraft(d4);

        // Generate a Draft Monthly Attachement preview so Facturation tab has live demo data
        attachementService.generate(projet.getId(), TypeAttachement.MENSUEL, YearMonth.from(start));
    }
}
