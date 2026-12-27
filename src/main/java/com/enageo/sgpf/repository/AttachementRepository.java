package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Attachement;
import com.enageo.sgpf.domain.enums.StatutAttachement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface AttachementRepository extends JpaRepository<Attachement, Long> {
    List<Attachement> findAllByOrderByIdDesc();
    List<Attachement> findByProjetIdOrderByPeriodeDebutDescRevisionDesc(Long projetId);
    List<Attachement> findByProjetIdAndStatutIn(Long projetId, List<StatutAttachement> statuts);
    List<Attachement> findByProjetIdAndPeriodeDebutLessThanEqualAndPeriodeFinGreaterThanEqual(
            Long projetId, LocalDate date1, LocalDate date2);
}
