package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AiGovernanceSettings;

import java.util.Optional;
import java.util.UUID;

/** Configuração de governança do copiloto por empresa. */
public interface AiGovernanceSettingsRepository {

    Optional<AiGovernanceSettings> find(UUID companyId);

    AiGovernanceSettings save(AiGovernanceSettings settings);
}
