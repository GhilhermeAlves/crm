package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignRequest(@NotNull(message = "Escolha para quem encaminhar.") UUID userId) {
}
