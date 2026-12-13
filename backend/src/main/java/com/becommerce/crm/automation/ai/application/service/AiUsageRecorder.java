package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.port.output.AiModelPricingRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.domain.AiCostCalculator;
import com.becommerce.crm.automation.ai.domain.AiModelPricing;
import com.becommerce.crm.automation.ai.domain.AiUsageEntry;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Registro central de consumo de IA.
 *
 * <p>É best-effort: qualquer falha (catálogo, banco, orçamento) é logada e
 * engolida para nunca derrubar a resposta do usuário. O tenant é reaplicado
 * ao redor do INSERT para que a policy RLS enxergue o {@code company_id} mesmo
 * em threads sem contexto (ex.: worker de mídia).</p>
 */
@Service
public class AiUsageRecorder {

    private static final Logger log = LoggerFactory.getLogger(AiUsageRecorder.class);

    private final AiUsageLedgerRepository ledger;
    private final AiModelPricingRepository pricing;
    private final AiBudgetGuardService budgetGuard;

    public AiUsageRecorder(AiUsageLedgerRepository ledger,
                           AiModelPricingRepository pricing,
                           AiBudgetGuardService budgetGuard) {
        this.ledger = ledger;
        this.pricing = pricing;
        this.budgetGuard = budgetGuard;
    }

    public void record(UUID companyId, UUID userId, AiUsageSource source, String feature,
                       String model, Integer inputTokens, Integer outputTokens, String refId) {
        if (companyId == null || source == null) {
            log.debug("Uso de IA sem empresa/origem; não registrado (source={}, feature={}).", source, feature);
            return;
        }
        try {
            BigDecimal cost = resolveCost(model, inputTokens, outputTokens);
            AiUsageEntry entry = new AiUsageEntry(UUID.randomUUID(), companyId, userId, source, feature,
                    model, inputTokens, outputTokens, cost, refId, Instant.now());

            UUID previousCompany = TenantContext.getCompanyId();
            TenantContext.setCompanyId(companyId);
            try {
                ledger.record(entry);
                budgetGuard.check(companyId);
            } finally {
                if (previousCompany != null) {
                    TenantContext.setCompanyId(previousCompany);
                } else {
                    TenantContext.clearCompanyId();
                }
            }
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar uso de IA (company={}, source={}, model={}): {}",
                    companyId, source, model, e.getMessage());
        }
    }

    private BigDecimal resolveCost(String model, Integer inputTokens, Integer outputTokens) {
        try {
            return AiCostCalculator.costBrl(pricingFor(model), inputTokens, outputTokens);
        } catch (RuntimeException e) {
            log.warn("Falha ao consultar preço de IA (model={}); custo desconhecido: {}",
                    model, e.getMessage());
            return null;
        }
    }

    private AiModelPricing pricingFor(String model) {
        if (model == null || model.isBlank()) {
            return null;
        }
        return pricing.find(model).orElse(null);
    }
}
