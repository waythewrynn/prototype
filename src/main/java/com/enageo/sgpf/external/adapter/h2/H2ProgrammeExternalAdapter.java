package com.enageo.sgpf.external.adapter.h2;

import com.enageo.sgpf.external.model.ExternalProgramme;
import com.enageo.sgpf.external.port.ProgrammeExternalPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
@Profile({"h2", "default"})
@Transactional(readOnly = true)
public class H2ProgrammeExternalAdapter implements ProgrammeExternalPort {

    private final ExtProgrammeRepository programmeRepo;
    private final ExtContratRepository contratRepo;
    private final ExternalCatalogTranslator translator;

    public H2ProgrammeExternalAdapter(
            ExtProgrammeRepository programmeRepo,
            ExtContratRepository contratRepo,
            ExternalCatalogTranslator translator) {
        this.programmeRepo = programmeRepo;
        this.contratRepo = contratRepo;
        this.translator = translator;
    }

    @Override
    public List<ExternalProgramme> findAll() {
        return programmeRepo.findAll().stream().map(translator::toDomain).toList();
    }

    @Override
    public List<ExternalProgramme> findByContratId(Long contratId) {
        return programmeRepo.findByContratIdOrderByCodeAsc(contratId).stream().map(translator::toDomain).toList();
    }

    @Override
    public List<ExternalProgramme> findImportedByContratId(Long contratId) {
        return programmeRepo.findByContratIdAndImportedInSgpfTrueOrderByCodeAsc(contratId).stream()
                .map(translator::toDomain).toList();
    }

    @Override
    public List<ExternalProgramme> findUnimportedByContratId(Long contratId) {
        return programmeRepo.findByContratIdAndImportedInSgpfFalseOrderByCodeAsc(contratId).stream()
                .map(translator::toDomain).toList();
    }

    @Override
    public Optional<ExternalProgramme> findById(Long id) {
        return programmeRepo.findById(id).map(translator::toDomain);
    }

    @Override
    @Transactional
    public ExternalProgramme importIntoSgpf(Long id) {
        ExtProgrammeEntity e = programmeRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Programme externe introuvable: " + id));
        e.setImportedInSgpf(true);
        return translator.toDomain(programmeRepo.save(e));
    }

    @Override
    @Transactional
    public ExternalProgramme saveToFacturation(ExternalProgramme p, boolean importedInSgpf) {
        ExtProgrammeEntity e = (p.id() != null)
                ? programmeRepo.findById(p.id()).orElseGet(ExtProgrammeEntity::new)
                : new ExtProgrammeEntity();
        ExtContratEntity contrat = contratRepo.findById(p.contratId())
                .orElseThrow(() -> new IllegalArgumentException("Contrat externe introuvable: " + p.contratId()));
        e.setContrat(contrat);
        e.setCode(p.code());
        e.setLibelle(p.libelle());
        e.setDescription(p.description());
        e.setImportedInSgpf(importedInSgpf);
        return translator.toDomain(programmeRepo.save(e));
    }

    @Override
    @Transactional
    public ExternalProgramme save(ExternalProgramme p) {
        return saveToFacturation(p, true);
    }
}
