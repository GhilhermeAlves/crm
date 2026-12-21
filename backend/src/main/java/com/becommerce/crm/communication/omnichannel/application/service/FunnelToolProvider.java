package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolProvider;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.masterdata.company.application.service.CompanyModulesService;
import com.becommerce.crm.masterdata.company.domain.CompanyModule;
import com.becommerce.crm.sales.pipeline.application.dto.CreateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MarkLostRequest;
import com.becommerce.crm.sales.pipeline.application.dto.MoveOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineResponse;
import com.becommerce.crm.sales.pipeline.application.dto.StageResponse;
import com.becommerce.crm.sales.pipeline.application.dto.UpdateOpportunityRequest;
import com.becommerce.crm.sales.pipeline.application.port.in.OpportunityUseCase;
import com.becommerce.crm.sales.pipeline.application.port.in.PipelineUseCase;
import com.becommerce.crm.sales.pipeline.application.service.OpportunityReasonService;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide;
import com.becommerce.crm.sales.playbook.application.service.PlaybookService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.inTenant;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.prop;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.schema;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.text;
import static com.becommerce.crm.communication.omnichannel.application.service.AgentToolSupport.truncate;

/**
 * Funil de vendas na conversa: {@code registrar_oportunidade} abre a negociação no primeiro funil ativo,
 * {@code mover_oportunidade} leva a negociação aberta do contato para outra etapa,
 * {@code atualizar_oportunidade} corrige título, valor e observações quando o pedido muda e
 * {@code marcar_oportunidade_perdida} encerra com o motivo. Ganhar fica com a equipe. Empresa e contato vêm
 * sempre da sessão, nunca dos argumentos do modelo. Só existe com o módulo Vendas ligado e um funil com etapas.
 */
@Component
public class FunnelToolProvider implements AgentToolProvider {

    private static final Logger log = LoggerFactory.getLogger(FunnelToolProvider.class);

    static final String CREATE = "registrar_oportunidade";
    static final String MOVE = "mover_oportunidade";
    static final String LOSE = "marcar_oportunidade_perdida";
    static final String UPDATE = "atualizar_oportunidade";
    static final String STEP = "concluir_passo";
    static final int MAX_TITLE = 200;
    static final int MAX_TEXT = 500;
    static final int MAX_NOTES = 1000;

    private static final String STRING = "string";
    private static final String REASON = "motivo";
    private static final String FAILURE =
            "Não foi possível atualizar o funil agora. Continue o atendimento normalmente.";
    private static final String NO_OPPORTUNITY =
            "Não há negociação aberta nesta conversa: use registrar_oportunidade antes.";
    private static final String DEFAULT_CONTACT_NAME = "Contato do WhatsApp";

    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelChannelRepository channelRepository;
    private final ConversationContactResolver contacts;
    private final PipelineUseCase pipelines;
    private final OpportunityUseCase opportunities;
    private final OpportunityReasonService reasons;
    private final CompanyModulesService modules;
    private PlaybookService playbooks;

    @Autowired(required = false)
    void setPlaybooks(PlaybookService playbooks) {
        this.playbooks = playbooks;
    }

    public FunnelToolProvider(OmnichannelConversationRepository conversationRepository,
                              OmnichannelChannelRepository channelRepository,
                              ConversationContactResolver contacts,
                              PipelineUseCase pipelines,
                              OpportunityUseCase opportunities,
                              OpportunityReasonService reasons,
                              CompanyModulesService modules) {
        this.conversationRepository = conversationRepository;
        this.channelRepository = channelRepository;
        this.contacts = contacts;
        this.pipelines = pipelines;
        this.opportunities = opportunities;
        this.reasons = reasons;
        this.modules = modules;
    }

    @Override
    public String id() {
        return "funnel";
    }

    @Override
    public boolean isAvailable(AgentConfig agent, AgentToolSession session) {
        return session.conversationId() != null
                && modules.isEnabled(session.companyId(), CompanyModule.SALES)
                && activePipeline(session.companyId()).isPresent();
    }

    @Override
    public List<AiProvider.ToolDefinition> definitions() {
        Map<String, Object> createProps = new LinkedHashMap<>();
        createProps.put("titulo",
                prop(STRING, "O que a pessoa quer, em poucas palavras (ex.: Plano para 10 usuários)"));
        createProps.put("valor", prop("number", "Valor estimado em reais, só se a pessoa ou o catálogo informou"));
        createProps.put("observacoes", prop(STRING, "Necessidade, prazo, orçamento e outros detalhes descobertos"));
        Map<String, Object> moveProps = new LinkedHashMap<>();
        moveProps.put("etapa", prop(STRING, "Nome da etapa do funil de destino"));
        moveProps.put(REASON, prop(STRING, "O que aconteceu para mudar de etapa"));
        Map<String, Object> updateProps = new LinkedHashMap<>();
        updateProps.put("titulo", prop(STRING, "Novo título, quando o pedido mudou (ex.: quantidade ou data)"));
        updateProps.put("valor", prop("number", "Valor total em reais do orçamento passado à pessoa"));
        updateProps.put("observacoes", prop(STRING, "Detalhes novos do pedido (substituem as observações)"));
        Map<String, Object> stepProps = Map.of("passo",
                prop(STRING, "Texto do passo da etapa atual que já aconteceu na conversa"));
        Map<String, Object> loseProps = Map.of(REASON,
                prop(STRING, "Por que a pessoa desistiu (ex.: preço, prazo, comprou de outro)"));
        return List.of(
                new AiProvider.ToolDefinition(CREATE,
                        "Abre uma negociação no funil de vendas para a pessoa desta conversa.",
                        schema(createProps, List.of("titulo"))),
                new AiProvider.ToolDefinition(MOVE,
                        "Move a negociação aberta desta conversa para outra etapa do funil.",
                        schema(moveProps, List.of("etapa"))),
                new AiProvider.ToolDefinition(UPDATE,
                        "Atualiza título, valor ou observações da negociação aberta desta conversa.",
                        schema(updateProps, List.of())),
                new AiProvider.ToolDefinition(STEP,
                        "Marca como cumprido um passo da etapa atual da negociação (checklist do funil).",
                        schema(stepProps, List.of("passo"))),
                new AiProvider.ToolDefinition(LOSE,
                        "Marca a negociação aberta desta conversa como perdida, com o motivo.",
                        schema(loseProps, List.of(REASON))));
    }

    @Override
    public Optional<String> guidance(AgentConfig agent, AgentToolSession session) {
        return activePipeline(session.companyId()).map(p -> "Funil de vendas \"" + p.name() + "\", etapas: "
                + stageNames(p) + ". Quando a pessoa mostrar interesse real em comprar, use registrar_oportunidade "
                + "uma vez. Sempre que a negociação avançar, use mover_oportunidade com o nome exato da etapa na "
                + "mesma resposta: logo depois de marcar reunião ou visita na agenda, de passar o valor do "
                + "orçamento ou de fechar o pedido. Se a quantidade, a data ou o valor mudarem, use "
                + "atualizar_oportunidade (com o valor total quando passar o orçamento). Se a pessoa desistir, use "
                + "marcar_oportunidade_perdida com o motivo. Algumas etapas têm passos obrigatórios: quando um "
                + "passo da etapa atual acontecer na conversa, use concluir_passo com o texto do passo; só marque "
                + "o que de fato aconteceu. Não comente com a pessoa que registrou, marcou ou moveu."
                + openDealContext(session));
    }

    @Override
    public String execute(AgentToolSession session, AiProvider.ToolCall call) {
        Map<String, Object> args = call.arguments() == null ? Map.of() : call.arguments();
        try {
            return switch (call.name()) {
                case CREATE -> create(session, args);
                case MOVE -> move(session, args);
                case LOSE -> lose(session, args);
                case UPDATE -> update(session, args);
                case STEP -> step(session, args);
                default -> FAILURE;
            };
        } catch (RuntimeException e) {
            log.warn("[AGENT][FUNNEL] falha em {} (company={}, conversation={}): {}", call.name(),
                    session.companyId(), session.conversationId(), e.getMessage());
            return FAILURE;
        }
    }

    private String create(AgentToolSession session, Map<String, Object> args) {
        String title = text(args.get("titulo"));
        if (title == null) {
            return "Falta o título: diga em poucas palavras o que a pessoa quer.";
        }
        PipelineResponse pipeline = activePipeline(session.companyId()).orElse(null);
        Conversation conversation = conversationRepository.findById(session.conversationId()).orElse(null);
        if (pipeline == null || conversation == null) {
            return FAILURE;
        }
        String name = Optional.ofNullable(text(session.senderName())).orElse(DEFAULT_CONTACT_NAME);
        UUID contactId = AgentToolSupport.contactOf(session, conversation,
                AgentToolSupport.channelType(channelRepository, conversation), name, contacts, conversationRepository);
        Optional<OpportunityResponse> open = openOpportunity(session.companyId(), contactId);
        if (open.isPresent()) {
            return "Já existe uma negociação aberta para esta pessoa, na etapa " + open.get().stageName()
                    + ". Use mover_oportunidade para avançar.";
        }
        BigDecimal value = AgentToolSupport.money(args.get("valor"));
        CreateOpportunityRequest request = new CreateOpportunityRequest(truncate(title, MAX_TITLE), value, contactId,
                null, null, notes(args));
        OpportunityResponse created = inTenant(session.companyId(),
                () -> opportunities.create(session.companyId(), pipeline.id(), request, null));
        log.info("[AGENT][FUNNEL] negociação {} aberta (company={}, conversation={})", created.id(),
                session.companyId(), session.conversationId());
        return "Negociação registrada na etapa " + created.stageName() + ". Continue o atendimento normalmente.";
    }

    private String move(AgentToolSession session, Map<String, Object> args) {
        String target = text(args.get("etapa"));
        if (target == null) {
            return "Falta a etapa de destino.";
        }
        OpportunityResponse open = openForConversation(session).orElse(null);
        if (open == null) {
            return NO_OPPORTUNITY;
        }
        PipelineResponse pipeline = inTenant(session.companyId(),
                () -> pipelines.getById(session.companyId(), open.pipelineId()));
        StageResponse stage = findStage(pipeline, target).orElse(null);
        if (stage == null) {
            return "Etapa \"" + target + "\" não existe. Etapas do funil: " + stageNames(pipeline) + ".";
        }
        if (stage.id().equals(open.stageId())) {
            return "A negociação já está na etapa " + stage.name() + ".";
        }
        String reason = text(args.get(REASON));
        String note = truncate("Movida pelo agente de IA" + (reason == null ? "." : ": " + reason), MAX_TEXT);
        try {
            inTenant(session.companyId(), () -> opportunities.move(session.companyId(), open.id(),
                    new MoveOpportunityRequest(null, note, stage.id(), null, null), null));
        } catch (PipelineValidationException e) {
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (!msg.startsWith("Falta cumprir")) {
                throw e;
            }
            return "Ainda não deu para mover: " + msg + " Use concluir_passo para cada passo que já aconteceu na "
                    + "conversa e tente mover de novo. O que ainda não aconteceu, siga no atendimento para cumprir. "
                    + "Não diga à pessoa que a negociação avançou.";
        }
        log.info("[AGENT][FUNNEL] negociação {} -> {} (company={})", open.id(), stage.name(), session.companyId());
        return "Negociação movida para " + stage.name() + ". Continue o atendimento normalmente.";
    }

    private String update(AgentToolSession session, Map<String, Object> args) {
        String title = text(args.get("titulo"));
        BigDecimal value = AgentToolSupport.money(args.get("valor"));
        String extra = text(args.get("observacoes"));
        if (title == null && value == null && extra == null) {
            return "Informe o que mudou: título, valor ou observações.";
        }
        OpportunityResponse open = openForConversation(session).orElse(null);
        if (open == null) {
            return NO_OPPORTUNITY;
        }
        String notes = extra == null ? null : truncate("Atualizada pelo agente de IA: " + extra, MAX_NOTES);
        UpdateOpportunityRequest request = new UpdateOpportunityRequest(truncate(title, MAX_TITLE), value, null,
                null, notes);
        inTenant(session.companyId(), () -> opportunities.update(session.companyId(), open.id(), request, null));
        log.info("[AGENT][FUNNEL] negociação {} atualizada (company={})", open.id(), session.companyId());
        return "Negociação atualizada. Continue o atendimento normalmente.";
    }

    private String lose(AgentToolSession session, Map<String, Object> args) {
        String reason = text(args.get(REASON));
        if (reason == null) {
            return "Falta o motivo da desistência.";
        }
        OpportunityResponse open = openForConversation(session).orElse(null);
        if (open == null) {
            return NO_OPPORTUNITY;
        }
        String wanted = normalize(reason);
        UUID reasonId = inTenant(session.companyId(), () -> reasons.list(session.companyId(), ReasonKind.LOST))
                .stream().filter(r -> normalize(r.name()).equals(wanted))
                .map(OpportunityReason::id).findFirst().orElse(null);
        MarkLostRequest request = new MarkLostRequest(truncate(reason, MAX_TEXT), reasonId);
        inTenant(session.companyId(), () -> opportunities.markLost(session.companyId(), open.id(), request, null));
        log.info("[AGENT][FUNNEL] negociação {} perdida (company={})", open.id(), session.companyId());
        return "Negociação marcada como perdida. Despeça-se com educação.";
    }

    /** Primeiro funil ativo com etapas, na ordem em que a lista de funis vem. */
    Optional<PipelineResponse> activePipeline(UUID companyId) {
        return inTenant(companyId, () -> pipelines.list(companyId)).stream()
                .filter(PipelineResponse::active)
                .filter(p -> p.stages() != null && !p.stages().isEmpty())
                .findFirst();
    }

    private Optional<OpportunityResponse> openForConversation(AgentToolSession session) {
        Conversation conversation = conversationRepository.findById(session.conversationId()).orElse(null);
        if (conversation == null) {
            return Optional.empty();
        }
        UUID contactId = AgentToolSupport.contactOf(session, conversation,
                AgentToolSupport.channelType(channelRepository, conversation), null, contacts, conversationRepository);
        return contactId == null ? Optional.empty() : openOpportunity(session.companyId(), contactId);
    }

    private String step(AgentToolSession session, Map<String, Object> args) {
        String wanted = text(args.get("passo"));
        if (wanted == null) {
            return "Diga qual passo foi cumprido.";
        }
        if (playbooks == null) {
            return FAILURE;
        }
        OpportunityResponse open = openForConversation(session).orElse(null);
        if (open == null) {
            return NO_OPPORTUNITY;
        }
        List<SalesGuide.Step> steps = stepsOf(session.companyId(), open.id());
        String key = normalize(wanted);
        SalesGuide.Step step = steps.stream().filter(s -> normalize(s.text()).equals(key)).findFirst()
                .or(() -> steps.stream().filter(s -> normalize(s.text()).contains(key)
                        || key.contains(normalize(s.text()))).findFirst())
                .orElse(null);
        if (step == null) {
            return steps.isEmpty() ? "A etapa atual não tem passos para marcar."
                    : "Passo não encontrado. Passos da etapa atual: " + stepList(steps) + ".";
        }
        if (!step.done()) {
            inTenant(session.companyId(), () -> {
                playbooks.check(session.companyId(), open.id(), step.id(), true, null);
                return null;
            });
            log.info("[AGENT][FUNNEL] passo cumprido na negociação {} (company={})", open.id(), session.companyId());
        }
        List<String> pending = stepsOf(session.companyId(), open.id()).stream().filter(s -> !s.done())
                .map(SalesGuide.Step::text).toList();
        return "Passo marcado: " + step.text() + "."
                + (pending.isEmpty() ? " Todos os passos da etapa estão cumpridos."
                : " Ainda pendentes: " + String.join("; ", pending) + ".");
    }

    private List<SalesGuide.Step> stepsOf(UUID companyId, UUID opportunityId) {
        if (playbooks == null) {
            return List.of();
        }
        List<SalesGuide.Step> steps = inTenant(companyId, () -> playbooks.guide(companyId, opportunityId).steps());
        return steps == null ? List.of() : steps;
    }

    private static String stepList(List<SalesGuide.Step> steps) {
        return steps.stream().map(s -> (s.done() ? "[feito] " : "") + s.text() + (s.required() ? " (obrigatório)" : ""))
                .collect(Collectors.joining("; "));
    }

    /** O negócio aberto entra no contexto: a conversa pode ter mudado de assunto e o pedido sumir do histórico. */
    private String openDealContext(AgentToolSession session) {
        if (session.contactId() == null) {
            return "";
        }
        try {
            return openOpportunity(session.companyId(), session.contactId())
                    .map(o -> " Negócio aberto desta pessoa: \"" + o.title() + "\""
                            + (o.stageName() == null ? "" : ", etapa " + o.stageName())
                            + (o.value() == null ? "" : ", valor " + CatalogSaleToolProvider.brl(o.value()))
                            + ". Se ela pedir o orçamento, calcule a partir dele (confirme a quantidade se não "
                            + "estiver clara)." + pendingStepsText(session.companyId(), o.id()))
                    .orElse("");
        } catch (RuntimeException e) {
            return "";
        }
    }

    private String pendingStepsText(UUID companyId, UUID opportunityId) {
        List<String> pending = stepsOf(companyId, opportunityId).stream().filter(s -> !s.done())
                .map(s -> s.text() + (s.required() ? " (obrigatório)" : "")).toList();
        return pending.isEmpty() ? "" : " Passos pendentes da etapa atual: " + String.join("; ", pending) + ".";
    }

    private Optional<OpportunityResponse> openOpportunity(UUID companyId, UUID contactId) {
        return inTenant(companyId, () -> opportunities.search(companyId, OpportunityStatus.OPEN, null, contactId,
                null, null, 1)).stream().findFirst();
    }

    static Optional<StageResponse> findStage(PipelineResponse pipeline, String name) {
        String wanted = normalize(name);
        List<StageResponse> stages = pipeline.stages() == null ? List.of() : pipeline.stages();
        return stages.stream().filter(s -> normalize(s.name()).equals(wanted)).findFirst()
                .or(() -> stages.stream().filter(s -> normalize(s.name()).contains(wanted)).findFirst());
    }

    static String stageNames(PipelineResponse pipeline) {
        return pipeline.stages().stream().sorted(Comparator.comparingInt(StageResponse::order))
                .map(StageResponse::name).collect(Collectors.joining(" → "));
    }

    static String notes(Map<String, Object> args) {
        String extra = text(args.get("observacoes"));
        return truncate("Aberta pelo agente de IA na conversa" + (extra == null ? "." : ": " + extra), MAX_NOTES);
    }

    /** Sem acento, minúsculo e sem espaços nas pontas, para comparar nomes de etapa e motivo. */
    static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String decomposed = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(decomposed.length());
        decomposed.codePoints().filter(c -> Character.getType(c) != Character.NON_SPACING_MARK)
                .forEach(out::appendCodePoint);
        return out.toString().toLowerCase(Locale.ROOT).trim();
    }
}
