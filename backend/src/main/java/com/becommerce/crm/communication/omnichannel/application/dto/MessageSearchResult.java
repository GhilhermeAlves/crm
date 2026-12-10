package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Mensagem encontrada na pesquisa dentro da conversa. {@code position} é quantas
 * mensagens são mais novas que ela: diz até onde a tela precisa carregar.
 */
public record MessageSearchResult(UUID id, LocalDateTime createdAt, long position) {
}
