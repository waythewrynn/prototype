package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.EntiteResponsable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EntiteResponsableRepository extends JpaRepository<EntiteResponsable, Long> {
    List<EntiteResponsable> findAllByOrderByCodeAsc();
}
