package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;

/**
 * Prazos do protocolo aberto. {@code paused}: a contagem está parada (em espera ou com o
 * assistente), e os limites mostrados ainda vão andar.
 */
public record ConversationSla(LocalDateTime firstRespondedAt, LocalDateTime firstAttentionAt,
                              LocalDateTime firstCriticalAt, LocalDateTime resolutionAttentionAt,
                              LocalDateTime resolutionCriticalAt, boolean paused) {
}
