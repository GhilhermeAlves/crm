package com.becommerce.crm.automation.ai.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiInsightJpaRepository extends JpaRepository<AiInsightJpaEntity, UUID> {

    List<AiInsightJpaEntity> findByCompanyIdAndStatusNotOrderByCreatedAtDesc(UUID companyId, String status);

    Optional<AiInsightJpaEntity> findFirstByCompanyIdAndTypeAndStatus(UUID companyId, String type, String status);

    Optional<AiInsightJpaEntity> findFirstByCompanyIdAndTypeOrderByCreatedAtDesc(UUID companyId, String type);

    Optional<AiInsightJpaEntity> findByIdAndCompanyId(UUID id, UUID companyId);
}
