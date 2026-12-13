package com.becommerce.crm.automation.ai.domain;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Insight proativo de operação (fila/SLA) exibido no assistente. Gerado de forma
 * idempotente: existe no máximo um insight aberto por {@code (company, type)} —
 * o job atualiza o existente em vez de duplicar. {@code metadata} guarda os
 * números que originaram o insight (fila, espera, mediana etc.) como JSONB.
 */
public record AiInsight(
        UUID id,
        UUID companyId,
        String type,
        String severity,
        String title,
        String description,
        String actionLabel,
        String actionRoute,
        Map<String, Object> metadata,
        String status,
        Instant snoozedUntil,
        boolean muted,
        Instant createdAt,
        Instant updatedAt) {

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_SNOOZED = "SNOOZED";
    public static final String STATUS_MUTED = "MUTED";
    public static final String STATUS_RESOLVED = "RESOLVED";

    public boolean isActionable(Instant now) {
        if (muted || STATUS_MUTED.equals(status)) {
            return false;
        }
        if (STATUS_SNOOZED.equals(status)) {
            return snoozedUntil == null || !snoozedUntil.isAfter(now);
        }
        return STATUS_OPEN.equals(status);
    }
}
