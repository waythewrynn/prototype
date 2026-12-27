package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.PhaseTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PhaseTemplateRepository extends JpaRepository<PhaseTemplate, Long> {
    List<PhaseTemplate> findAllByOrderByIdAsc();
}
