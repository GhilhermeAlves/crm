package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Orçamento de IA da empresa. Nesta fase (MVP) os limites só geram alerta;
 * {@code hardBlockEnabled} fica reservado para a fase de bloqueio rígido.
 */
public record AiCompanyBudget(
        UUID companyId,
        BigDecimal availableBalanceBrl,
        BigDecimal monthlyAllowanceBrl,
        BigDecimal pipelineLimitBrl,
        boolean hardBlockEnabled) {
}
