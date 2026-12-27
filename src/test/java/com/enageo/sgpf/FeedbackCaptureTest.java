package com.enageo.sgpf;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FeedbackCaptureTest {

    @Autowired
    private MockMvc mockMvc;

    private static final byte[] TINY_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte) 0xC4, (byte) 0x89,
            0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
            0x78, (byte) 0x9C, 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
            0x0D, 0x0A, 0x2D, (byte) 0xB4,
            0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
            (byte) 0xAE, 0x42, 0x60, (byte) 0x82
    };

    @Test
    void fullFeedbackWorkflowUploadViewStatusZipAndDelete() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "image",
                "capture-dashboard.png",
                MediaType.IMAGE_PNG_VALUE,
                TINY_PNG
        );

        MvcResult createRes = mockMvc.perform(multipart("/api/v1/feedback")
                        .file(file)
                        .param("filename", "feedback-sgpf-dashboard-test.png")
                        .param("pageUrl", "/dashboard")
                        .param("pageTitle", "Monitoring & Dashboard")
                        .param("categorie", "BUG")
                        .param("priorite", "HAUTE")
                        .param("commentaire", "Bouton filtre peu visible")
                        .param("notesText", "Repère #1 : Agrandir le bouton"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.filename").value("feedback-sgpf-dashboard-test.png"))
                .andReturn();

        String json = createRes.getResponse().getContentAsString();
        String idStr = json.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1");
        long id = Long.parseLong(idStr);

        // Fetch PNG inline
        byte[] fetchedBytes = mockMvc.perform(get("/api/v1/feedback/" + id + "/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        assertArrayEquals(TINY_PNG, fetchedBytes);

        // Render /feedback web page
        mockMvc.perform(get("/feedback"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bouton filtre peu visible")))
                .andExpect(content().string(containsString("/dashboard")));

        // Update status to RESOLU
        mockMvc.perform(post("/feedback/" + id + "/statut")
                        .param("statut", "RESOLU"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/feedback"));

        // Export ZIP and verify entries
        byte[] zipBytes = mockMvc.perform(get("/api/v1/feedback/export-zip"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/zip")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        Set<String> entryNames = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryNames.add(entry.getName());
                assertTrue(zis.readAllBytes().length > 0, "ZIP entry should be non-empty: " + entry.getName());
            }
        }
        assertTrue(entryNames.contains("resume-feedback.md"));
        assertTrue(entryNames.contains("resume-feedback.csv"));
        assertTrue(entryNames.contains("captures/" + id + "-feedback-sgpf-dashboard-test.png"));

        // Delete capture
        mockMvc.perform(post("/feedback/" + id + "/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/feedback"));
    }
}
