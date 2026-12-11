package com.becommerce.crm.communication.omnichannel.domain;

/** O que pode aparecer no registro da conversa. */
public enum ConversationEventType {
    TICKET_OPENED,
    STARTED,
    ACCEPTED,
    ASSIGNED,
    UNASSIGNED,
    RETURNED_TO_ASSISTANT,
    SECTOR_CHANGED,
    SNOOZED,
    SET_PENDING,
    MARKED_UNREAD,
    RESOLVED,
    DEADLINE_ATTENTION,
    DEADLINE_CRITICAL,
    MESSAGE_SCHEDULED,
    SCHEDULE_CANCELED,
    SCHEDULE_FAILED,
    /** O assistente passa a ignorar as mensagens anteriores a este ponto. */
    AI_RESTARTED
}
