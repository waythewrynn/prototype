package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.TypePhase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TypePhaseRepository extends JpaRepository<TypePhase, Long> {
    Optional<TypePhase> findByCode(String code);
    List<TypePhase> findAllByOrderByCodeAsc();
}
