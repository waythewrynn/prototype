package com.enageo.sgpf.external.port;

import com.enageo.sgpf.external.model.ExternalProgramme;
import java.util.List;
import java.util.Optional;

public interface ProgrammeExternalPort {
    List<ExternalProgramme> findAll();
    List<ExternalProgramme> findByContratId(Long contratId);
    List<ExternalProgramme> findImportedByContratId(Long contratId);
    List<ExternalProgramme> findUnimportedByContratId(Long contratId);
    Optional<ExternalProgramme> findById(Long id);
    ExternalProgramme importIntoSgpf(Long id);
    ExternalProgramme saveToFacturation(ExternalProgramme programme, boolean importedInSgpf);
    ExternalProgramme save(ExternalProgramme programme);
}
