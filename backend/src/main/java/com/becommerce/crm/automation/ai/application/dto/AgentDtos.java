package com.becommerce.crm.automation.ai.application.dto;

import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository.ChannelLink;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog.ExampleMessage;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.becommerce.crm.automation.ai.domain.UnansweredQuestion;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Contratos REST dos agentes de IA, templates e base de conhecimento (Fase 3). */
public final class AgentDtos {

    private AgentDtos() {
    }

    /** Criação/edição de agente. Na criação incremental bastam avatar, nome, descrição e instruções. */
    public record AgentProfileRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 500) String description,
            @Size(max = 4000) String persona,
            @Size(max = 2000) String objective,
            @Size(max = 500) String tone,
            @Size(max = 8000) String instructions,
            String avatarCategory,
            @Size(max = 60) String avatarId,
            String category,
            List<@Size(max = 500) String> rulesConversation,
            List<@Size(max = 500) String> rulesSystem,
            List<@Size(max = 500) String> rulesVoice,
            Boolean voiceEnabled,
            UUID nextAgentProfileId,
            Boolean active,
            /** Fase 3.1: configuração completa (nula = mantém a atual). O status muda só pelo PATCH. */
            AgentSettings settings) {
    }

    public record AgentProfileResponse(
            UUID id, String name, String description, String persona, String objective, String tone,
            String instructions, String avatarCategory, String avatarId, String category,
            List<String> rulesConversation, List<String> rulesSystem, List<String> rulesVoice,
            boolean voiceEnabled, UUID nextAgentProfileId, String templateCode, boolean active,
            boolean isDefault, List<ChannelView> channels, Instant createdAt, Instant updatedAt,
            AgentSettings settings, Long conversations30d, Long resolvedByAi) {

        public static AgentProfileResponse from(AgentProfile p, List<ChannelView> channels) {
            return from(p, channels, null, null);
        }

        public static AgentProfileResponse from(AgentProfile p, List<ChannelView> channels, AgentSettings settings,
                                                AgentSettingsRepository.Metrics metrics) {
            return new AgentProfileResponse(p.id(), p.name(), p.description(), p.persona(), p.objective(),
                    p.tone(), p.instructions(), p.avatarCategory(), p.avatarId(), p.category(),
                    p.rulesConversation(), p.rulesSystem(), p.rulesVoice(), p.voiceEnabled(),
                    p.nextAgentProfileId(), p.templateCode(), p.active(), p.isDefault(), channels,
                    p.createdAt(), p.updatedAt(), settings,
                    metrics == null ? 0L : metrics.conversations(), metrics == null ? 0L : metrics.resolvedByAi());
        }
    }

    public record ChannelView(UUID id, String name, String externalId, String status, String type,
                              UUID agentProfileId) {

        public static ChannelView from(ChannelLink c) {
            return new ChannelView(c.channelId(), c.name(), c.externalId(), c.status(), c.type(),
                    c.agentProfileId());
        }
    }

    public record AgentsOverview(long totalAgents, long activeAgents, long conversationsLast30Days,
                                 List<AgentProfileResponse> agents, List<ChannelView> channels) {
    }

    public record ActiveRequest(boolean active) {
    }

    /** {@code agentProfileId} nulo desvincula o número (volta a usar o agente padrão). */
    public record ChannelLinkRequest(UUID agentProfileId) {
    }

    public record DependencyView(String code, String label, boolean connected) {
    }

    public record TemplateView(
            String code, String name, String category, String description, String avatarCategory,
            String avatarId, String status, List<DependencyView> dependencies, List<String> rulesConversation,
            List<String> rulesSystem, List<String> rulesVoice, List<ExampleMessage> exampleConversation,
            String nextTemplateCode, String nextTemplateName) {
    }

    public record KnowledgeDocumentRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 200000) String content,
            String sourceType,
            UUID agentProfileId,
            Boolean active,
            UUID topicId) {
    }

    public record KnowledgeDocumentResponse(UUID id, UUID agentProfileId, String title, String content,
                                            String sourceType, boolean active, Instant createdAt, UUID topicId,
                                            String sourceUrl, String processingStatus) {

        public static KnowledgeDocumentResponse from(KnowledgeDocument d) {
            return new KnowledgeDocumentResponse(d.id(), d.agentProfileId(), d.title(), d.content(),
                    d.sourceType(), d.active(), d.createdAt(), d.topicId(), d.sourceUrl(), d.processingStatus());
        }
    }

    public record UnansweredQuestionResponse(UUID id, UUID agentProfileId, UUID conversationId,
                                             String questionText, String answerText, String status,
                                             Instant createdAt) {

        public static UnansweredQuestionResponse from(UnansweredQuestion q) {
            return new UnansweredQuestionResponse(q.id(), q.agentProfileId(), q.conversationId(),
                    q.questionText(), q.answerText(), q.status(), q.createdAt());
        }
    }

    /** Responder uma pergunta: a resposta vira FAQ na base (global ou do agente da pergunta). */
    public record AnswerQuestionRequest(@NotBlank @Size(max = 5000) String answer) {
    }
}
