package com.becommerce.crm.automation.ai.application.dto;

import java.time.Instant;
import java.util.UUID;

/** Relatório diário gerado pelo Léo, entregue como uma conversa persistida. */
public record AiDailyReportResponse(
        UUID conversationId,
        String report,
        String provider,
        Instant generatedAt) {
}
