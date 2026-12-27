package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Rj;
import com.enageo.sgpf.domain.enums.StatutRj;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RjRepository extends JpaRepository<Rj, Long> {
    List<Rj> findByProjetIdOrderByDateRapportAsc(Long projetId);
    List<Rj> findByProjetIdOrderByDateRapportDesc(Long projetId);
    List<Rj> findByProjetIdAndStatutOrderByDateRapportAsc(Long projetId, StatutRj statut);
    Optional<Rj> findByProjetIdAndDateRapport(Long projetId, LocalDate dateRapport);
    boolean existsByProjetIdAndStatut(Long projetId, StatutRj statut);
    boolean existsByProjetIdAndDateRapportGreaterThanAndStatut(Long projetId, LocalDate dateRapport, StatutRj statut);
    List<Rj> findByProjetIdAndDateRapportBetweenOrderByDateRapportAsc(Long projetId, LocalDate debut, LocalDate fin);
}
