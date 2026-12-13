package com.becommerce.crm.automation.ai.domain;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Texto/FAQ da base de conhecimento; {@code agentProfileId} nulo = vale para todos os agentes. */
public record KnowledgeDocument(
        UUID id,
        UUID companyId,
        UUID agentProfileId,
        String title,
        String content,
        String sourceType,
        boolean active,
        Instant createdAt,
        UUID topicId,
        String sourceUrl,
        String processingStatus) {

    public static final Set<String> SOURCE_TYPES = Set.of("TEXT", "FAQ", "FILE", "SITE", "YOUTUBE");

    /** Compatível com a Fase 3: sem assunto, sem URL, pronto. */
    public KnowledgeDocument(UUID id, UUID companyId, UUID agentProfileId, String title, String content,
                             String sourceType, boolean active, Instant createdAt) {
        this(id, companyId, agentProfileId, title, content, sourceType, active, createdAt, null, null, "READY");
    }
}
