package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Resultado da checagem de orçamento. {@code allowanceConfigured} distingue
 * "sem limite definido" (não alerta) de "limite definido e atingido".
 */
public record AiBudgetStatus(
        UUID companyId,
        BigDecimal spentThisMonthBrl,
        BigDecimal monthlyAllowanceBrl,
        boolean allowanceConfigured,
        boolean exceeded) {
}
