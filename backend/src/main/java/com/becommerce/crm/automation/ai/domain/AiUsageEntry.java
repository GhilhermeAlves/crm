package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Uma linha do ledger de consumo de IA. {@code inputTokens}/{@code outputTokens}
 * e {@code costBrl} podem ser nulos quando o provider não devolveu usage — a
 * chamada continua registrada para fins de volume.
 */
public record AiUsageEntry(
        UUID id,
        UUID companyId,
        UUID userId,
        AiUsageSource source,
        String feature,
        String model,
        Integer inputTokens,
        Integer outputTokens,
        BigDecimal costBrl,
        String refId,
        Instant createdAt) {
}
