package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiGovernanceSettingsRepository;
import com.becommerce.crm.automation.ai.domain.AiGovernanceSettings;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AiGovernanceSettingsRepositoryImpl implements AiGovernanceSettingsRepository {

    private final AiGovernanceSettingsJpaRepository jpaRepository;

    public AiGovernanceSettingsRepositoryImpl(AiGovernanceSettingsJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AiGovernanceSettings> find(UUID companyId) {
        return jpaRepository.findById(companyId).map(AiGovernanceSettingsRepositoryImpl::toDomain);
    }

    @Override
    @Transactional
    public AiGovernanceSettings save(AiGovernanceSettings settings) {
        AiGovernanceSettingsJpaEntity entity = jpaRepository.findById(settings.companyId())
                .orElseGet(AiGovernanceSettingsJpaEntity::new);
        entity.setCompanyId(settings.companyId());
        entity.setRatingEnabled(settings.ratingEnabled());
        entity.setCopilotExtraInstructions(settings.copilotExtraInstructions());
        entity.setUpdatedAt(Instant.now());
        return toDomain(jpaRepository.save(entity));
    }

    private static AiGovernanceSettings toDomain(AiGovernanceSettingsJpaEntity e) {
        return new AiGovernanceSettings(e.getCompanyId(), e.isRatingEnabled(),
                e.getCopilotExtraInstructions(), e.getUpdatedAt());
    }
}
