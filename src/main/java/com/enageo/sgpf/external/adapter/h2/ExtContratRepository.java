package com.enageo.sgpf.external.adapter.h2;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExtContratRepository extends JpaRepository<ExtContratEntity, Long> {
    List<ExtContratEntity> findByStatutOrderByReferenceAsc(String statut);
    List<ExtContratEntity> findByImportedInSgpfTrueOrderByReferenceAsc();
    List<ExtContratEntity> findByImportedInSgpfFalseOrderByReferenceAsc();
    List<ExtContratEntity> findByStatutAndImportedInSgpfTrueOrderByReferenceAsc(String statut);
}
