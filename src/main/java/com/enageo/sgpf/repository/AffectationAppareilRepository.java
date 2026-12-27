package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.AffectationAppareil;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface AffectationAppareilRepository extends JpaRepository<AffectationAppareil, Long> {
    List<AffectationAppareil> findByProjetIdOrderByDateDebutAsc(Long projetId);
    List<AffectationAppareil> findByAppareilIdAndDateDebutLessThanEqualAndDateFinGreaterThanEqual(
            Long appareilId, LocalDate fin, LocalDate debut);
}
