package com.enageo.sgpf.external.adapter.h2;

import com.enageo.sgpf.external.model.ExternalContrat;
import com.enageo.sgpf.external.port.ContratExternalPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
@Profile({"h2", "default"})
@Transactional(readOnly = true)
public class H2ContratExternalAdapter implements ContratExternalPort {

    private final ExtContratRepository contratRepo;
    private final ExternalCatalogTranslator translator;

    public H2ContratExternalAdapter(ExtContratRepository contratRepo, ExternalCatalogTranslator translator) {
        this.contratRepo = contratRepo;
        this.translator = translator;
    }

    @Override
    public List<ExternalContrat> findAll() {
        return contratRepo.findAll().stream().map(translator::toDomain).toList();
    }

    @Override
    public List<ExternalContrat> findActive() {
        return contratRepo.findByStatutAndImportedInSgpfTrueOrderByReferenceAsc("ACTIF").stream()
                .map(translator::toDomain).toList();
    }

    @Override
    public List<ExternalContrat> findImported() {
        return contratRepo.findByImportedInSgpfTrueOrderByReferenceAsc().stream()
                .map(translator::toDomain).toList();
    }

    @Override
    public List<ExternalContrat> findUnimported() {
        return contratRepo.findByImportedInSgpfFalseOrderByReferenceAsc().stream()
                .map(translator::toDomain).toList();
    }

    @Override
    public Optional<ExternalContrat> findById(Long id) {
        return contratRepo.findById(id).map(translator::toDomain);
    }

    @Override
    @Transactional
    public ExternalContrat importIntoSgpf(Long id) {
        ExtContratEntity e = contratRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Contrat externe introuvable: " + id));
        e.setImportedInSgpf(true);
        return translator.toDomain(contratRepo.save(e));
    }

    @Override
    @Transactional
    public ExternalContrat saveToFacturation(ExternalContrat c, boolean importedInSgpf) {
        ExtContratEntity e = (c.id() != null)
                ? contratRepo.findById(c.id()).orElseGet(ExtContratEntity::new)
                : new ExtContratEntity();
        e.setReference(c.reference());
        e.setClientNom(c.clientNom());
        e.setModeFacturation(c.modeFacturation());
        e.setStatut(c.statut() != null ? c.statut() : "ACTIF");
        e.setDateSignature(c.dateSignature());
        e.setImportedInSgpf(importedInSgpf);
        return translator.toDomain(contratRepo.save(e));
    }

    @Override
    @Transactional
    public ExternalContrat save(ExternalContrat c) {
        return saveToFacturation(c, true);
    }
}
