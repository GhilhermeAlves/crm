package com.becommerce.crm.automation.ai.application.dto;

import com.becommerce.crm.automation.ai.domain.AiMessage;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Mensagem de uma conversa do assistente de IA (AI-04). {@code role} indica o
 * emissor (user/assistant) e {@code content} o texto trocado.
 */
public record AiMessageResponse(
        UUID id,
        UUID conversationId,
        String role,
        String content,
        LocalDateTime createdAt,
        BigDecimal costBrl,
        List<String> sources,
        boolean unanswered,
        String feedback
) {

    public AiMessageResponse(UUID id, UUID conversationId, String role, String content, LocalDateTime createdAt) {
        this(id, conversationId, role, content, createdAt, null, List.of(), false, null);
    }

    public static AiMessageResponse from(AiMessage message) {
        return new AiMessageResponse(
                message.getId(),
                message.getConversationId(),
                message.getRole(),
                message.getContent(),
                message.getCreatedAt(),
                message.getAssessment().costBrl(),
                splitSources(message.getAssessment().sources()),
                message.getAssessment().unanswered(),
                message.getAssessment().feedback());
    }

    static List<String> splitSources(String sources) {
        return sources == null || sources.isBlank() ? List.of() : List.of(sources.split(","));
    }
}