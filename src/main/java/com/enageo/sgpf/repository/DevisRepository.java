package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Devis;
import com.enageo.sgpf.domain.enums.StatutDevis;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DevisRepository extends JpaRepository<Devis, Long> {
    List<Devis> findByProjetIdOrderByVersionDesc(Long projetId);
    Optional<Devis> findFirstByProjetIdAndStatutOrderByVersionDesc(Long projetId, StatutDevis statut);
}
