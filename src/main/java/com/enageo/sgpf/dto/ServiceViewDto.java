package com.enageo.sgpf.dto;

import com.enageo.sgpf.domain.enums.ForfaitMode;
import java.math.BigDecimal;

public record ServiceViewDto(
        Long id,
        String code,
        String designation,
        String unite,
        BigDecimal prixUnitaire, // NULL when role is CHEF_CHANTIER (HYP-11 A)
        String categorie,
        boolean forfait,
        ForfaitMode forfaitMode
) {
}
