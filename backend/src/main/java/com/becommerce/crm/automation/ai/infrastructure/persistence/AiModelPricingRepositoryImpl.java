package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiModelPricingRepository;
import com.becommerce.crm.automation.ai.domain.AiModelPricing;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public class AiModelPricingRepositoryImpl implements AiModelPricingRepository {

    private final AiModelPricingJpaRepository jpaRepository;

    public AiModelPricingRepositoryImpl(AiModelPricingJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiModelPricing> find(String model) {
        return jpaRepository.findById(model).map(AiModelPricingRepositoryImpl::toDomain);
    }

    private static AiModelPricing toDomain(AiModelPricingJpaEntity entity) {
        return new AiModelPricing(entity.getModel(), entity.getInputPricePer1mUsd(),
                entity.getOutputPricePer1mUsd(), entity.getUsdToBrlRate());
    }
}
