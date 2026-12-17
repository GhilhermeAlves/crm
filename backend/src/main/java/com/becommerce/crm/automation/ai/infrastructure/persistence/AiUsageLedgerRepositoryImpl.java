package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiUsageLedgerRepository;
import com.becommerce.crm.automation.ai.domain.AiUsageEntry;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Repository
public class AiUsageLedgerRepositoryImpl implements AiUsageLedgerRepository {

    private final AiUsageLedgerJpaRepository jpaRepository;

    public AiUsageLedgerRepositoryImpl(AiUsageLedgerJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    /**
     * Nova transação: o registro de consumo precisa sobreviver ao rollback da
     * operação de negócio (ex.: uma análise somente leitura que falhou depois).
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(AiUsageEntry entry) {
        jpaRepository.save(toEntity(entry));
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumCostBrl(UUID companyId, Instant fromInclusive, Instant toExclusive) {
        return jpaRepository.sumCostBrl(companyId, fromInclusive, toExclusive);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumCostBrlByUser(UUID companyId, UUID userId, Instant fromInclusive, Instant toExclusive) {
        if (userId == null) {
            return BigDecimal.ZERO;
        }
        return jpaRepository.sumCostBrlByUser(companyId, userId, fromInclusive, toExclusive);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumCostBrlBySource(UUID companyId, AiUsageSource source,
                                         Instant fromInclusive, Instant toExclusive) {
        if (source == null) {
            return BigDecimal.ZERO;
        }
        return jpaRepository.sumCostBrlBySource(companyId, source.name(), fromInclusive, toExclusive);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumCostBrlByFeaturePrefix(UUID companyId, String featurePrefix,
                                                Instant fromInclusive, Instant toExclusive) {
        if (featurePrefix == null || featurePrefix.isBlank()) {
            return BigDecimal.ZERO;
        }
        return jpaRepository.sumCostBrlByFeaturePrefix(companyId, featurePrefix, fromInclusive, toExclusive);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal sumCostBrlByRef(UUID companyId, String refId, Instant fromInclusive) {
        return jpaRepository.sumCostBrlByRef(companyId, refId, fromInclusive);
    }

    private static AiUsageLedgerJpaEntity toEntity(AiUsageEntry entry) {
        AiUsageLedgerJpaEntity entity = new AiUsageLedgerJpaEntity();
        entity.setId(entry.id());
        entity.setCompanyId(entry.companyId());
        entity.setUserId(entry.userId());
        entity.setSource(entry.source());
        entity.setFeature(entry.feature());
        entity.setModel(entry.model());
        entity.setInputTokens(entry.inputTokens());
        entity.setOutputTokens(entry.outputTokens());
        entity.setCostBrl(entry.costBrl());
        entity.setRefId(entry.refId());
        entity.setCreatedAt(entry.createdAt());
        return entity;
    }
}
