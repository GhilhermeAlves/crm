package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;

import java.time.LocalDateTime;
import java.util.UUID;

/** {@code position}: quantas mensagens da conversa são mais novas que esta. */
public record InboxMessageHit(UUID messageId, String body, MessageDirection direction, LocalDateTime createdAt,
                              long position, ConversationResponse conversation) {
}
