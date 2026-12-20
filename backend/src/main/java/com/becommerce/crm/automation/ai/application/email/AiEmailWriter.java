package com.becommerce.crm.automation.ai.application.email;

import com.becommerce.crm.automation.ai.application.agent.AgentContextRenderer;
import com.becommerce.crm.automation.ai.application.guardrail.AgentGuardrails;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** A Eva escreve assunto e corpo para uma pessoa, com as regras do agente escolhido. */
@Service
public class AiEmailWriter {

    static final int MAX_SUBJECT = 120;
    static final int MAX_BODY = 4000;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AgentProfileRepository profiles;
    private final AgentSettingsRepository settings;
    private final AgentConfigRepository agentConfigs;
    private final AiChatFailover ai;

    public AiEmailWriter(AgentProfileRepository profiles, AgentSettingsRepository settings,
                         AgentConfigRepository agentConfigs, AiChatFailover ai) {
        this.profiles = profiles;
        this.settings = settings;
        this.agentConfigs = agentConfigs;
        this.ai = ai;
    }

    public EmailDraft write(UUID companyId, UUID agentProfileId, String objective, EmailContext ctx) {
        AgentProfile profile = profiles.findById(companyId, agentProfileId)
                .orElseThrow(() -> new EmailDraftException("Agente de e-mail não encontrado."));
        AgentConfig base = agentConfigs.findByCompanyId(companyId).orElseGet(() ->
                AgentConfig.create(companyId, true, true, null, null, null, null, 0, 4000));
        AgentSettings s = settings.find(companyId, agentProfileId)
                .orElse(AgentSettings.defaults(AgentSettings.SO_EM_FLUXOS));
        AgentConfig config = AgentGuardrails.apply(profile.applyTo(base, null), s);

        List<AiProvider.ChatMessage> messages = List.of(
                new AiProvider.ChatMessage("system", system(config, ctx)),
                new AiProvider.ChatMessage("user", user(objective, ctx)));
        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, null, messages, List.of())
                .withParams(new AiProvider.GenerationParams(config.getModel(), config.getTemperature(), 1200, null))
                .withUsage(AiUsageSource.AGENT, "agent.email", agentProfileId.toString()));
        return parse(result == null ? null : result.content());
    }

    /** Mesma camada de identidade, comportamento e regras que o agente do WhatsApp recebe. */
    static String system(AgentConfig config, EmailContext ctx) {
        String agent = AgentTemplateCatalog.fillCompany(AgentContextRenderer.agentConfiguration(config),
                ctx.companyName());
        return (agent == null ? "" : agent + "\n\n")
                + "Você escreve um e-mail, não uma mensagem de WhatsApp.\n"
                + "Responda só com JSON: {\"assunto\": \"...\", \"corpo\": \"...\"}. "
                + "Corpo em texto puro, sem HTML nem markdown, parágrafos separados por linha em branco.";
    }

    static String user(String objective, EmailContext ctx) {
        StringBuilder b = new StringBuilder("Objetivo do e-mail: ").append(objective).append("\n\n");
        b.append("Pessoa: ").append(ctx.fullName()).append(" (chame de ").append(ctx.firstName()).append(")\n");
        b.append("Empresa que envia: ").append(ctx.companyName() == null ? "nossa empresa" : ctx.companyName()).append('\n');
        if (ctx.opportunity() != null) {
            b.append("Negócio: ").append(ctx.opportunity()).append('\n');
        }
        if (!ctx.recentMessages().isEmpty()) {
            b.append("\nÚltimas mensagens no WhatsApp:\n");
            ctx.recentMessages().forEach(m -> b.append("- ").append(m).append('\n'));
        }
        if (!ctx.catalog().isEmpty()) {
            b.append("\nCatálogo (única fonte de preço):\n");
            ctx.catalog().forEach(c -> b.append("- ").append(c).append('\n'));
        }
        if (ctx.previousSubject() != null) {
            b.append("\nJá enviamos um e-mail com o assunto \"").append(ctx.previousSubject())
                    .append("\" e não tivemos resposta: não repita o texto, retome com outra abordagem.\n");
        }
        return b.toString();
    }

    static EmailDraft parse(String content) {
        if (content == null || content.isBlank()) {
            throw new EmailDraftException("A IA não devolveu o e-mail.");
        }
        String json = content.strip();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new EmailDraftException("A IA não devolveu o e-mail no formato esperado.");
        }
        try {
            JsonNode node = JSON.readTree(json.substring(start, end + 1));
            String subject = text(node, "assunto");
            String body = text(node, "corpo");
            if (subject == null || body == null) {
                throw new EmailDraftException("A IA devolveu o e-mail sem assunto ou sem corpo.");
            }
            return new EmailDraft(cut(subject, MAX_SUBJECT), cut(body, MAX_BODY));
        } catch (JsonProcessingException e) {
            throw new EmailDraftException("A IA não devolveu o e-mail no formato esperado.");
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() || v.asText().isBlank() ? null : v.asText().strip();
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
