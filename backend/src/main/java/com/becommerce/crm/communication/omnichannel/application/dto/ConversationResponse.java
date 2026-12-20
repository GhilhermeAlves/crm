package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageWindow;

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
        ConversationSla sla,
        MessageWindow window,
        /** Quem mandou a última mensagem: INBOUND (cliente) ou OUTBOUND. */
        String lastMessageDirection,
        /** Situação da última mensagem enviada (lida, entregue, falhou...). */
        String lastMessageStatus,
        /** Fixada no topo da lista de quem consulta. */
        boolean pinned,
        /** Agente de IA que atende a conversa agora (handoff, do número ou padrão); null sem agente. */
        String agentName
) {

    /** Sem o agente de IA. */
    public ConversationResponse(UUID id, UUID channelId, UUID contactId, String externalPhone,
                                ConversationStatus status, ConversationMode mode, LocalDateTime lastMessageAt,
                                String lastMessage, int unreadCount, LocalDateTime createdAt, String contactName,
                                String contactAvatarUrl, String channelName, UUID queueId, String queueName,
                                UUID assigneeId, String assigneeName, LocalDateTime waitingSince,
                                LocalDateTime firstResponseAt, LocalDateTime snoozedUntil, boolean isGroup,
                                ConversationSla sla, MessageWindow window, String lastMessageDirection,
                                String lastMessageStatus, boolean pinned) {
        this(id, channelId, contactId, externalPhone, status, mode, lastMessageAt, lastMessage, unreadCount,
                createdAt, contactName, contactAvatarUrl, channelName, queueId, queueName, assigneeId, assigneeName,
                waitingSince, firstResponseAt, snoozedUntil, isGroup, sla, window, lastMessageDirection,
                lastMessageStatus, pinned, null);
    }

    /** Sem a última mensagem detalhada nem fixação. */
    public ConversationResponse(UUID id, UUID channelId, UUID contactId, String externalPhone,
                                ConversationStatus status, ConversationMode mode, LocalDateTime lastMessageAt,
                                String lastMessage, int unreadCount, LocalDateTime createdAt, String contactName,
                                String contactAvatarUrl, String channelName, UUID queueId, String queueName,
                                UUID assigneeId, String assigneeName, LocalDateTime waitingSince,
                                LocalDateTime firstResponseAt, LocalDateTime snoozedUntil, boolean isGroup,
                                ConversationSla sla, MessageWindow window) {
        this(id, channelId, contactId, externalPhone, status, mode, lastMessageAt, lastMessage, unreadCount,
                createdAt, contactName, contactAvatarUrl, channelName, queueId, queueName, assigneeId, assigneeName,
                waitingSince, firstResponseAt, snoozedUntil, isGroup, sla, window, null, null, false, null);
    }

    /** Sem prazo nem janela de 24h. */
    public ConversationResponse(UUID id, UUID channelId, UUID contactId, String externalPhone,
                                ConversationStatus status, ConversationMode mode, LocalDateTime lastMessageAt,
                                String lastMessage, int unreadCount, LocalDateTime createdAt, String contactName,
                                String contactAvatarUrl, String channelName, UUID queueId, String queueName,
                                UUID assigneeId, String assigneeName, LocalDateTime waitingSince,
                                LocalDateTime firstResponseAt, LocalDateTime snoozedUntil, boolean isGroup) {
        this(id, channelId, contactId, externalPhone, status, mode, lastMessageAt, lastMessage, unreadCount,
                createdAt, contactName, contactAvatarUrl, channelName, queueId, queueName, assigneeId, assigneeName,
                waitingSince, firstResponseAt, snoozedUntil, isGroup, null, null, null, null, false, null);
    }
}
