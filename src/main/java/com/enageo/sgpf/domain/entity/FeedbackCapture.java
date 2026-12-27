package com.enageo.sgpf.domain.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "feedback_capture")
public class FeedbackCapture {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "feedback_seq")
    @SequenceGenerator(name = "feedback_seq", sequenceName = "SEQ_FEEDBACK_CAPTURE", allocationSize = 1)
    private Long id;

    @Column(name = "page_url", nullable = false, length = 300)
    private String pageUrl;

    @Column(name = "page_title", length = 200)
    private String pageTitle;

    @Column(name = "auteur_nom", length = 120)
    private String auteurNom;

    @Column(name = "role_code", length = 40)
    private String roleCode;

    @Column(name = "role_label", length = 80)
    private String roleLabel;

    @Column(nullable = false, length = 40)
    private String categorie;

    @Column(nullable = false, length = 20)
    private String priorite;

    @Column(nullable = false, length = 20)
    private String statut;

    @Column(length = 2000)
    private String commentaire;

    @Column(name = "notes_text", length = 4000)
    private String notesText;

    @Column(nullable = false, length = 200)
    private String filename;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "image_data", nullable = false)
    private byte[] imageData;

    @Column(name = "image_size")
    private Long imageSize;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPageUrl() { return pageUrl; }
    public void setPageUrl(String pageUrl) { this.pageUrl = pageUrl; }

    public String getPageTitle() { return pageTitle; }
    public void setPageTitle(String pageTitle) { this.pageTitle = pageTitle; }

    public String getAuteurNom() { return auteurNom; }
    public void setAuteurNom(String auteurNom) { this.auteurNom = auteurNom; }

    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }

    public String getRoleLabel() { return roleLabel; }
    public void setRoleLabel(String roleLabel) { this.roleLabel = roleLabel; }

    public String getCategorie() { return categorie; }
    public void setCategorie(String categorie) { this.categorie = categorie; }

    public String getPriorite() { return priorite; }
    public void setPriorite(String priorite) { this.priorite = priorite; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public String getNotesText() { return notesText; }
    public void setNotesText(String notesText) { this.notesText = notesText; }

    public String getFilename() { return filename; }
    public void setFilename(String filename) { this.filename = filename; }

    public byte[] getImageData() { return imageData; }
    public void setImageData(byte[] imageData) { this.imageData = imageData; }

    public Long getImageSize() { return imageSize; }
    public void setImageSize(Long imageSize) { this.imageSize = imageSize; }

    public LocalDateTime getDateCreation() { return dateCreation; }
    public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }
}
