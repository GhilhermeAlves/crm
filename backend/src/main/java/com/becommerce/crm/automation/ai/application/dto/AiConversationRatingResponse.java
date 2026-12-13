package com.becommerce.crm.automation.ai.application.dto;

import com.becommerce.crm.automation.ai.domain.AiConversationRating;

import java.time.Instant;
import java.util.UUID;

/** Avaliação do copiloto no formato de resposta. */
public record AiConversationRatingResponse(
        UUID id,
        UUID conversationId,
        int clarity,
        int assertiveness,
        int objectivity,
        int helpfulness,
        double average,
        String comment,
        Instant createdAt) {

    public static AiConversationRatingResponse from(AiConversationRating rating) {
        return new AiConversationRatingResponse(rating.id(), rating.conversationId(), rating.ratingClarity(),
                rating.ratingAssertiveness(), rating.ratingObjectivity(), rating.ratingHelpfulness(),
                rating.average(), rating.comment(), rating.createdAt());
    }
}
