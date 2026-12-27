package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Ods;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OdsRepository extends JpaRepository<Ods, Long> {
    Optional<Ods> findByProjetId(Long projetId);
}
