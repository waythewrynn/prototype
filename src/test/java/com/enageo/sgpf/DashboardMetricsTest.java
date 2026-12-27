package com.enageo.sgpf;

import com.enageo.sgpf.dto.DashboardSummaryDto;
import com.enageo.sgpf.service.DashboardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class DashboardMetricsTest {

    @Autowired private DashboardService dashboardService;

    @Test
    void computesWeightedProgressMetersAndImprevuDeduction() {
        DashboardSummaryDto summary = dashboardService.computeSummary(null, null, "MOIS", null, null);
        assertEquals(1, summary.totalProjets());
        assertEquals(1, summary.projetsEnCours());
        assertTrue(summary.averageAvancementPct().compareTo(BigDecimal.ZERO) > 0);
        // Seeded demo well HMD-205 drilled 980m across Day 2 (0-120m) and Day 3 (120-980m)
        assertEquals(0, new BigDecimal("980").compareTo(summary.totalMetersDrilled()));
        // Seeded demo Day 3 has 1 deductible Stand-by imprevu day
        assertEquals(1, summary.totalJoursImprevusDeductibles());
        assertFalse(summary.monthlyActivity().isEmpty());
    }
}
