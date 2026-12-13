package com.becommerce.crm.automation.ai.application.dto;

import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

/**
 * Atualização do orçamento de IA da empresa. Campos nulos mantêm o valor atual.
 */
public record AiWalletUpdateRequest(
        @DecimalMin("0.00") BigDecimal availableBalanceBrl,
        @DecimalMin("0.00") BigDecimal monthlyAllowanceBrl,
        @DecimalMin("0.00") BigDecimal pipelineLimitBrl,
        Boolean hardBlockEnabled) {
}
