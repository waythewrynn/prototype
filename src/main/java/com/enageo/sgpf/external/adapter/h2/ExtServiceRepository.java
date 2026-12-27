package com.enageo.sgpf.external.adapter.h2;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ExtServiceRepository extends JpaRepository<ExtServiceEntity, Long> {
    List<ExtServiceEntity> findByProgrammeIdOrderByCodeAsc(Long programmeId);
    Optional<ExtServiceEntity> findByProgrammeIdAndCode(Long programmeId, String code);
    List<ExtServiceEntity> findByCode(String code);
}
