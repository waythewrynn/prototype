package com.enageo.sgpf.external.adapter.h2;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExtProgrammeRepository extends JpaRepository<ExtProgrammeEntity, Long> {
    List<ExtProgrammeEntity> findByContratIdOrderByCodeAsc(Long contratId);
    List<ExtProgrammeEntity> findByContratIdAndImportedInSgpfTrueOrderByCodeAsc(Long contratId);
    List<ExtProgrammeEntity> findByContratIdAndImportedInSgpfFalseOrderByCodeAsc(Long contratId);
}
