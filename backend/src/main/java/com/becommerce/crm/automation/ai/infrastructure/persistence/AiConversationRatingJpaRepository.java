package com.becommerce.crm.automation.ai.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AiConversationRatingJpaRepository extends JpaRepository<AiConversationRatingJpaEntity, UUID> {

    Optional<AiConversationRatingJpaEntity> findByCompanyIdAndConversationId(UUID companyId, UUID conversationId);
}
