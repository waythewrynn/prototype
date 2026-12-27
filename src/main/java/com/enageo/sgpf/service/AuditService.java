package com.enageo.sgpf.service;

import com.enageo.sgpf.config.RoleContext;
import com.enageo.sgpf.domain.entity.JournalAudit;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import com.enageo.sgpf.repository.JournalAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class AuditService {

    private final JournalAuditRepository auditRepo;
    private final RoleContext roleContext;

    public AuditService(JournalAuditRepository auditRepo, RoleContext roleContext) {
        this.auditRepo = auditRepo;
        this.roleContext = roleContext;
    }

    @Transactional
    public void log(String action, String entiteType, Long entiteId, Long projetId, String motif, String detailsJson) {
        String user = "system";
        RoleUtilisateur role = RoleUtilisateur.DIRECTEUR;
        try {
            if (roleContext != null && roleContext.getActiveUsername() != null) {
                user = roleContext.getActiveUsername();
                role = roleContext.getActiveRole();
            }
        } catch (Exception ignored) {
            // Outside HTTP request scope (e.g., DataInitializer or tests)
        }
        JournalAudit entry = new JournalAudit();
        entry.setAction(action);
        entry.setEntiteType(entiteType);
        entry.setEntiteId(entiteId);
        entry.setProjetId(projetId);
        entry.setUtilisateur(user);
        entry.setRole(role);
        entry.setDateAction(LocalDateTime.now());
        entry.setMotif(motif);
        entry.setDetailsJson(detailsJson);
        auditRepo.save(entry);
    }
}
