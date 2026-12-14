package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.shared.integration.IntegrationEvents;
import com.becommerce.crm.shared.integration.IntegrationEvent;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowRunResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import com.becommerce.crm.communication.omnichannel.application.dto.ResolveRequest;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.Run;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.RunStatus;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fluxos de conversa: o atendente escolhe um fluxo e os passos rodam em ordem
 * (mensagem, espera, setor, responsável, devolver ao Léo, finalizar). Se o cliente
 * responder e o fluxo estiver marcado para isso, ele para.
 */
@Service
public class ConversationFlowService {

    static final String CLIENT_REPLIED = "O cliente respondeu.";

    private final FlowRepository flows;
    private final OmnichannelConversationRepository conversations;
    private final OmnichannelChannelRepository channels;
    private final OmnichannelMessageRepository messages;
    private final ConversationEventRepository events;
    private final MessageWindowPolicy windowPolicy;
    private final InboxRealtimePublisher realtime;
    private final OmnichannelInboxUseCase inbox;
    /** Passo HTTP_REQUEST (módulo de Integrações); ausente, o passo falha com aviso. */
    private com.becommerce.crm.communication.omnichannel.application.port.output.FlowHttpStepRunner httpRunner;
    private com.becommerce.crm.integration.application.TemplateVariableResolver templates =
            new com.becommerce.crm.integration.application.TemplateVariableResolver();

    public ConversationFlowService(FlowRepository flows, OmnichannelConversationRepository conversations,
                                   OmnichannelChannelRepository channels, OmnichannelMessageRepository messages,
                                   ConversationEventRepository events, MessageWindowPolicy windowPolicy,
                                   InboxRealtimePublisher realtime, @Lazy OmnichannelInboxUseCase inbox) {
        this.flows = flows;
        this.conversations = conversations;
        this.channels = channels;
        this.messages = messages;
        this.events = events;
        this.windowPolicy = windowPolicy;
        this.realtime = realtime;
        this.inbox = inbox;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setHttpRunner(com.becommerce.crm.communication.omnichannel.application.port.output.FlowHttpStepRunner httpRunner) {
        this.httpRunner = httpRunner;
    }

    /**
     * Inicia o fluxo com variáveis já conhecidas (ex.: dados recebidos pelo link de
     * Receber dados). Devolve o id da execução.
     */
    @Transactional
    public UUID startWithVariables(UUID companyId, UUID conversationId, UUID flowId, Actor actor,
                                   java.util.Map<String, Object> variables) {
        FlowRunResponse run = start(companyId, conversationId, flowId, actor);
        TenantContext.setCompanyId(companyId);
        try {
            flows.mergeVariables(companyId, run.id(), variables);
        } finally {
            TenantContext.clear();
        }
        return run.id();
    }

    // ---- Cadastro dos fluxos ----

    @Transactional(readOnly = true)
    public List<FlowResponse> list(UUID companyId) {
        return inTenant(companyId, () -> flows.list(companyId));
    }

    @Transactional
    public FlowResponse create(UUID companyId, FlowRequest request) {
        FlowResponse flow = validated(UUID.randomUUID(), request);
        return inTenant(companyId, () -> {
            flows.insert(companyId, flow);
            return flow;
        });
    }

    @Transactional
    public FlowResponse update(UUID companyId, UUID id, FlowRequest request) {
        FlowResponse flow = validated(id, request);
        return inTenant(companyId, () -> {
            if (!flows.update(companyId, flow)) {
                throw new OmnichannelNotFoundException(id, "Fluxo");
            }
            return flow;
        });
    }

    @Transactional
    public void delete(UUID companyId, UUID id) {
        inTenant(companyId, () -> {
            if (!flows.delete(companyId, id)) {
                throw new OmnichannelNotFoundException(id, "Fluxo");
            }
            return null;
        });
    }

    static FlowResponse validated(UUID id, FlowRequest request) {
        if (request.steps() == null || request.steps().isEmpty()) {
            throw new OmnichannelValidationException("Adicione pelo menos um passo.");
        }
        List<FlowStep> steps = new ArrayList<>();
        for (int i = 0; i < request.steps().size(); i++) {
            FlowStep step = request.steps().get(i);
            String problem = step == null ? "Passo vazio." : step.problem();
            if (problem != null) {
                throw new OmnichannelValidationException("Passo " + (i + 1) + ": " + problem);
            }
            steps.add(step.clean());
        }
        return new FlowResponse(id, request.name().strip(), request.stopOnReply(), List.copyOf(steps));
    }

    // ---- Na conversa ----

    @Transactional(readOnly = true)
    public Optional<FlowRunResponse> current(UUID companyId, UUID conversationId) {
        return inTenant(companyId, () -> {
            requireConversation(companyId, conversationId);
            return flows.findRunning(companyId, conversationId).map(ConversationFlowService::toResponse);
        });
    }

    /** Inicia o fluxo; o primeiro passo roda na próxima passada do agendador (em segundos). */
    @Transactional
    public FlowRunResponse start(UUID companyId, UUID conversationId, UUID flowId, Actor actor) {
        return inTenant(companyId, () -> {
            requireConversation(companyId, conversationId);
            FlowResponse flow = flows.find(companyId, flowId)
                    .orElseThrow(() -> new OmnichannelNotFoundException(flowId, "Fluxo"));
            LocalDateTime now = LocalDateTime.now();
            Run run = new Run(UUID.randomUUID(), conversationId, flow.name(), flow.steps(), flow.stopOnReply(), 0,
                    now, RunStatus.RUNNING, actor.userId(), actor.name(), now);
            if (!flows.insertRun(companyId, flowId, run)) {
                throw new OmnichannelConflictException("Esta conversa já tem um fluxo em andamento. Pare-o antes.");
            }
            record(companyId, conversationId, ConversationEventType.FLOW_STARTED, actor, flow.name());
            return toResponse(run);
        });
    }

    @Transactional
    public void stop(UUID companyId, UUID conversationId, Actor actor) {
        inTenant(companyId, () -> {
            Run run = flows.findRunning(companyId, conversationId)
                    .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Fluxo em andamento"));
            if (flows.finish(companyId, run.id(), RunStatus.CANCELED, null, LocalDateTime.now())) {
                record(companyId, conversationId, ConversationEventType.FLOW_STOPPED, actor, run.flowName());
            }
            return null;
        });
    }

    /**
     * Roda os passos da execução até a próxima espera ou o fim, na mesma transação.
     * Devolve as mensagens gravadas, para o agendador pôr na fila de envio depois do commit.
     */
    @Transactional
    public List<Message> step(UUID companyId, UUID runId, LocalDateTime now) {
        TenantContext.setCompanyId(companyId);
        Run run = flows.findRun(companyId, runId).orElse(null);
        if (run == null || run.status() != RunStatus.RUNNING || run.nextRunAt() == null
                || run.nextRunAt().isAfter(now) || !flows.claim(companyId, runId, run.stepIndex(), now)) {
            return List.of();
        }
        Conversation conversation = conversations.findById(run.conversationId()).orElse(null);
        if (conversation == null) {
            flows.finish(companyId, runId, RunStatus.FAILED, "Conversa não encontrada.", now);
            return List.of();
        }
        if (run.stopOnReply() && messages.existsInboundAfter(conversation.getId(), run.createdAt())) {
            stopped(companyId, run, RunStatus.CANCELED, CLIENT_REPLIED, now);
            return List.of();
        }
        Actor actor = new Actor(run.startedBy(), "Fluxo " + run.flowName());
        List<Message> sent = new ArrayList<>();
        for (int i = run.stepIndex(); i < run.steps().size(); i++) {
            FlowStep step = run.steps().get(i);
            switch (step.type()) {
                case WAIT -> {
                    flows.advance(companyId, runId, i + 1, now.plusMinutes(step.minutes()));
                    return sent;
                }
                case MESSAGE -> {
                    Channel channel = channels.findById(conversation.getChannelId()).orElseThrow();
                    String blocked = windowPolicy.blocked(channel, conversation.getId()).orElse(null);
                    if (blocked != null) {
                        stopped(companyId, run, RunStatus.FAILED, blocked, now);
                        return sent;
                    }
                    // Um identificador por passo: o banco recusa a mesma mensagem duas vezes.
                    UUID clientMessageId = UUID.nameUUIDFromBytes(("flow:" + runId + ":" + i)
                            .getBytes(StandardCharsets.UTF_8));
                    String text = step.text() != null && step.text().contains("{{")
                            ? templates.resolve(step.text(), variableContext(companyId, runId, conversation))
                            : step.text();
                    Message message = Message.createOutbound(companyId, conversation.getId(), channel.getId(),
                            channel.getExternalId(), conversation.getExternalPhone(), text,
                            clientMessageId);
                    message.markOrigin(MessageOrigin.FLOW, "Fluxo " + run.flowName());
                    sent.add(messages.save(message));
                }
                case QUEUE -> inbox.moveToQueue(companyId, conversation.getId(), step.queueId(), actor);
                case ASSIGN -> inbox.assign(companyId, conversation.getId(), step.userId(), actor);
                case RETURN_TO_AI -> inbox.release(companyId, conversation.getId(), actor);
                case RESOLVE -> inbox.resolve(companyId, conversation.getId(), ResolveRequest.empty(), actor);
                case HTTP_REQUEST -> {
                    if (httpRunner == null) {
                        stopped(companyId, run, RunStatus.FAILED, "Integrações indisponíveis.", now);
                        return sent;
                    }
                    var vars = flows.variables(companyId, runId);
                    var ctx = new com.becommerce.crm.communication.omnichannel.application.port.output
                            .FlowHttpStepRunner.Context(conversation.getId(), conversation.getContactId(),
                            conversation.getExternalPhone(), lastInboundText(conversation.getId()), vars);
                    java.util.Map<String, Object> response = httpRunner.run(companyId, step.connectionId(), ctx);
                    TenantContext.setCompanyId(companyId);
                    flows.mergeVariables(companyId, runId, java.util.Map.of(
                            step.saveAs() == null ? "resposta" : step.saveAs(), response));
                }
            }
            // As ações da conversa limpam o contexto da empresa ao terminar.
            TenantContext.setCompanyId(companyId);
        }
        if (flows.finish(companyId, runId, RunStatus.DONE, null, now)) {
            record(companyId, conversation.getId(), ConversationEventType.FLOW_FINISHED, null, run.flowName());
        }
        return sent;
    }

    /**
     * Um passo deu erro (ex.: setor apagado): a transação do passo foi desfeita, então a
     * falha é gravada numa nova, e o fluxo para em vez de tentar de novo para sempre.
     */
    @Transactional
    public void fail(UUID companyId, UUID runId, String error) {
        inTenant(companyId, () -> {
            flows.findRun(companyId, runId).ifPresent(run -> stopped(companyId, run, RunStatus.FAILED,
                    error == null || error.isBlank() ? "Um passo falhou." : error, LocalDateTime.now()));
            return null;
        });
    }

    private com.becommerce.crm.integration.application.TemplateVariableResolver.Context variableContext(
            UUID companyId, UUID runId, Conversation conversation) {
        java.util.Map<String, Object> contact = new java.util.HashMap<>();
        contact.put("telefone", conversation.getExternalPhone());
        contact.put("id", conversation.getContactId());
        if (httpRunner != null) {
            contact.putAll(httpRunner.contact(companyId, conversation.getContactId(), conversation.getExternalPhone()));
        }
        java.util.Map<String, Object> message = new java.util.HashMap<>();
        message.put("texto", lastInboundText(conversation.getId()));
        return new com.becommerce.crm.integration.application.TemplateVariableResolver.Context(
                contact, message, flows.variables(companyId, runId));
    }

    private String lastInboundText(UUID conversationId) {
        try {
            return messages.findLastBodyByConversation(conversationId).orElse("");
        } catch (RuntimeException e) {
            return "";
        }
    }

    private void stopped(UUID companyId, Run run, RunStatus status, String reason, LocalDateTime now) {
        if (flows.finish(companyId, run.id(), status, reason, now)) {
            record(companyId, run.conversationId(), ConversationEventType.FLOW_STOPPED, null,
                    run.flowName() + " — " + reason);
        }
    }

    private void record(UUID companyId, UUID conversationId, ConversationEventType type, Actor actor, String detail) {
        events.append(companyId, conversationId, type, actor, detail);
        if (type == ConversationEventType.FLOW_STARTED || type == ConversationEventType.FLOW_FINISHED) {
            IntegrationEvents.emit(companyId, type == ConversationEventType.FLOW_STARTED ? "flow.started" : "flow.finished",
                    IntegrationEvents.data("conversationId", conversationId, "flowName", detail), IntegrationEvent.Scope.NONE);
        }
        realtime.publish(companyId, conversationId, InboxRealtimePublisher.Change.CONVERSATION_UPDATED);
    }

    private void requireConversation(UUID companyId, UUID conversationId) {
        conversations.findById(conversationId).filter(c -> c.getCompanyId().equals(companyId))
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
    }

    private static FlowRunResponse toResponse(Run run) {
        return new FlowRunResponse(run.id(), run.flowName(), Math.min(run.stepIndex() + 1, run.steps().size()),
                run.steps().size(), run.nextRunAt(), run.startedByName());
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
