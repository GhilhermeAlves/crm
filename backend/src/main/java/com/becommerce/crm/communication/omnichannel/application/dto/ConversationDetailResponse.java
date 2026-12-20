package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageWindow;

import java.time.LocalDateTime;
import java.util.UUID;

/** Detalhe de uma conversa (cabeçalho + mensagens paginadas). */
public record ConversationDetailResponse(
        UUID id,
        UUID channelId,
        UUID contactId,
        String externalPhone,
        ConversationStatus status,
        ConversationMode mode,
        LocalDateTime lastMessageAt,
        int unreadCount,
        PageResponse<MessageResponse> messages,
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
        LocalDateTime createdAt,
        ConversationSla sla,
        MessageWindow window,
        /** Agente de IA que atende a conversa agora; null sem agente. */
        String agentName
) {

    /** Sem o agente de IA. */
    public ConversationDetailResponse(UUID id, UUID channelId, UUID contactId, String externalPhone,
                                      ConversationStatus status, ConversationMode mode,
                                      LocalDateTime lastMessageAt, int unreadCount,
                                      PageResponse<MessageResponse> messages, String contactName,
                                      String contactAvatarUrl, String channelName, UUID queueId, String queueName,
                                      UUID assigneeId, String assigneeName, LocalDateTime waitingSince,
                                      LocalDateTime firstResponseAt, LocalDateTime snoozedUntil, boolean isGroup,
                                      LocalDateTime createdAt, ConversationSla sla, MessageWindow window) {
        this(id, channelId, contactId, externalPhone, status, mode, lastMessageAt, unreadCount, messages,
                contactName, contactAvatarUrl, channelName, queueId, queueName, assigneeId, assigneeName,
                waitingSince, firstResponseAt, snoozedUntil, isGroup, createdAt, sla, window, null);
    }

    /** Monta o detalhe a partir da linha da lista e das mensagens. */
    public static ConversationDetailResponse of(ConversationResponse c, PageResponse<MessageResponse> messages) {
        return new ConversationDetailResponse(c.id(), c.channelId(), c.contactId(), c.externalPhone(), c.status(),
                c.mode(), c.lastMessageAt(), c.unreadCount(), messages, c.contactName(), c.contactAvatarUrl(),
                c.channelName(), c.queueId(), c.queueName(), c.assigneeId(), c.assigneeName(), c.waitingSince(),
                c.firstResponseAt(), c.snoozedUntil(), c.isGroup(), c.createdAt(), c.sla(), c.window(), c.agentName());
    }
}
