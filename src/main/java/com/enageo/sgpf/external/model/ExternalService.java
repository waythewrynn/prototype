package com.enageo.sgpf.external.model;

import com.enageo.sgpf.domain.enums.ForfaitMode;
import java.math.BigDecimal;

public record ExternalService(
        Long id,
        Long programmeId,
        String code,
        String designation,
        String unite,
        BigDecimal prixUnitaire,
        String categorie,
        boolean forfait,
        ForfaitMode forfaitMode
) {
}
