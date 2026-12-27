package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Projet;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ProjetRepository extends JpaRepository<Projet, Long> {
    List<Projet> findAllByOrderByIdDesc();
    List<Projet> findByExternalContratIdOrderByIdDesc(Long externalContratId);
}
