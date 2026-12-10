package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.UUID;

/** Fila de atendimento com a quantidade de conversas abertas nela. */
public record QueueResponse(UUID id, String name, long openConversations) {
}
