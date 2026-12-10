package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.UUID;

/** Mover a conversa de fila; {@code queueId} nulo = Geral. */
public record MoveQueueRequest(UUID queueId) {
}
