package com.enageo.sgpf.api;

import com.enageo.sgpf.domain.entity.PhaseTemplate;
import com.enageo.sgpf.repository.PhaseTemplateRepository;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/templates")
public class TemplateApiController {

    public record TemplateItemDto(int ordre, String phaseCode, String phaseLibelle, int dureeJours) {}
    public record TemplateDto(Long id, String nom, String description, String icone, List<TemplateItemDto> items) {}

    private final PhaseTemplateRepository templateRepo;

    public TemplateApiController(PhaseTemplateRepository templateRepo) {
        this.templateRepo = templateRepo;
    }

    @GetMapping
    public List<TemplateDto> listTemplates() {
        return templateRepo.findAllByOrderByIdAsc().stream().map(this::toDto).toList();
    }

    @GetMapping("/{id}")
    public TemplateDto getTemplate(@PathVariable Long id) {
        PhaseTemplate t = templateRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Template introuvable: " + id));
        return toDto(t);
    }

    private TemplateDto toDto(PhaseTemplate t) {
        List<TemplateItemDto> items = t.getItems().stream()
                .map(i -> new TemplateItemDto(
                        i.getOrdre(),
                        i.getTypePhase().getCode(),
                        i.getTypePhase().getLibelle(),
                        i.getDureeJoursDefaut()))
                .toList();
        return new TemplateDto(t.getId(), t.getNom(), t.getDescription(), t.getIcone(), items);
    }
}
