package com.enageo.sgpf.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class RjFormDto {
    private Long id;
    private Long projetId;
    private LocalDate dateRapport;
    private Long appareilId;
    private String clotureType = "AUCUNE";
    private String motifCloture;
    private String remarques;

    private List<PhaseEntry> phases = new ArrayList<>();
    private List<OperationEntry> operations = new ArrayList<>();
    private List<LithologieEntry> lithologies = new ArrayList<>();
    private List<NptEntry> npts = new ArrayList<>();
    private List<ImprevuEntry> imprevus = new ArrayList<>();

    public static class PhaseEntry {
        private Long projetPhaseId;
        private boolean phaseTermineeCeJour;
        private List<ServiceEntry> services = new ArrayList<>();

        public Long getProjetPhaseId() { return projetPhaseId; }
        public void setProjetPhaseId(Long projetPhaseId) { this.projetPhaseId = projetPhaseId; }
        public boolean isPhaseTermineeCeJour() { return phaseTermineeCeJour; }
        public void setPhaseTermineeCeJour(boolean phaseTermineeCeJour) { this.phaseTermineeCeJour = phaseTermineeCeJour; }
        public List<ServiceEntry> getServices() { return services; }
        public void setServices(List<ServiceEntry> services) { this.services = services; }
    }

    public static class ServiceEntry {
        private Long devisServiceId;
        private String quantite;

        public Long getDevisServiceId() { return devisServiceId; }
        public void setDevisServiceId(Long devisServiceId) { this.devisServiceId = devisServiceId; }
        public String getQuantite() { return quantite; }
        public void setQuantite(String quantite) { this.quantite = quantite; }
    }

    public static class OperationEntry {
        private Long typeOperationId;
        private String nomOperation;
        private String parametresJson;
        private String commentaire;

        public Long getTypeOperationId() { return typeOperationId; }
        public void setTypeOperationId(Long typeOperationId) { this.typeOperationId = typeOperationId; }
        public String getNomOperation() { return nomOperation; }
        public void setNomOperation(String nomOperation) { this.nomOperation = nomOperation; }
        public String getParametresJson() { return parametresJson; }
        public void setParametresJson(String parametresJson) { this.parametresJson = parametresJson; }
        public String getCommentaire() { return commentaire; }
        public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
    }

    public static class LithologieEntry {
        private String profondeurDe;
        private String profondeurA;
        private String nomEtage;
        private String natureRoche;
        private String commentaire;

        public String getProfondeurDe() { return profondeurDe; }
        public void setProfondeurDe(String profondeurDe) { this.profondeurDe = profondeurDe; }
        public String getProfondeurA() { return profondeurA; }
        public void setProfondeurA(String profondeurA) { this.profondeurA = profondeurA; }
        public String getNomEtage() { return nomEtage; }
        public void setNomEtage(String nomEtage) { this.nomEtage = nomEtage; }
        public String getNatureRoche() { return natureRoche; }
        public void setNatureRoche(String natureRoche) { this.natureRoche = natureRoche; }
        public String getCommentaire() { return commentaire; }
        public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
    }

    public static class NptEntry {
        private Long causeNptId;
        private Long entiteResponsableId;
        private String dureeHeures;
        private String commentaire;

        public Long getCauseNptId() { return causeNptId; }
        public void setCauseNptId(Long causeNptId) { this.causeNptId = causeNptId; }
        public Long getEntiteResponsableId() { return entiteResponsableId; }
        public void setEntiteResponsableId(Long entiteResponsableId) { this.entiteResponsableId = entiteResponsableId; }
        public String getDureeHeures() { return dureeHeures; }
        public void setDureeHeures(String dureeHeures) { this.dureeHeures = dureeHeures; }
        public String getCommentaire() { return commentaire; }
        public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
    }

    public static class ImprevuEntry {
        private String typeImprevu;
        private String dureeHeures;
        private Integer joursImpactDelai = 0;
        private String responsable;
        private boolean affecteDateFin = true;
        private String commentaire;

        public String getTypeImprevu() { return typeImprevu; }
        public void setTypeImprevu(String typeImprevu) { this.typeImprevu = typeImprevu; }
        public String getDureeHeures() { return dureeHeures; }
        public void setDureeHeures(String dureeHeures) { this.dureeHeures = dureeHeures; }
        public Integer getJoursImpactDelai() { return joursImpactDelai; }
        public void setJoursImpactDelai(Integer joursImpactDelai) { this.joursImpactDelai = joursImpactDelai; }
        public String getResponsable() { return responsable; }
        public void setResponsable(String responsable) { this.responsable = responsable; }
        public boolean isAffecteDateFin() { return affecteDateFin; }
        public void setAffecteDateFin(boolean affecteDateFin) { this.affecteDateFin = affecteDateFin; }
        public String getCommentaire() { return commentaire; }
        public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getProjetId() { return projetId; }
    public void setProjetId(Long projetId) { this.projetId = projetId; }
    public LocalDate getDateRapport() { return dateRapport; }
    public void setDateRapport(LocalDate dateRapport) { this.dateRapport = dateRapport; }
    public Long getAppareilId() { return appareilId; }
    public void setAppareilId(Long appareilId) { this.appareilId = appareilId; }
    public String getClotureType() { return clotureType; }
    public void setClotureType(String clotureType) { this.clotureType = clotureType; }
    public String getMotifCloture() { return motifCloture; }
    public void setMotifCloture(String motifCloture) { this.motifCloture = motifCloture; }
    public String getRemarques() { return remarques; }
    public void setRemarques(String remarques) { this.remarques = remarques; }
    public List<PhaseEntry> getPhases() { return phases; }
    public void setPhases(List<PhaseEntry> phases) { this.phases = phases; }
    public List<OperationEntry> getOperations() { return operations; }
    public void setOperations(List<OperationEntry> operations) { this.operations = operations; }
    public List<LithologieEntry> getLithologies() { return lithologies; }
    public void setLithologies(List<LithologieEntry> lithologies) { this.lithologies = lithologies; }
    public List<NptEntry> getNpts() { return npts; }
    public void setNpts(List<NptEntry> npts) { this.npts = npts; }
    public List<ImprevuEntry> getImprevus() { return imprevus; }
    public void setImprevus(List<ImprevuEntry> imprevus) { this.imprevus = imprevus; }
}
