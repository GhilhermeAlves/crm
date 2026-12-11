package com.becommerce.crm.communication.teamchat.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** {@code seq} ordena as mensagens e marca até onde foi lido. */
public record TeamMessageResponse(UUID id, long seq, UUID authorId, String authorName, String body,
                                  LocalDateTime createdAt) {
}
