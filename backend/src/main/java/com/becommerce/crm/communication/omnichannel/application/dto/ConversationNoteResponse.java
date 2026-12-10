package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** {@code canDelete}: quem pediu a lista é o autor ou gerencia o Inbox. */
public record ConversationNoteResponse(UUID id, String body, String authorName, LocalDateTime createdAt,
                                       boolean canDelete) {
}
