package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.agent.AgentContextBuilder;
import com.becommerce.crm.automation.ai.application.agent.AgentContextRenderer;
import com.becommerce.crm.automation.ai.application.agent.AgentMarkers;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.agent.context.AgentContext;
import com.becommerce.crm.automation.ai.application.agent.context.AgentRuntimeInput;
import com.becommerce.crm.automation.ai.application.agent.context.ConversationHistory;
import com.becommerce.crm.automation.ai.application.agent.context.KnowledgeContext;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.KnowledgeSourceView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.ProposeIntentsResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SandboxMessage;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SandboxResponse;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.ShadowLogView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteConversationResult;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteConversationView;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteMessageResult;
import com.becommerce.crm.automation.ai.application.dto.AgentSuiteDtos.SuiteRunResponse;
import com.becommerce.crm.automation.ai.application.guardrail.AgentGuardrails;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository.TranscriptLine;
import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.AgentSettings.AgentIntent;
import com.becommerce.crm.automation.ai.domain.AiAgentNotFoundException;
import com.becommerce.crm.automation.ai.domain.AiAgentValidationException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyRepository;
import org.springframework.beans.factory.annotation.Autowired;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ferramentas de teste e ajuste do agente (Fase 3.1): propor intenções com IA,
 * conversa de teste ("Testar"), conjunto de teste (regressão) e modo sombra.
 *
 * <p>Nada aqui envia mensagem nem altera conversas: as respostas são geradas em
 * memória, sem ferramentas (tools), com a configuração atual do agente.</p>
 */
@Service
public class AgentLabService {

    private static final Logger log = LoggerFactory.getLogger(AgentLabService.class);

    static final int SUITE_MAX_CONVERSATIONS = 10;
    static final int SUITE_MAX_TURNS = 6;
    static final int TRANSCRIPT_LIMIT = 80;
    static final int CANDIDATES_LIMIT = 50;

    static final String INTENTS_PROMPT = """
            Você ajuda a configurar um atendente virtual de WhatsApp de uma empresa brasileira.
            A partir da descrição, proponha de 3 a 8 intenções (o que os clientes querem).
            Responda SOMENTE com JSON, sem texto antes ou depois, neste formato:
            {"intents":[{"name":"Nome curto","description":"Quando o cliente...","examples":["frase 1","frase 2"],
            "action":"O que o agente deve fazer"}]}""";

    private final AgentProfileRepository profiles;
    private final AgentSettingsRepository settings;
    private final AgentLabRepository lab;
    private final AgentConfigRepository agentConfigs;
    private final AgentContextBuilder contextBuilder;
    private final AiChatFailover ai;
    private final ObjectMapper mapper;
    private CompanyRepository companyRepository;

    @Autowired(required = false)
    void setCompanyRepository(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    public AgentLabService(AgentProfileRepository profiles, AgentSettingsRepository settings, AgentLabRepository lab,
                           AgentConfigRepository agentConfigs, AgentContextBuilder contextBuilder,
                           AiChatFailover ai, ObjectMapper mapper) {
        this.profiles = profiles;
        this.settings = settings;
        this.lab = lab;
        this.agentConfigs = agentConfigs;
        this.contextBuilder = contextBuilder;
        this.ai = ai;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ intenções

    /** Propõe intenções a partir de texto livre. Não grava: só vale quando o agente for salvo. */
    public ProposeIntentsResponse proposeIntents(UUID companyId, UUID userId, UUID agentId, String description) {
        AgentProfileService.inTenant(companyId, () -> require(companyId, agentId));
        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, userId, List.of(
                new AiProvider.ChatMessage("system", INTENTS_PROMPT),
                new AiProvider.ChatMessage("user", description.strip())),
                List.of(), new AiProvider.GenerationParams(null, 0.3, 900, null))
                .withUsage(AiUsageSource.COPILOT, "copilot.agent_intents", agentId.toString()));
        return new ProposeIntentsResponse(parseIntents(result == null ? null : result.content()));
    }

    List<AgentIntent> parseIntents(String content) {
        if (content == null || content.isBlank()) {
            throw new AiAgentValidationException("A IA não devolveu intenções. Tente de novo.");
        }
        String json = content.strip();
        int start = json.indexOf('{');
        int end = json.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiAgentValidationException("A IA devolveu intenções fora do formato. Tente de novo.");
        }
        try {
            JsonNode items = mapper.readTree(json.substring(start, end + 1)).path("intents");
            List<AgentIntent> out = new ArrayList<>();
            for (JsonNode n : items) {
                String name = n.path("name").asText("").strip();
                if (name.isEmpty()) {
                    continue;
                }
                List<String> examples = new ArrayList<>();
                n.path("examples").forEach(e -> examples.add(e.asText()));
                out.add(new AgentIntent(name, n.path("description").asText(null), examples,
                        n.path("action").asText(null)));
            }
            return out;
        } catch (JsonProcessingException e) {
            throw new AiAgentValidationException("A IA devolveu intenções fora do formato. Tente de novo.");
        }
    }

    // ------------------------------------------------------------------ testar

    /** Conversa de teste com o agente; marca o agente como testado. */
    public SandboxResponse sandbox(UUID companyId, UUID agentId, List<SandboxMessage> messages) {
        if (messages == null || messages.isEmpty() || !"user".equals(messages.get(messages.size() - 1).role())) {
            throw new AiAgentValidationException("A última mensagem do teste precisa ser do cliente.");
        }
        AgentConfig config = AgentProfileService.inTenant(companyId, () -> configFor(companyId, agentId));
        List<ConversationHistory.Entry> history = messages.subList(0, messages.size() - 1).stream()
                .map(m -> new ConversationHistory.Entry("user".equals(m.role()) ? "user" : "assistant", m.content()))
                .toList();
        Generated reply = generate(config, companyId, null, messages.get(messages.size() - 1).content(), history,
                "agent.sandbox");
        AgentProfileService.inTenant(companyId, () -> {
            settings.markTested(companyId, agentId);
            return null;
        });
        return new SandboxResponse(reply.text(), Instant.now(), reply.sources());
    }

    // ------------------------------------------------------------------ conjunto de teste

    public List<SuiteConversationView> suite(UUID companyId, UUID agentId) {
        return AgentProfileService.inTenant(companyId, () -> {
            require(companyId, agentId);
            return lab.suite(companyId, agentId).stream().map(AgentLabService::view).toList();
        });
    }

    public List<SuiteConversationView> candidates(UUID companyId) {
        return AgentProfileService.inTenant(companyId, () -> lab.candidates(companyId, CANDIDATES_LIMIT).stream()
                .map(AgentLabService::view).toList());
    }

    public List<SuiteConversationView> addToSuite(UUID companyId, UUID agentId, List<UUID> conversationIds) {
        return AgentProfileService.inTenant(companyId, () -> {
            require(companyId, agentId);
            if (conversationIds != null) {
                conversationIds.forEach(id -> lab.addToSuite(companyId, agentId, id));
            }
            return lab.suite(companyId, agentId).stream().map(AgentLabService::view).toList();
        });
    }

    public void removeFromSuite(UUID companyId, UUID agentId, UUID conversationId) {
        AgentProfileService.inTenant(companyId, () -> {
            lab.removeFromSuite(companyId, agentId, conversationId);
            return null;
        });
    }

    /**
     * Reprocessa em memória as mensagens dos clientes das conversas do conjunto
     * com a configuração atual. Nada é enviado nem gravado nas conversas.
     */
    public SuiteRunResponse runSuite(UUID companyId, UUID agentId) {
        record Loaded(UUID conversationId, List<TranscriptLine> lines) {
        }
        AgentConfig config = AgentProfileService.inTenant(companyId, () -> configFor(companyId, agentId));
        List<Loaded> loaded = AgentProfileService.inTenant(companyId, () -> lab.suite(companyId, agentId).stream()
                .limit(SUITE_MAX_CONVERSATIONS)
                .map(c -> new Loaded(c.conversationId(), lab.transcript(companyId, c.conversationId(),
                        TRANSCRIPT_LIMIT)))
                .toList());
        if (loaded.isEmpty()) {
            throw new AiAgentValidationException("O conjunto de teste está vazio. Escolha conversas primeiro.");
        }
        List<SuiteConversationResult> results = new ArrayList<>();
        for (Loaded c : loaded) {
            try {
                results.add(new SuiteConversationResult(c.conversationId(),
                        replay(config, companyId, c.lines()), null));
            } catch (RuntimeException e) {
                log.warn("Conjunto de teste: falha na conversa {} (company={}): {}", c.conversationId(), companyId,
                        e.getMessage());
                results.add(new SuiteConversationResult(c.conversationId(), List.of(),
                        "Não foi possível reprocessar esta conversa: " + e.getMessage()));
            }
        }
        AgentProfileService.inTenant(companyId, () -> {
            settings.markTested(companyId, agentId);
            return null;
        });
        return new SuiteRunResponse(results, Instant.now());
    }

    /** Uma resposta nova para cada uma das últimas mensagens do cliente (agrupadas por vez). */
    List<SuiteMessageResult> replay(AgentConfig config, UUID companyId, List<TranscriptLine> lines) {
        List<Integer> turns = customerTurns(lines);
        List<Integer> last = turns.subList(Math.max(0, turns.size() - SUITE_MAX_TURNS), turns.size());
        List<SuiteMessageResult> out = new ArrayList<>();
        for (int index : last) {
            List<ConversationHistory.Entry> history = lines.subList(0, index).stream()
                    .map(l -> new ConversationHistory.Entry(l.inbound() ? "user" : "assistant", l.body()))
                    .toList();
            String previous = null;
            for (int j = index + 1; j < lines.size(); j++) {
                if (!lines.get(j).inbound()) {
                    previous = lines.get(j).body();
                    break;
                }
            }
            String customer = lines.get(index).body();
            Generated generated = generate(config, companyId, null, customer, history, "agent.test_suite");
            out.add(new SuiteMessageResult(customer, previous, generated.text(), generated.sources()));
        }
        return out;
    }

    /** Índices das mensagens do cliente que encerram uma sequência (a próxima é resposta ou o fim). */
    static List<Integer> customerTurns(List<TranscriptLine> lines) {
        List<Integer> turns = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            boolean lastOfRun = i == lines.size() - 1 || !lines.get(i + 1).inbound();
            if (lines.get(i).inbound() && lastOfRun) {
                turns.add(i);
            }
        }
        return turns;
    }

    // ------------------------------------------------------------------ modo sombra

    public List<ShadowLogView> shadowLogs(UUID companyId, UUID agentId) {
        return AgentProfileService.inTenant(companyId, () -> {
            require(companyId, agentId);
            return lab.shadowLogs(companyId, agentId, 100).stream()
                    .map(l -> new ShadowLogView(l.id(), l.conversationId(), l.suggestedReply(), l.humanReply(),
                            l.createdAt()))
                    .toList();
        });
    }

    // ------------------------------------------------------------------ apoio

    /** Configuração do agente como o runtime usaria, com guardrails e modelo do perfil. */
    private AgentConfig configFor(UUID companyId, UUID agentId) {
        AgentProfile p = require(companyId, agentId);
        AgentConfig base = agentConfigs.findByCompanyId(companyId).orElseGet(() ->
                AgentConfig.create(companyId, true, true, null, null, null, null, 0, 1000));
        AgentConfig routed = p.applyTo(base, null);
        AgentSettings s = settings.find(companyId, agentId).orElse(AgentSettings.defaults(AgentSettings.RASCUNHO));
        return AgentGuardrails.apply(routed, s);
    }

    /** Rodadas de ferramenta no teste (só consultas, como os horários livres). */
    static final int LAB_TOOL_ROUNDS = 3;

    static final String LAB_TOOLS_NOTE = "MODO TESTE: só as consultas estão ativas (ex.: horários livres, "
            + "catálogo). Não marque, cancele, remarque nem registre pedido; se a pessoa escolher um horário ou "
            + "fechar um pedido, diga que no atendimento real isso seria registrado. Nunca escreva marcações "
            + "entre colchetes duplos.";

    /** Resposta do teste e os trechos da base que foram para o prompt dela. */
    record Generated(String text, List<KnowledgeSourceView> sources) {
    }

    static List<KnowledgeSourceView> sources(KnowledgeContext knowledge) {
        return knowledge == null ? List.of() : knowledge.snippets().stream()
                .map(s -> new KnowledgeSourceView(s.source(), s.content())).toList();
    }

    private Generated generate(AgentConfig config, UUID companyId, UUID conversationId, String customerText,
                            List<ConversationHistory.Entry> history, String feature) {
        AgentRuntimeInput input = new AgentRuntimeInput(companyId, conversationId, null, null, null, null,
                customerText, new ConversationHistory(history));
        AgentContext context = AgentProfileService.inTenant(companyId, () -> contextBuilder.build(config, input));
        // Ferramentas que só consultam (ex.: horários livres) rodam de verdade no teste. Sem elas o
        // modelo segue a orientação da agenda e escreve a chamada como texto ([[CONSULTAR_HORARIOS_LIVRES]]).
        List<AiProvider.ToolDefinition> tools = context.tools().definitions().stream()
                .filter(d -> context.tools().readOnly(d.name())).toList();
        List<AiProvider.ChatMessage> messages = new java.util.ArrayList<>(AgentContextRenderer.render(context));
        if (!tools.isEmpty()) {
            messages.add(Math.min(1, messages.size()), new AiProvider.ChatMessage("system", LAB_TOOLS_NOTE, null, null));
        }
        AgentToolSession session = tools.isEmpty() ? null
                : AgentProfileService.inTenant(companyId, () -> contextBuilder.toolSession(config, input, context.patient()));
        AiProvider.GenerationParams params = new AiProvider.GenerationParams(config.getModel(),
                config.getTemperature(), config.getMaxTokens(), null);
        AiProvider.ChatResult result = null;
        for (int round = 0; round <= LAB_TOOL_ROUNDS; round++) {
            List<AiProvider.ToolDefinition> roundTools = round < LAB_TOOL_ROUNDS ? tools : List.of();
            result = ai.chat(new AiProvider.ChatRequest(companyId, null, messages, roundTools)
                    .withParams(params)
                    .withUsage(AiUsageSource.AGENT, feature, config.getProfileId().toString()));
            if (result == null || !result.hasToolCalls()) {
                break;
            }
            messages.add(new AiProvider.ChatMessage("assistant", result.content(), result.toolCalls(), null));
            for (AiProvider.ToolCall call : result.toolCalls()) {
                String output = context.tools().readOnly(call.name())
                        ? AgentProfileService.inTenant(companyId, () -> context.tools().execute(session, call))
                        : "Ferramenta indisponível no teste: " + call.name();
                messages.add(new AiProvider.ChatMessage("tool", output, null, call.id()));
            }
        }
        String reply = result == null ? null : result.content();
        String text = reply == null ? "" : AgentMarkers.parse(reply).text();
        // Saudação configurada abre a primeira resposta, como no WhatsApp.
        boolean firstTurn = history.stream().noneMatch(e -> "assistant".equals(e.role()));
        if (firstTurn && config.getGreetingMessage() != null && !text.isBlank()) {
            text = AgentTemplateCatalog.fillCompany(config.getGreetingMessage(), companyName(companyId)) + "\n\n" + text;
        }
        return new Generated(text, sources(context.knowledge()));
    }

    private String companyName(UUID companyId) {
        if (companyRepository == null) {
            return null;
        }
        try {
            return AgentProfileService.inTenant(companyId, () -> companyRepository.findById(companyId)
                    .map(c -> c.getTradingName() != null && !c.getTradingName().isBlank()
                            ? c.getTradingName() : c.getLegalName())
                    .orElse(null));
        } catch (RuntimeException e) {
            log.warn("Nome da empresa indisponível no teste (company={}): {}", companyId, e.getMessage());
            return null;
        }
    }

    private AgentProfile require(UUID companyId, UUID id) {
        return profiles.findById(companyId, id)
                .orElseThrow(() -> new AiAgentNotFoundException("Agente de IA não encontrado."));
    }

    private static SuiteConversationView view(AgentLabRepository.SuiteConversation c) {
        return new SuiteConversationView(c.conversationId(), c.contactName(), c.phone(), c.lastMessageAt());
    }
}
