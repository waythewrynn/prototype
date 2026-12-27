package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.TypeOperation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TypeOperationRepository extends JpaRepository<TypeOperation, Long> {
    List<TypeOperation> findAllByOrderByLibelleAsc();
}
