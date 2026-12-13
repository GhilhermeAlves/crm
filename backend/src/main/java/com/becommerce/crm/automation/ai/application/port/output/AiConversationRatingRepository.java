package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AiConversationRating;

import java.util.Optional;
import java.util.UUID;

/** Persistência das avaliações do copiloto no fechamento do atendimento. */
public interface AiConversationRatingRepository {

    Optional<AiConversationRating> findByConversation(UUID companyId, UUID conversationId);

    AiConversationRating save(AiConversationRating rating);
}
