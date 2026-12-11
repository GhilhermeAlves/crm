package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;

import java.time.LocalDateTime;
import java.util.UUID;

/** {@code detail}: nome de quem recebeu, setor ou prazo, conforme o tipo. */
public record ConversationEventResponse(UUID id, ConversationEventType type, UUID actorId, String actorName,
                                        String detail, LocalDateTime createdAt) {
}
