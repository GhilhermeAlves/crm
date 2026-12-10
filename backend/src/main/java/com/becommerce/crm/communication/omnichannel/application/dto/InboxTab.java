package com.becommerce.crm.communication.omnichannel.application.dto;

/** Abas do Inbox (layout ClickMassa). */
public enum InboxTab {
    /** Atendimento humano com o usuário atual como dono. */
    MINE,
    /** Atendimento humano sem dono: aguardando alguém aceitar. */
    PENDING,
    /** IA autônoma atendendo. */
    AI,
    /** Adiadas até uma data. */
    SNOOZED,
    /** Encerradas. */
    RESOLVED,
    /** Todas as conversas, de qualquer dono e estado (só para quem gerencia o Inbox). */
    ALL
}
