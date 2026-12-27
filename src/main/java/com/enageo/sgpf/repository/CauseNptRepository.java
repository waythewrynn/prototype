package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.CauseNpt;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CauseNptRepository extends JpaRepository<CauseNpt, Long> {
    List<CauseNpt> findAllByOrderByCodeAsc();
}
