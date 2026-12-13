package com.becommerce.crm.automation.ai.application.dto;

import com.becommerce.crm.automation.ai.domain.AiInsight;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Insight proativo de IA (fila/SLA) no formato de resposta. */
public record AiInsightResponse(
        UUID id,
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
        boolean actionable,
        Instant createdAt,
        Instant updatedAt) {

    public static AiInsightResponse from(AiInsight insight, Instant now) {
        return new AiInsightResponse(insight.id(), insight.type(), insight.severity(), insight.title(),
                insight.description(), insight.actionLabel(), insight.actionRoute(), insight.metadata(),
                insight.status(), insight.snoozedUntil(), insight.muted(), insight.isActionable(now),
                insight.createdAt(), insight.updatedAt());
    }
}
