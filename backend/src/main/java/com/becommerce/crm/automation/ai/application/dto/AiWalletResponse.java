package com.becommerce.crm.automation.ai.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

/** Resumo da carteira de IA da empresa e do consumo do usuário (hoje/mês). */
public record AiWalletResponse(
        UUID companyId,
        BigDecimal availableBalanceBrl,
        BigDecimal monthlyAllowanceBrl,
        BigDecimal monthlySpentBrl,
        BigDecimal monthlyRemainingBrl,
        BigDecimal pipelineLimitBrl,
        BigDecimal pipelineSpentBrl,
        boolean pipelineBlocked,
        boolean hardBlockEnabled,
        BigDecimal todayCompanySpentBrl,
        BigDecimal todayUserSpentBrl) {
}
