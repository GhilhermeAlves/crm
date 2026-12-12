package com.becommerce.crm.automation.ai.application.dto;

import java.util.UUID;

/** Resumo de uma conversa do atendimento, feito pela IA na hora do pedido. */
public record ConversationSummaryResponse(UUID conversationId, String summary, int messageCount) {
}
