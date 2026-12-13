package com.becommerce.crm.automation.ai.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AiGovernanceSettingsJpaRepository extends JpaRepository<AiGovernanceSettingsJpaEntity, UUID> {
}
