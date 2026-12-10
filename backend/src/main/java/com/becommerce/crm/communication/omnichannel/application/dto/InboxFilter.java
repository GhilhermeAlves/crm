package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ChannelType;

import java.util.UUID;

/**
 * Filtros da lista do Inbox. Todos opcionais: {@code tab} nulo lista todas;
 * {@code q} busca por telefone (dígitos) ou nome do contato.
 */
public record InboxFilter(InboxTab tab, String q, UUID channelId, ChannelType channelType, UUID queueId,
                          boolean oldestFirst) {

    public static InboxFilter none() {
        return new InboxFilter(null, null, null, null, null, false);
    }
}
