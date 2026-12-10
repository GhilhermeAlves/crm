package com.becommerce.crm.sales.pipeline.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Motivo da lista ({@code reasonId}), texto livre ({@code lossReason}) ou os dois. */
public record MarkLostRequest(
        @Size(max = 500, message = "Motivo deve ter no máximo 500 caracteres.")
        String lossReason,
        UUID reasonId
) {

    public MarkLostRequest(String lossReason) {
        this(lossReason, null);
    }

    @JsonIgnore
    @AssertTrue(message = "Motivo da perda é obrigatório.")
    public boolean isReasonInformed() {
        return reasonId != null || lossReason != null && !lossReason.isBlank();
    }
}
