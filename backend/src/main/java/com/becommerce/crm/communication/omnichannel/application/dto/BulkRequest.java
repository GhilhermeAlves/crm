package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** {@code userId} vale para ASSIGN, {@code queueId} para SECTOR (nulo = Geral), {@code closeReasonId} para RESOLVE. */
public record BulkRequest(
        @NotEmpty(message = "Selecione ao menos uma conversa.")
        @Size(max = 100, message = "Selecione até 100 conversas por vez.") List<@NotNull UUID> conversationIds,
        @NotNull(message = "Escolha uma ação.") BulkAction action,
        UUID userId, UUID queueId, UUID closeReasonId) {
}
