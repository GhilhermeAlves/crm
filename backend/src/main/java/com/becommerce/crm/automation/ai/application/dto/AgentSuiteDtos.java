package com.becommerce.crm.automation.ai.application.dto;

import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Contratos da configuração completa do agente (Fase 3.1). */
public final class AgentSuiteDtos {

    private AgentSuiteDtos() {
    }

    public record ReadinessItem(String code, String label, boolean ok) {
    }

    /** {@code blockers} impedem ligar; {@code recommendations} não impedem. */
    public record Readiness(int readinessPercent, List<ReadinessItem> blockers,
                            List<ReadinessItem> recommendations) {
    }

    public record StatusRequest(@NotBlank String status) {
    }

    public record ProposeIntentsRequest(@NotBlank @Size(max = 4000) String description) {
    }

    public record ProposeIntentsResponse(List<AgentSettings.AgentIntent> intents) {
    }

    public record SandboxMessage(@NotBlank String role, @NotBlank @Size(max = 4000) String content) {
    }

    public record SandboxRequest(@Size(min = 1, max = 40) List<SandboxMessage> messages) {
    }

    /** Trecho da base de conhecimento que foi para o prompt da resposta (título › seção e o texto). */
    public record KnowledgeSourceView(String title, String content) {
    }

    /** {@code sources}: trechos da base consultados para esta resposta; vazio quando a base não tinha nada. */
    public record SandboxResponse(String reply, Instant testedAt, List<KnowledgeSourceView> sources) {
    }

    public record VersionView(UUID id, int versionNumber, UUID createdBy, Instant createdAt,
                              Map<String, Object> snapshot) {
    }

    public record SuiteConversationView(UUID conversationId, String contactName, String phone,
                                        Instant lastMessageAt) {
    }

    public record SuiteAddRequest(List<UUID> conversationIds) {
    }

    public record SuiteMessageResult(String customerText, String previousReply, String newReply,
                                     List<KnowledgeSourceView> sources) {
    }

    public record SuiteConversationResult(UUID conversationId, List<SuiteMessageResult> messages, String error) {
    }

    public record SuiteRunResponse(List<SuiteConversationResult> conversations, Instant ranAt) {
    }

    public record ShadowLogView(UUID id, UUID conversationId, String suggestedReply, String humanReply,
                                Instant createdAt) {
    }

    public record TopicView(UUID id, UUID agentProfileId, String name, Instant createdAt) {
    }

    public record TopicRequest(@NotBlank @Size(max = 120) String name, UUID agentProfileId) {
    }

    /** Site ou vídeo do YouTube: guardado como fonte, aguardando processamento. */
    public record SourceUrlRequest(@NotBlank @Size(max = 2000) String url, @Size(max = 200) String title,
                                   UUID agentProfileId, UUID topicId) {
    }

    /** Pergunta e resposta sugeridas pela IA a partir de um documento da base (ainda não gravadas). */
    public record FaqSuggestion(String question, String answer) {
    }

    /** {@code partial}: o documento é maior do que o lido para gerar as sugestões. */
    public record FaqSuggestionsResponse(List<FaqSuggestion> items, boolean partial) {
    }

    public record FaqItem(@NotBlank @Size(max = 200) String question, @NotBlank @Size(max = 2000) String answer) {
    }

    public record FaqSaveRequest(@NotNull @Size(min = 1, max = 30) List<@Valid FaqItem> items) {
    }

    public record AppCategoryView(String code, String label, String description, List<String> neverDo) {
    }

    /** Formato de exportação/importação {@code sender.agent} versão 1. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record SenderAgentFile(String format, int version, Instant exportedAt, SenderAgent agent,
                                  Map<String, Object> references, List<Object> intentsWithSecretHeaders) {
    }

    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record SenderAgent(
            String name,
            String avatar,
            String description,
            String model,
            BigDecimal temperature,
            String instructions,
            String greeting,
            String tone,
            String length,
            Boolean useEmojis,
            String language,
            Boolean fallbackToHuman,
            Integer memory,
            String businessHoursConfigId,
            String outOfHours,
            List<String> forbiddenSubjects,
            Integer attemptLimit,
            Integer typingWaitSeconds,
            Boolean understandAudio,
            Boolean agendaEnabled,
            Boolean voiceReply,
            String voice,
            Boolean answerCalls,
            String callVoice,
            String callPace,
            List<AgentSettings.AgentIntent> intents) {
    }
}
