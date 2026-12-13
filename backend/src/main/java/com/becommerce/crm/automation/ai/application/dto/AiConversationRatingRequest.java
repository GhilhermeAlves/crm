package com.becommerce.crm.automation.ai.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Avaliação do copiloto no fechamento de um atendimento (4 critérios, 1 a 5). */
public record AiConversationRatingRequest(
        @NotNull @Min(1) @Max(5) Integer clarity,
        @NotNull @Min(1) @Max(5) Integer assertiveness,
        @NotNull @Min(1) @Max(5) Integer objectivity,
        @NotNull @Min(1) @Max(5) Integer helpfulness,
        @Size(max = 1000) String comment) {
}
