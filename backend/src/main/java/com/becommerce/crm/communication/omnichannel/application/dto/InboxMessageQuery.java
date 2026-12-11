package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ChannelType;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Busca nas mensagens de todas as conversas. Todas as palavras precisam aparecer;
 * entre aspas, vale a frase exata. Sem {@code seeAll}, só entram as conversas do
 * próprio usuário e as que estão sem responsável.
 */
public record InboxMessageQuery(String text, LocalDate from, LocalDate to, ChannelType channelType, UUID queueId,
                                UUID assigneeId, boolean seeAll) {
}
