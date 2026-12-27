package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.DevisService;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DevisServiceRepository extends JpaRepository<DevisService, Long> {
    List<DevisService> findByDevisIdAndActifTrueOrderByCodeAsc(Long devisId);
    Optional<DevisService> findByDevisIdAndCode(Long devisId, String code);
}
