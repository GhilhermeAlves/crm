package com.becommerce.crm.automation.ai.domain;

import java.time.Instant;
import java.util.UUID;

/** Pergunta de cliente que o agente não soube responder (status OPEN, ANSWERED ou IGNORED). */
public record UnansweredQuestion(
        UUID id,
        UUID companyId,
        UUID agentProfileId,
        UUID conversationId,
        String questionText,
        String answerText,
        String status,
        Instant createdAt) {
}
