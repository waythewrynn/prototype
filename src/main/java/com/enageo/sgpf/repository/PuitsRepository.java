package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Puits;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PuitsRepository extends JpaRepository<Puits, Long> {
    List<Puits> findByHistoriqueTermineTrueOrderByNomAsc();
    List<Puits> findAllByOrderByNomAsc();
}
