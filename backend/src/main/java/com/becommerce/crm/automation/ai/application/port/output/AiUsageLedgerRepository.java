package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AiUsageEntry;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Ledger de consumo de IA por empresa, protegido por RLS (tenant isolation). */
public interface AiUsageLedgerRepository {

    /** Persiste uma chamada de IA. Nunca deve derrubar a resposta do usuário. */
    void record(AiUsageEntry entry);

    /** Soma o custo em reais no intervalo informado (ex.: mês corrente). */
    BigDecimal sumCostBrl(UUID companyId, Instant fromInclusive, Instant toExclusive);

    /** Soma o custo em reais de um usuário no intervalo (ex.: "hoje"). */
    BigDecimal sumCostBrlByUser(UUID companyId, UUID userId, Instant fromInclusive, Instant toExclusive);

    /** Soma o custo em reais de uma origem (ASSISTANT/COPILOT/AGENT/MEDIA). */
    BigDecimal sumCostBrlBySource(UUID companyId, AiUsageSource source,
                                  Instant fromInclusive, Instant toExclusive);

    /** Soma o custo em reais das chamadas de uma referência (ex.: conversa do assistente). */
    BigDecimal sumCostBrlByRef(UUID companyId, String refId, Instant fromInclusive);

    /** Soma o custo em reais de features que começam com o prefixo (ex.: pipeline). */
    BigDecimal sumCostBrlByFeaturePrefix(UUID companyId, String featurePrefix,
                                         Instant fromInclusive, Instant toExclusive);
}
