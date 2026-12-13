package com.becommerce.crm.automation.ai.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AiCostCalculatorTest {

    private static final AiModelPricing MINI = new AiModelPricing(
            "gpt-4o-mini", new BigDecimal("0.15"), new BigDecimal("0.60"), new BigDecimal("5.00"));

    @Test
    void computesCostInBrazilianReais() {
        BigDecimal cost = AiCostCalculator.costBrl(MINI, 1_000_000, 1_000_000);

        // US$ 0,15 (entrada) + US$ 0,60 (saída) = US$ 0,75 × 5,00 = R$ 3,75
        assertEquals(new BigDecimal("3.750000"), cost);
    }

    @Test
    void missingOutputTokensAreTreatedAsZero() {
        BigDecimal cost = AiCostCalculator.costBrl(MINI, 1_000_000, null);

        assertEquals(new BigDecimal("0.750000"), cost);
    }

    @Test
    void missingInputTokensAreTreatedAsZero() {
        BigDecimal cost = AiCostCalculator.costBrl(MINI, null, 1_000_000);

        assertEquals(new BigDecimal("3.000000"), cost);
    }

    @Test
    void nullPricingMeansUnknownCost() {
        assertNull(AiCostCalculator.costBrl(null, 100, 100));
    }

    @Test
    void nullTokensMeanUnknownCost() {
        assertNull(AiCostCalculator.costBrl(MINI, null, null));
    }

    @Test
    void incompletePricingMeansUnknownCost() {
        AiModelPricing noRate = new AiModelPricing("x", BigDecimal.ONE, BigDecimal.ONE, null);
        assertNull(AiCostCalculator.costBrl(noRate, 100, 100));
    }
}
