package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.ProjetPhase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjetPhaseRepository extends JpaRepository<ProjetPhase, Long> {
    List<ProjetPhase> findByProjetIdOrderByOrdreAsc(Long projetId);
}
