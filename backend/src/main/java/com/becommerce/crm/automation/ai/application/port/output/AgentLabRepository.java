package com.becommerce.crm.automation.ai.application.port.output;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Histórico de versões, modo sombra e conjunto de teste dos agentes (V203). */
public interface AgentLabRepository {

    // Versões ---------------------------------------------------------------
    List<Version> versions(UUID companyId, UUID agentProfileId);

    Optional<Version> version(UUID companyId, UUID agentProfileId, UUID versionId);

    Version addVersion(UUID companyId, UUID agentProfileId, String snapshotJson, UUID createdBy);

    // Modo sombra -----------------------------------------------------------
    void addShadowLog(UUID companyId, UUID agentProfileId, UUID conversationId, UUID inboundMessageId,
                      String suggestedReply);

    List<ShadowLog> shadowLogs(UUID companyId, UUID agentProfileId, int limit);

    // Conjunto de teste -----------------------------------------------------
    List<SuiteConversation> suite(UUID companyId, UUID agentProfileId);

    void addToSuite(UUID companyId, UUID agentProfileId, UUID conversationId);

    void removeFromSuite(UUID companyId, UUID agentProfileId, UUID conversationId);

    /** Conversas recentes com resposta da IA, candidatas ao conjunto de teste. */
    List<SuiteConversation> candidates(UUID companyId, int limit);

    /** Mensagens de texto da conversa em ordem cronológica (somente leitura). */
    List<TranscriptLine> transcript(UUID companyId, UUID conversationId, int limit);

    record Version(UUID id, int versionNumber, String snapshotJson, UUID createdBy, Instant createdAt) {
    }

    record ShadowLog(UUID id, UUID conversationId, String suggestedReply, String humanReply, Instant createdAt) {
    }

    record SuiteConversation(UUID conversationId, String contactName, String phone, Instant lastMessageAt) {
    }

    /** {@code inbound}: mensagem do cliente; senão, resposta (IA ou equipe). */
    record TranscriptLine(boolean inbound, String body, Instant at) {
    }
}
