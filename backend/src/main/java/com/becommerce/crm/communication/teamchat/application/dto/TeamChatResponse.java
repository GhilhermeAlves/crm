package com.becommerce.crm.communication.teamchat.application.dto;

import com.becommerce.crm.communication.teamchat.domain.TeamChatKind;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Conversa interna como o participante a vê. {@code name} da conversa direta é o da outra pessoa;
 * {@code canRemove} diz se ele pode tirar pessoas do grupo.
 */
public record TeamChatResponse(UUID id, TeamChatKind kind, String name, List<TeamPerson> members,
                               boolean canRemove, String lastMessage, String lastAuthorName,
                               LocalDateTime lastMessageAt, long unread) {
}
