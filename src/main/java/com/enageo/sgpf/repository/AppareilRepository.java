package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Appareil;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface AppareilRepository extends JpaRepository<Appareil, Long> {
    List<Appareil> findAllByOrderByNomAsc();
}
