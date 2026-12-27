package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.JournalAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface JournalAuditRepository extends JpaRepository<JournalAudit, Long> {
    List<JournalAudit> findByProjetIdOrderByDateActionDesc(Long projetId);
    List<JournalAudit> findTop50ByOrderByDateActionDesc();
}
