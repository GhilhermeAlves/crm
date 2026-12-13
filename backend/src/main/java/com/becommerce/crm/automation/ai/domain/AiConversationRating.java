package com.becommerce.crm.automation.ai.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Avaliação do copiloto no fechamento de um atendimento, em quatro critérios
 * (1 a 5): clareza, assertividade, objetividade e utilidade. Uma conversa tem
 * no máximo uma avaliação por empresa (índice único).
 */
public record AiConversationRating(
        UUID id,
        UUID companyId,
        UUID conversationId,
        UUID userId,
        int ratingClarity,
        int ratingAssertiveness,
        int ratingObjectivity,
        int ratingHelpfulness,
        String comment,
        Instant createdAt) {

    public double average() {
        return (ratingClarity + ratingAssertiveness + ratingObjectivity + ratingHelpfulness) / 4.0;
    }
}
