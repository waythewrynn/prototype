package com.enageo.sgpf.repository;

import com.enageo.sgpf.domain.entity.Utilisateur;
import com.enageo.sgpf.domain.enums.RoleUtilisateur;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Optional<Utilisateur> findByRole(RoleUtilisateur role);
    Optional<Utilisateur> findByUsername(String username);
}
