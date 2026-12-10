package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Para quem (cliente ou número) e a primeira mensagem (texto ou modelo aprovado). {@code phone}
 * vale mais que o número da ficha do cliente.
 */
public record StartConversationRequest(@NotNull UUID channelId, UUID contactId, @Size(max = 30) String phone,
                                       @Size(max = 4096) String body, UUID templateId,
                                       @Size(max = 50) List<String> values) {
}
