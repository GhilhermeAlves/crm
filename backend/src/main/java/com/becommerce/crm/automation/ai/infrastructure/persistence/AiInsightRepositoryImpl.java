package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiInsightRepository;
import com.becommerce.crm.automation.ai.domain.AiInsight;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AiInsightRepositoryImpl implements AiInsightRepository {

    private final AiInsightJpaRepository jpaRepository;

    public AiInsightRepositoryImpl(AiInsightJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiInsight> findActive(UUID companyId) {
        return jpaRepository.findByCompanyIdAndStatusNotOrderByCreatedAtDesc(
                companyId, AiInsight.STATUS_RESOLVED).stream().map(AiInsightRepositoryImpl::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiInsight> findById(UUID companyId, UUID id) {
        return jpaRepository.findByIdAndCompanyId(id, companyId).map(AiInsightRepositoryImpl::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiInsight> findOpenByType(UUID companyId, String type) {
        return jpaRepository.findFirstByCompanyIdAndTypeAndStatus(companyId, type, AiInsight.STATUS_OPEN)
                .map(AiInsightRepositoryImpl::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiInsight> findLatestByType(UUID companyId, String type) {
        return jpaRepository.findFirstByCompanyIdAndTypeOrderByCreatedAtDesc(companyId, type)
                .map(AiInsightRepositoryImpl::toDomain);
    }

    @Override
    @Transactional
    public AiInsight save(AiInsight insight) {
        AiInsightJpaEntity entity = jpaRepository.findById(insight.id())
                .orElseGet(AiInsightJpaEntity::new);
        entity.setId(insight.id());
        entity.setCompanyId(insight.companyId());
        entity.setType(insight.type());
        entity.setSeverity(insight.severity());
        entity.setTitle(insight.title());
        entity.setDescription(insight.description());
        entity.setActionLabel(insight.actionLabel());
        entity.setActionRoute(insight.actionRoute());
        entity.setMetadata(insight.metadata());
        entity.setStatus(insight.status());
        entity.setSnoozedUntil(insight.snoozedUntil());
        entity.setMuted(insight.muted());
        entity.setCreatedAt(insight.createdAt());
        entity.setUpdatedAt(insight.updatedAt());
        return toDomain(jpaRepository.save(entity));
    }

    private static AiInsight toDomain(AiInsightJpaEntity e) {
        return new AiInsight(e.getId(), e.getCompanyId(), e.getType(), e.getSeverity(), e.getTitle(),
                e.getDescription(), e.getActionLabel(), e.getActionRoute(), e.getMetadata(), e.getStatus(),
                e.getSnoozedUntil(), e.isMuted(), e.getCreatedAt(), e.getUpdatedAt());
    }
}
