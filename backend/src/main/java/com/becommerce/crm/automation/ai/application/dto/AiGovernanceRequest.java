package com.becommerce.crm.automation.ai.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Atualização da governança do copiloto da empresa. */
public record AiGovernanceRequest(
        @NotNull Boolean ratingEnabled,
        @Size(max = 4000) String copilotExtraInstructions) {
}
