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
    AI_RESTARTED,
    /** Fluxo iniciado na conversa (detalhe: nome do fluxo). */
    FLOW_STARTED,
    FLOW_FINISHED,
    /** Fluxo parado: por alguém, porque o cliente respondeu ou por falha (detalhe: motivo). */
    FLOW_STOPPED
}
