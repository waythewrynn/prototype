package com.enageo.sgpf.external.port;

import com.enageo.sgpf.external.model.ExternalContrat;
import java.util.List;
import java.util.Optional;

public interface ContratExternalPort {
    List<ExternalContrat> findAll();
    List<ExternalContrat> findActive();
    List<ExternalContrat> findImported();
    List<ExternalContrat> findUnimported();
    Optional<ExternalContrat> findById(Long id);
    ExternalContrat importIntoSgpf(Long id);
    ExternalContrat saveToFacturation(ExternalContrat contrat, boolean importedInSgpf);
    ExternalContrat save(ExternalContrat contrat);
}
