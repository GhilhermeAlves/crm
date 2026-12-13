package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiCompanyBudgetRepository;
import com.becommerce.crm.automation.ai.domain.AiCompanyBudget;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AiCompanyBudgetRepositoryImpl implements AiCompanyBudgetRepository {

    private final AiCompanyBudgetJpaRepository jpaRepository;

    public AiCompanyBudgetRepositoryImpl(AiCompanyBudgetJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiCompanyBudget> find(UUID companyId) {
        return jpaRepository.findById(companyId).map(AiCompanyBudgetRepositoryImpl::toDomain);
    }

    @Override
    @Transactional
    public AiCompanyBudget save(AiCompanyBudget budget) {
        AiCompanyBudgetJpaEntity entity = jpaRepository.findById(budget.companyId())
                .orElseGet(AiCompanyBudgetJpaEntity::new);
        entity.setCompanyId(budget.companyId());
        entity.setAvailableBalanceBrl(budget.availableBalanceBrl());
        entity.setMonthlyAllowanceBrl(budget.monthlyAllowanceBrl());
        entity.setPipelineLimitBrl(budget.pipelineLimitBrl());
        entity.setHardBlockEnabled(budget.hardBlockEnabled());
        entity.setUpdatedAt(Instant.now());
        return toDomain(jpaRepository.save(entity));
    }

    private static AiCompanyBudget toDomain(AiCompanyBudgetJpaEntity entity) {
        return new AiCompanyBudget(entity.getCompanyId(), entity.getAvailableBalanceBrl(),
                entity.getMonthlyAllowanceBrl(), entity.getPipelineLimitBrl(), entity.isHardBlockEnabled());
    }
}
