package com.becommerce.crm.automation.ai.application.guardrail;

import com.becommerce.crm.automation.ai.domain.AgentBehavior;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.VoiceReplyMode;

import java.util.ArrayList;
import java.util.List;

/**
 * Monta as regras invioláveis e de estilo do agente a partir da configuração
 * completa (V203) e aplica modelo e criatividade. As regras invioláveis vêm
 * primeiro: regra comercial, assuntos proibidos e bloqueios dos apps.
 */
public final class AgentGuardrails {

    public static final String COMMERCIAL_RULE = "Sobre preço, prazo, disponibilidade, troca e garantia, "
            + "responda EXCLUSIVAMENTE com base no que está cadastrado na Base de Conhecimento ou nas tools "
            + "autorizadas.";

    /** A saudação configurada é colada antes da 1ª resposta: o modelo não cumprimenta de novo. */
    public static final String GREETING_RULE = "A saudação de abertura (com o seu nome) já é enviada "
            + "automaticamente antes da sua primeira resposta: não cumprimente nem se apresente de novo; "
            + "responda direto ao que a pessoa escreveu.";

    private AgentGuardrails() {
    }

    public static List<String> rules(AgentSettings s) {
        List<String> rules = new ArrayList<>();
        rules.add("[INVIOLÁVEL] " + COMMERCIAL_RULE);
        for (String topic : s.forbiddenTopics()) {
            rules.add("[INVIOLÁVEL] Não fale sobre: " + topic + ". Diga educadamente que não pode ajudar com isso.");
        }
        for (String code : s.connectedAppCategories()) {
            AgentAppCategories.find(code).ifPresent(c ->
                    c.neverDo().forEach(n -> rules.add("[INVIOLÁVEL] " + c.label() + ": " + n)));
        }
        String tone = switch (s.toneOfVoice()) {
            case "FORMAL" -> "Use tom formal e trate o cliente por senhor/senhora.";
            case "DIVERTIDO" -> "Use tom leve e bem-humorado, sem exageros.";
            case "OBJETIVO" -> "Seja objetivo: vá direto ao ponto.";
            default -> "Use tom amigável e acolhedor.";
        };
        rules.add(tone);
        String length = switch (s.responseLength()) {
            case "CURTAS" -> "Responda com no máximo 2 frases curtas.";
            case "DETALHADAS" -> "Pode responder com mais detalhes quando ajudar o cliente.";
            default -> "Responda com tamanho equilibrado: claro, sem textos longos.";
        };
        rules.add(length);
        rules.add(s.behaviorFlags().useEmojis() ? "Pode usar emojis com moderação." : "Não use emojis.");
        rules.add("DETECTAR_AUTO".equals(s.languageMode())
                ? "Responda no idioma em que o cliente escrever."
                : "Responda em português do Brasil.");
        if (s.behaviorFlags().handoffOnUnknown()) {
            rules.add("Se não souber responder, diga que vai passar para a equipe.");
        }
        if (s.greetingMessage() != null && !s.greetingMessage().isBlank()) {
            rules.add(GREETING_RULE);
        }
        for (AgentSettings.AgentIntent intent : s.intents()) {
            rules.add(intentRule(intent));
        }
        if (!s.behaviorFlags().canSchedule()) {
            rules.add("Não marque, remarque nem cancele horários: encaminhe para a equipe.");
        }
        return rules;
    }

    /** "Intenção X — quando ... (ex.: "a", "b"): faça ...". */
    static String intentRule(AgentSettings.AgentIntent intent) {
        StringBuilder r = new StringBuilder("Intenção \"").append(intent.name()).append('"');
        if (intent.description() != null && !intent.description().isBlank()) {
            r.append(" — ").append(intent.description().strip());
        }
        if (!intent.examples().isEmpty()) {
            r.append(" (ex.: ").append(String.join("; ", intent.examples().stream().limit(3).toList())).append(')');
        }
        if (intent.action() != null && !intent.action().isBlank()) {
            r.append(": ").append(intent.action().strip());
        }
        return r.append('.').toString();
    }

    /** Aplica regras, modelo, criatividade e voz sobre uma configuração já roteada. */
    public static AgentConfig apply(AgentConfig base, AgentSettings s) {
        List<String> rules = new ArrayList<>(rules(s));
        rules.addAll(base.getBehavior().rules());
        AgentConfig copy = AgentConfig.reconstitute(base.getId(), base.getCompanyId(), base.isAiEnabled(),
                base.isAllowAutoReply(), base.getSystemPrompt(), s.modelName(),
                s.temperature() == null ? base.getTemperature() : s.temperature().doubleValue(),
                base.getMaxTokens(), base.getCooldownMinutes(), base.getMaxChars(), base.getCreatedAt(),
                base.getUpdatedAt());
        copy.withVoiceReplyMode(s.behaviorFlags().replyWithAudio() ? VoiceReplyMode.MIRROR : VoiceReplyMode.NEVER);
        AgentBehavior b = base.getBehavior();
        copy.withProfile(base.getIdentity(), new AgentBehavior(b.objective(), b.tone(), rules, b.instructions()),
                base.isMemoryEnabled(), base.isHumanTransferEnabled());
        copy.withRouting(base.getProfileId(), base.getHandoffTargetName());
        copy.withRuntimeOptions(s.shadowModeEnabled(), s.greetingMessage(), s.memoryWindow(),
                s.behaviorFlags().understandAudio());
        copy.withOutOfHoursAction("HORARIO_COMERCIAL_CONTA".equals(s.businessHoursMode()) ? s.outOfHoursAction()
                : null);
        return copy;
    }
}
