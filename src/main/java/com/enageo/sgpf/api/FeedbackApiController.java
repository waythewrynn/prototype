package com.enageo.sgpf.api;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.FeedbackCapture;
import com.enageo.sgpf.service.FeedbackService;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/feedback")
public class FeedbackApiController {

    private static final DateTimeFormatter ZIP_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm");

    private final FeedbackService feedbackService;
    private final RoleContext roleContext;

    public FeedbackApiController(FeedbackService feedbackService, RoleContext roleContext) {
        this.feedbackService = feedbackService;
        this.roleContext = roleContext;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submit(
            @RequestParam("image") MultipartFile image,
            @RequestParam(required = false) String filename,
            @RequestParam(required = false) String pageUrl,
            @RequestParam(required = false) String pageTitle,
            @RequestParam(required = false) String auteurNom,
            @RequestParam(required = false) String roleCode,
            @RequestParam(required = false) String roleLabel,
            @RequestParam(required = false) String categorie,
            @RequestParam(required = false) String priorite,
            @RequestParam(required = false) String commentaire,
            @RequestParam(required = false) String notesText) throws IOException {

        if (image == null || image.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Image PNG requise."));
        }

        String effectiveAuteur = isBlank(auteurNom) ? roleContext.getActiveNomComplet() : auteurNom;
        String effectiveRoleCode = isBlank(roleCode) && roleContext.getActiveRole() != null
                ? roleContext.getActiveRole().name() : roleCode;
        String effectiveRoleLabel = isBlank(roleLabel) && roleContext.getActiveRole() != null
                ? roleContext.getActiveRole().getLabel() : roleLabel;
        String effectiveFilename = isBlank(filename) ? image.getOriginalFilename() : filename;

        FeedbackCapture saved = feedbackService.create(
                image.getBytes(),
                effectiveFilename,
                pageUrl,
                pageTitle,
                effectiveAuteur,
                effectiveRoleCode,
                effectiveRoleLabel,
                categorie,
                priorite,
                commentaire,
                notesText
        );

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", saved.getId());
        body.put("filename", saved.getFilename());
        body.put("dateCreation", saved.getDateCreation());
        body.put("viewUrl", "/feedback");
        body.put("imageUrl", "/api/v1/feedback/" + saved.getId() + "/image");
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> viewImage(@PathVariable Long id) {
        FeedbackCapture fc = feedbackService.findById(id);
        byte[] data = feedbackService.getImageBytes(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setContentDisposition(ContentDisposition.inline()
                .filename(FeedbackService.sanitizeFilename(fc.getFilename()), StandardCharsets.UTF_8)
                .build());
        headers.setCacheControl(CacheControl.noCache());
        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadImage(@PathVariable Long id) {
        FeedbackCapture fc = feedbackService.findById(id);
        byte[] data = feedbackService.getImageBytes(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.IMAGE_PNG);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(FeedbackService.sanitizeFilename(fc.getFilename()), StandardCharsets.UTF_8)
                .build());
        return new ResponseEntity<>(data, headers, HttpStatus.OK);
    }

    @GetMapping("/export-zip")
    public ResponseEntity<byte[]> exportZip() throws IOException {
        String zipName = "sgpf-feedback-export-" + ZIP_FMT.format(LocalDateTime.now()) + ".zip";
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        feedbackService.writeZipExport(baos);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/zip"));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(zipName, StandardCharsets.UTF_8)
                .build());
        return new ResponseEntity<>(baos.toByteArray(), headers, HttpStatus.OK);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
