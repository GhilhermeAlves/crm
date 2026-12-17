package com.becommerce.crm.automation.ai.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * Resposta do chat do assistente de IA (AI-01).
 *
 * <p>AI-05: {@code actions} lista as propostas de escrita criadas durante esta
 * chamada (vazio para mensagens normais). Campo aditivo - o contrato anterior
 * (conversationId/message/provider) permanece inalterado.</p>
 *
 * <p>{@code reply} traz a mensagem gravada, com custo e apuração.</p>
 */
public record AiChatResponse(
        UUID conversationId,
        String message,
        String provider,
        List<AiActionResponse> actions,
        AiMessageResponse reply
) {

    public AiChatResponse(UUID conversationId, String message, String provider, List<AiActionResponse> actions) {
        this(conversationId, message, provider, actions, null);
    }

    public AiChatResponse(UUID conversationId, String message, String provider) {
        this(conversationId, message, provider, List.of());
    }
}