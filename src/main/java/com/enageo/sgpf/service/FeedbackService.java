package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.FeedbackCapture;
import com.enageo.sgpf.repository.FeedbackCaptureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class FeedbackService {

    private static final Set<String> VALID_CATEGORIES = Set.of("BUG", "AMELIORATION_UI", "REGLE_METIER", "QUESTION");
    private static final Set<String> VALID_PRIORITIES = Set.of("BASSE", "NORMALE", "HAUTE");
    private static final Set<String> VALID_STATUTS = Set.of("OUVERT", "EN_COURS", "RESOLU");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final FeedbackCaptureRepository repo;

    public FeedbackService(FeedbackCaptureRepository repo) {
        this.repo = repo;
    }

    @Transactional
    public FeedbackCapture create(
            byte[] pngBytes,
            String filename,
            String pageUrl,
            String pageTitle,
            String auteurNom,
            String roleCode,
            String roleLabel,
            String categorie,
            String priorite,
            String commentaire,
            String notesText) {
        if (pngBytes == null || pngBytes.length == 0) {
            throw new IllegalArgumentException("La capture d'écran PNG est vide.");
        }

        FeedbackCapture entity = new FeedbackCapture();
        entity.setImageData(pngBytes);
        entity.setImageSize((long) pngBytes.length);
        entity.setFilename(sanitizeFilename(filename));
        entity.setPageUrl(truncate(nonBlankOr(pageUrl, "/"), 300));
        entity.setPageTitle(truncate(trimToNull(pageTitle), 200));
        entity.setAuteurNom(truncate(trimToNull(auteurNom), 120));
        entity.setRoleCode(truncate(trimToNull(roleCode), 40));
        entity.setRoleLabel(truncate(trimToNull(roleLabel), 80));
        entity.setCategorie(normalizeEnum(categorie, VALID_CATEGORIES, "AMELIORATION_UI"));
        entity.setPriorite(normalizeEnum(priorite, VALID_PRIORITIES, "NORMALE"));
        entity.setStatut("OUVERT");
        entity.setCommentaire(truncate(trimToNull(commentaire), 2000));
        entity.setNotesText(truncate(trimToNull(notesText), 4000));
        entity.setDateCreation(LocalDateTime.now());
        return repo.save(entity);
    }

    @Transactional(readOnly = true)
    public List<FeedbackCapture> findAll() {
        return repo.findAllByOrderByDateCreationDesc();
    }

    @Transactional(readOnly = true)
    public List<FeedbackCapture> findFiltered(String categorie, String statut) {
        String catFilter = trimToNull(categorie);
        String statFilter = trimToNull(statut);
        return repo.findAllByOrderByDateCreationDesc().stream()
                .filter(f -> catFilter == null || catFilter.equalsIgnoreCase(f.getCategorie()))
                .filter(f -> statFilter == null || statFilter.equalsIgnoreCase(f.getStatut()))
                .toList();
    }

    @Transactional(readOnly = true)
    public FeedbackCapture findById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Capture de feedback introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public byte[] getImageBytes(Long id) {
        FeedbackCapture fc = findById(id);
        return fc.getImageData();
    }

    @Transactional
    public FeedbackCapture updateStatut(Long id, String statut) {
        String normalized = normalizeEnum(statut, VALID_STATUTS, null);
        if (normalized == null) {
            throw new IllegalArgumentException("Statut invalide : " + statut);
        }
        FeedbackCapture fc = findById(id);
        fc.setStatut(normalized);
        return repo.save(fc);
    }

    @Transactional
    public void delete(Long id) {
        if (!repo.existsById(id)) {
            throw new IllegalArgumentException("Capture de feedback introuvable : " + id);
        }
        repo.deleteById(id);
    }

    @Transactional(readOnly = true)
    public void writeZipExport(OutputStream out) throws IOException {
        List<FeedbackCapture> items = repo.findAllByOrderByDateCreationDesc();

        StringBuilder md = new StringBuilder();
        md.append("# Journal Feedback Prototype — E.NA.GEO SGPF\n\n");
        md.append("Total des captures : **").append(items.size()).append("**\n\n");

        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF');
        csv.append("ID;Date;Statut;Categorie;Priorite;Role;Auteur;Page;Titre;Commentaire;Notes;Fichier\r\n");

        try (ZipOutputStream zos = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (FeedbackCapture f : items) {
                String entryFile = "captures/" + f.getId() + "-" + sanitizeFilename(f.getFilename());
                String dateStr = f.getDateCreation() != null ? TS_FMT.format(f.getDateCreation()) : "";

                md.append("## #").append(f.getId()).append(" — ")
                        .append(categoryLabel(f.getCategorie())).append(" (")
                        .append(priorityLabel(f.getPriorite())).append(" / ")
                        .append(statusLabel(f.getStatut())).append(")\n");
                md.append("- **Date :** ").append(dateStr).append('\n');
                md.append("- **Page :** `").append(nonBlankOr(f.getPageUrl(), "/")).append('`');
                if (f.getPageTitle() != null) {
                    md.append(" — ").append(f.getPageTitle());
                }
                md.append('\n');
                md.append("- **Profil :** ").append(nonBlankOr(f.getRoleLabel(), "-"));
                if (f.getAuteurNom() != null) {
                    md.append(" (").append(f.getAuteurNom()).append(')');
                }
                md.append('\n');
                md.append("- **Capture :** `").append(entryFile).append("`\n");
                if (f.getCommentaire() != null) {
                    md.append("- **Commentaire :** ").append(f.getCommentaire().replace("\n", "  \n  ")).append('\n');
                }
                if (f.getNotesText() != null) {
                    md.append("- **Annotations extraites :**\n\n```\n").append(f.getNotesText()).append("\n```\n");
                }
                md.append("\n---\n\n");

                csv.append(f.getId()).append(';')
                        .append(csvCell(dateStr)).append(';')
                        .append(csvCell(f.getStatut())).append(';')
                        .append(csvCell(f.getCategorie())).append(';')
                        .append(csvCell(f.getPriorite())).append(';')
                        .append(csvCell(f.getRoleLabel())).append(';')
                        .append(csvCell(f.getAuteurNom())).append(';')
                        .append(csvCell(f.getPageUrl())).append(';')
                        .append(csvCell(f.getPageTitle())).append(';')
                        .append(csvCell(f.getCommentaire())).append(';')
                        .append(csvCell(f.getNotesText())).append(';')
                        .append(csvCell(entryFile)).append("\r\n");

                byte[] img = f.getImageData();
                if (img != null && img.length > 0) {
                    zos.putNextEntry(new ZipEntry(entryFile));
                    zos.write(img);
                    zos.closeEntry();
                }
            }

            zos.putNextEntry(new ZipEntry("resume-feedback.md"));
            zos.write(md.toString().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("resume-feedback.csv"));
            zos.write(csv.toString().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
    }

    public static String sanitizeFilename(String raw) {
        String base = trimToNull(raw);
        if (base == null) {
            base = "feedback-sgpf.png";
        }
        base = base.replace('\\', '/');
        int slash = base.lastIndexOf('/');
        if (slash >= 0) {
            base = base.substring(slash + 1);
        }
        base = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (base.isEmpty() || ".".equals(base) || "..".equals(base)) {
            base = "feedback-sgpf.png";
        }
        if (!base.toLowerCase().endsWith(".png")) {
            base = base + ".png";
        }
        return truncate(base, 180);
    }

    private static String normalizeEnum(String val, Set<String> allowed, String fallback) {
        String s = trimToNull(val);
        if (s == null) return fallback;
        String upper = s.toUpperCase();
        return allowed.contains(upper) ? upper : fallback;
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String nonBlankOr(String s, String fallback) {
        String t = trimToNull(s);
        return t != null ? t : fallback;
    }

    private static String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) return s;
        return s.substring(0, maxLen);
    }

    private static String csvCell(String val) {
        if (val == null) return "\"\"";
        String escaped = val.replace("\"", "\"\"").replace("\r", " ").replace("\n", " | ");
        return "\"" + escaped + "\"";
    }

    private static String categoryLabel(String c) {
        return switch (nonBlankOr(c, "")) {
            case "BUG" -> "Bug";
            case "REGLE_METIER" -> "Règle métier";
            case "QUESTION" -> "Question";
            default -> "Amélioration UI";
        };
    }

    private static String priorityLabel(String p) {
        return switch (nonBlankOr(p, "")) {
            case "HAUTE" -> "Haute";
            case "BASSE" -> "Basse";
            default -> "Normale";
        };
    }

    private static String statusLabel(String s) {
        return switch (nonBlankOr(s, "")) {
            case "EN_COURS" -> "En cours";
            case "RESOLU" -> "Résolu";
            default -> "Ouvert";
        };
    }
}
