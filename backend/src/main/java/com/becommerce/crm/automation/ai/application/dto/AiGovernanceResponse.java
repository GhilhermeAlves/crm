package com.becommerce.crm.automation.ai.application.dto;

import com.becommerce.crm.automation.ai.domain.AiGovernanceSettings;

import java.time.Instant;
import java.util.UUID;

/** Governança do copiloto no formato de resposta. */
public record AiGovernanceResponse(
        UUID companyId,
        boolean ratingEnabled,
        String copilotExtraInstructions,
        Instant updatedAt) {

    public static AiGovernanceResponse from(AiGovernanceSettings settings) {
        return new AiGovernanceResponse(settings.companyId(), settings.ratingEnabled(),
                settings.copilotExtraInstructions(), settings.updatedAt());
    }
}
