package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;

import java.time.LocalDateTime;
import java.util.UUID;

/** Conversa no formato de resposta (lista Inbox). */
public record ConversationResponse(
        UUID id,
        UUID channelId,
        UUID contactId,
        String externalPhone,
        ConversationStatus status,
        ConversationMode mode,
        LocalDateTime lastMessageAt,
        String lastMessage,
        int unreadCount,
        LocalDateTime createdAt,
        String contactName,
        String contactAvatarUrl,
        String channelName,
        UUID queueId,
        String queueName,
        UUID assigneeId,
        String assigneeName,
        LocalDateTime waitingSince,
        LocalDateTime firstResponseAt,
        LocalDateTime snoozedUntil,
        boolean isGroup,
        ConversationSla sla
) {

    /** Sem prazo. */
    public ConversationResponse(UUID id, UUID channelId, UUID contactId, String externalPhone,
                                ConversationStatus status, ConversationMode mode, LocalDateTime lastMessageAt,
                                String lastMessage, int unreadCount, LocalDateTime createdAt, String contactName,
                                String contactAvatarUrl, String channelName, UUID queueId, String queueName,
                                UUID assigneeId, String assigneeName, LocalDateTime waitingSince,
                                LocalDateTime firstResponseAt, LocalDateTime snoozedUntil, boolean isGroup) {
        this(id, channelId, contactId, externalPhone, status, mode, lastMessageAt, lastMessage, unreadCount,
                createdAt, contactName, contactAvatarUrl, channelName, queueId, queueName, assigneeId, assigneeName,
                waitingSince, firstResponseAt, snoozedUntil, isGroup, null);
    }
}
