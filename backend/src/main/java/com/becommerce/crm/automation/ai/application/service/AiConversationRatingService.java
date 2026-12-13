package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiConversationRatingRequest;
import com.becommerce.crm.automation.ai.application.dto.AiConversationRatingResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiConversationRatingRepository;
import com.becommerce.crm.automation.ai.domain.AiConversationRating;
import com.becommerce.crm.automation.ai.domain.AiFeatureDisabledException;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Avaliação do copiloto no fechamento de um atendimento. Valida a posse da
 * conversa (tenant) e respeita a governança (nota habilitada pela empresa).
 */
@Service
public class AiConversationRatingService {

    private final OmnichannelConversationRepository conversations;
    private final AiConversationRatingRepository ratings;
    private final AiGovernanceService governance;

    public AiConversationRatingService(OmnichannelConversationRepository conversations,
                                       AiConversationRatingRepository ratings,
                                       AiGovernanceService governance) {
        this.conversations = conversations;
        this.ratings = ratings;
        this.governance = governance;
    }

    @Transactional
    public AiConversationRatingResponse rate(UUID companyId, UUID userId, UUID conversationId,
                                             AiConversationRatingRequest request) {
        try {
            TenantContext.setCompanyId(companyId);
            if (!governance.isRatingEnabled(companyId)) {
                throw new AiFeatureDisabledException(
                        "A avaliação do copiloto no fechamento está desativada nas configurações da empresa.");
            }
            Conversation conversation = conversations.findById(conversationId)
                    .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
            if (!conversation.getCompanyId().equals(companyId)) {
                throw new OmnichannelNotFoundException(conversationId, "Conversa");
            }
            UUID ratingId = ratings.findByConversation(companyId, conversationId)
                    .map(AiConversationRating::id)
                    .orElseGet(UUID::randomUUID);
            AiConversationRating rating = new AiConversationRating(ratingId, companyId,
                    conversationId, userId, request.clarity(), request.assertiveness(),
                    request.objectivity(), request.helpfulness(),
                    request.comment() == null || request.comment().isBlank() ? null : request.comment().strip(),
                    Instant.now());
            return AiConversationRatingResponse.from(ratings.save(rating));
        } finally {
            TenantContext.clear();
        }
    }
}
