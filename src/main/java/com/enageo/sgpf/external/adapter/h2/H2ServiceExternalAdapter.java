package com.enageo.sgpf.external.adapter.h2;

import com.enageo.sgpf.external.model.ExternalService;
import com.enageo.sgpf.external.port.ServiceExternalPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
@Profile({"h2", "default"})
@Transactional(readOnly = true)
public class H2ServiceExternalAdapter implements ServiceExternalPort {

    private final ExtServiceRepository serviceRepo;
    private final ExtProgrammeRepository programmeRepo;
    private final ExternalCatalogTranslator translator;

    public H2ServiceExternalAdapter(
            ExtServiceRepository serviceRepo,
            ExtProgrammeRepository programmeRepo,
            ExternalCatalogTranslator translator) {
        this.serviceRepo = serviceRepo;
        this.programmeRepo = programmeRepo;
        this.translator = translator;
    }

    @Override
    public List<ExternalService> findByProgrammeId(Long programmeId) {
        return serviceRepo.findByProgrammeIdOrderByCodeAsc(programmeId).stream().map(translator::toDomain).toList();
    }

    @Override
    public Optional<ExternalService> findById(Long id) {
        return serviceRepo.findById(id).map(translator::toDomain);
    }

    @Override
    public Optional<ExternalService> findByProgrammeIdAndCode(Long programmeId, String code) {
        return serviceRepo.findByProgrammeIdAndCode(programmeId, code).map(translator::toDomain);
    }

    @Override
    public List<String> findOtherProgrammeCodesByServiceCode(String code, Long excludeProgrammeId) {
        return serviceRepo.findByCode(code).stream()
                .filter(e -> !e.getProgramme().getId().equals(excludeProgrammeId))
                .map(e -> e.getProgramme().getCode())
                .distinct()
                .sorted()
                .toList();
    }

    @Override
    @Transactional
    public ExternalService save(ExternalService s) {
        ExtServiceEntity e = (s.id() != null)
                ? serviceRepo.findById(s.id()).orElseGet(ExtServiceEntity::new)
                : new ExtServiceEntity();
        ExtProgrammeEntity prog = programmeRepo.findById(s.programmeId())
                .orElseThrow(() -> new IllegalArgumentException("Programme externe introuvable: " + s.programmeId()));
        e.setProgramme(prog);
        e.setCode(s.code());
        e.setDesignation(s.designation());
        e.setUnite(s.unite());
        e.setPrixUnitaire(s.prixUnitaire());
        e.setCategorie(s.categorie());
        e.setForfait(s.forfait());
        e.setForfaitMode(s.forfaitMode());
        return translator.toDomain(serviceRepo.save(e));
    }
}
