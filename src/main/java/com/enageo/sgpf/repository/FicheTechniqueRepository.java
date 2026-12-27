package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.FicheTechnique;
import com.enageo.sgpf.domain.enums.TypeFicheTechnique;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FicheTechniqueRepository extends JpaRepository<FicheTechnique, Long> {
    List<FicheTechnique> findByProjetIdOrderByDateGenerationDesc(Long projetId);
    Optional<FicheTechnique> findFirstByProjetIdAndTypeOrderByDateGenerationDesc(Long projetId, TypeFicheTechnique type);
}
