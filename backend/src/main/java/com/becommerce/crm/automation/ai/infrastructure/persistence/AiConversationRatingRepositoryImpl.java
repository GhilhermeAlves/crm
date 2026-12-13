package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiConversationRatingRepository;
import com.becommerce.crm.automation.ai.domain.AiConversationRating;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public class AiConversationRatingRepositoryImpl implements AiConversationRatingRepository {

    private final AiConversationRatingJpaRepository jpaRepository;

    public AiConversationRatingRepositoryImpl(AiConversationRatingJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiConversationRating> findByConversation(UUID companyId, UUID conversationId) {
        return jpaRepository.findByCompanyIdAndConversationId(companyId, conversationId)
                .map(AiConversationRatingRepositoryImpl::toDomain);
    }

    @Override
    @Transactional
    public AiConversationRating save(AiConversationRating rating) {
        AiConversationRatingJpaEntity entity = jpaRepository
                .findByCompanyIdAndConversationId(rating.companyId(), rating.conversationId())
                .orElseGet(AiConversationRatingJpaEntity::new);
        entity.setId(entity.getId() != null ? entity.getId() : rating.id());
        entity.setCompanyId(rating.companyId());
        entity.setConversationId(rating.conversationId());
        entity.setUserId(rating.userId());
        entity.setRatingClarity((short) rating.ratingClarity());
        entity.setRatingAssertiveness((short) rating.ratingAssertiveness());
        entity.setRatingObjectivity((short) rating.ratingObjectivity());
        entity.setRatingHelpfulness((short) rating.ratingHelpfulness());
        entity.setComment(rating.comment());
        entity.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt() : rating.createdAt());
        AiConversationRatingJpaEntity saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    private static AiConversationRating toDomain(AiConversationRatingJpaEntity e) {
        return new AiConversationRating(e.getId(), e.getCompanyId(), e.getConversationId(), e.getUserId(),
                e.getRatingClarity(), e.getRatingAssertiveness(), e.getRatingObjectivity(),
                e.getRatingHelpfulness(), e.getComment(), e.getCreatedAt());
    }
}
