package com.enageo.sgpf.external.model;

public record ExternalProgramme(
        Long id,
        Long contratId,
        String code,
        String libelle,
        String description
) {
}
