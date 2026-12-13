package com.becommerce.crm.automation.ai.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Governança do copiloto por empresa: habilita a nota no fechamento do
 * atendimento e guarda instruções extras compartilhadas (aplicadas a todas as
 * sugestões do copiloto da empresa).
 */
public record AiGovernanceSettings(
        UUID companyId,
        boolean ratingEnabled,
        String copilotExtraInstructions,
        Instant updatedAt) {

    public static AiGovernanceSettings defaults(UUID companyId) {
        return new AiGovernanceSettings(companyId, false, null, null);
    }
}
