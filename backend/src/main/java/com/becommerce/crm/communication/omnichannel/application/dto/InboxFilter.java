package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ChannelType;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Filtros da lista do Inbox. Todos opcionais: {@code tab} nulo lista todas;
 * {@code q} busca por telefone (dígitos) ou nome do contato; {@code group} separa
 * grupos de conversas individuais; {@code lastFrom}/{@code lastTo} limitam o dia da
 * última mensagem (inclusive).
 */
public record InboxFilter(InboxTab tab, String q, UUID channelId, ChannelType channelType, UUID queueId,
                          boolean oldestFirst, UUID assigneeId, Boolean group, boolean unreadOnly,
                          LocalDate lastFrom, LocalDate lastTo, WindowFilter window, UUID tagId) {

    public InboxFilter(InboxTab tab, String q, UUID channelId, ChannelType channelType, UUID queueId,
                       boolean oldestFirst) {
        this(tab, q, channelId, channelType, queueId, oldestFirst, null, null, false, null, null, null,
                null);
    }

    public static InboxFilter none() {
        return new InboxFilter(null, null, null, null, null, false);
    }
}
