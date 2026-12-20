package com.becommerce.crm.automation.ai.domain;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Um agente de IA da empresa (V202). Uma empresa tem N perfis; o perfil padrão
 * ({@code isDefault}) nasceu do {@code agent_config} legado. Cada número de
 * WhatsApp pode apontar para um perfil; sem vínculo, vale o padrão. As chaves
 * gerais (IA ligada, auto-resposta, modelo, cooldown) continuam no
 * {@link AgentConfig} da empresa.
 */
public record AgentProfile(
        UUID id,
        UUID companyId,
        String name,
        String description,
        String persona,
        String objective,
        String tone,
        String instructions,
        String avatarCategory,
        String avatarId,
        String category,
        List<String> rulesConversation,
        List<String> rulesSystem,
        List<String> rulesVoice,
        boolean voiceEnabled,
        UUID nextAgentProfileId,
        String templateCode,
        boolean active,
        boolean isDefault,
        Instant createdAt,
        Instant updatedAt) {

    public static final Set<String> CATEGORIES = Set.of("VENDAS", "AGENDA", "COBRANCA", "ATENDIMENTO", "POS_VENDA", "EMAIL");
    public static final Set<String> AVATAR_CATEGORIES = Set.of("PESSOAS", "ILUSTRADO", "ROBOS", "EMOJIS");

    public AgentProfile {
        rulesConversation = rulesConversation == null ? List.of() : List.copyOf(rulesConversation);
        rulesSystem = rulesSystem == null ? List.of() : List.copyOf(rulesSystem);
        rulesVoice = rulesVoice == null ? List.of() : List.copyOf(rulesVoice);
    }

    /** Agente de e-mail: escreve em campanhas e workflows, nunca responde conversa. */
    public boolean isEmailAgent() {
        return "EMAIL".equals(category);
    }

    /**
     * Aplica a identidade e o comportamento deste perfil sobre a configuração
     * geral da empresa. O resultado é usado só em memória pelo runtime.
     */
    public AgentConfig applyTo(AgentConfig base, String handoffTargetName) {
        List<String> rules = new java.util.ArrayList<>(rulesConversation);
        rules.addAll(rulesSystem);
        if (voiceEnabled) {
            rules.addAll(rulesVoice);
        }
        List<String> lines = instructions == null ? List.of()
                : instructions.lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
        AgentConfig copy = AgentConfig.reconstitute(base.getId(), base.getCompanyId(), base.isAiEnabled(),
                base.isAllowAutoReply(), base.getSystemPrompt(), base.getModel(), base.getTemperature(),
                base.getMaxTokens(), base.getCooldownMinutes(), base.getMaxChars(), base.getCreatedAt(),
                base.getUpdatedAt());
        copy.withVoiceReplyMode(voiceEnabled ? base.getVoiceReplyMode() : VoiceReplyMode.NEVER);
        copy.withProfile(new AgentIdentity(name, description, persona),
                new AgentBehavior(objective, tone, rules, lines),
                base.isMemoryEnabled(), base.isHumanTransferEnabled());
        return copy.withRouting(id, handoffTargetName);
    }
}
