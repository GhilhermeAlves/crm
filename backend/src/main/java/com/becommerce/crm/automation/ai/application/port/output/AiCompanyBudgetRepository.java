package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AiCompanyBudget;

import java.util.Optional;
import java.util.UUID;

/** Orçamento de IA da empresa (tabela {@code ai_company_budget}). */
public interface AiCompanyBudgetRepository {

    Optional<AiCompanyBudget> find(UUID companyId);

    /** Cria/atualiza o orçamento da empresa. */
    AiCompanyBudget save(AiCompanyBudget budget);
}
