package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record StartFlowRequest(@NotNull(message = "Escolha o fluxo.") UUID flowId) {
}
