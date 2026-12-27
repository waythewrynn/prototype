package com.enageo.sgpf.external.model;

import com.enageo.sgpf.domain.enums.ModeFacturation;
import java.time.LocalDate;

public record ExternalContrat(
        Long id,
        String reference,
        String clientNom,
        ModeFacturation modeFacturation,
        String statut,
        LocalDate dateSignature
) {
}
