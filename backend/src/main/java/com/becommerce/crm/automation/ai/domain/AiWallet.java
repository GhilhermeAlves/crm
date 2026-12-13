package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Resumo da carteira de IA compartilhada da empresa e do consumo do usuário.
 * Valores nulos de orçamento significam "sem limite configurado" (não bloqueia).
 */
public record AiWallet(
        UUID companyId,
        BigDecimal availableBalanceBrl,
        BigDecimal monthlyAllowanceBrl,
        BigDecimal monthlySpentBrl,
        BigDecimal pipelineLimitBrl,
        BigDecimal pipelineSpentBrl,
        boolean hardBlockEnabled,
        BigDecimal todayCompanySpentBrl,
        BigDecimal todayUserSpentBrl) {
}
