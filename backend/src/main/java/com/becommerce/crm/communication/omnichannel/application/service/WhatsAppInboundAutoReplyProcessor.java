package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.automation.ai.application.agent.AgentContextBuilder;
import com.becommerce.crm.automation.ai.application.agent.AgentContextRenderer;
import com.becommerce.crm.automation.ai.application.agent.context.AgentContext;
import com.becommerce.crm.automation.ai.application.agent.context.AgentRuntimeInput;
import com.becommerce.crm.automation.ai.application.agent.context.ConversationHistory;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolSession;
import com.becommerce.crm.automation.ai.application.agent.tool.AgentToolbox;
import com.becommerce.crm.automation.ai.application.port.output.AgentAutoReplyRepository;
import com.becommerce.crm.automation.ai.application.port.output.AgentConfigRepository;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.application.service.AiChatFailover;
import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppSendEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.automation.ai.domain.AgentConfig;
import com.becommerce.crm.automation.ai.application.agent.AgentMarkers;
import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository;
import com.becommerce.crm.automation.ai.application.service.AgentRoutingService;
import com.becommerce.crm.automation.ai.application.template.AgentTemplateCatalog;
import com.becommerce.crm.masterdata.company.application.port.output.CompanyRepository;
import com.becommerce.crm.automation.ai.application.service.KnowledgeService;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.automation.ai.domain.VoiceReplyMode;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageAuthor;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Auto-resposta autônoma a mensagens de WhatsApp (Sprint 1 da portabilidade
 * Q7 → CRM). A partir do Sprint 23 o processamento é ASSÍNCRONO (filas
 * RabbitMQ): este component é o <b>consumer lógico da fila {@code crm.whatsapp.auto-ai}</b>,
 * executado fora do request HTTP do webhook. Gera a resposta (IA), persiste o
 * OUTBOUND como PENDING e publica {@link WhatsAppSendEvent} para a fila de
 * sender — o ENVIO em si (provider/Evolution) ocorre no consumer de sender.
 *
 * <p>Regras (safe defaults):
 * <ul>
 *   <li>sem {@link AgentConfig} → nenhuma resposta;</li>
 *   <li>{@code !aiEnabled || !allowAutoReply || sem prompt} → nenhuma resposta;</li>
 *   <li>já respondida para a mensagem entrante (reserva idempotente) → reenvio,
 *       nunca resposta duplicada;</li>
 *   <li>cooldown ({@code cooldownMinutes}) entre respostas na mesma conversa;</li>
 *   <li>a resposta é truncada em {@code maxChars}.</li>
 * </ul>
 *
 * <p>Sprint 2 (IA autônoma robusta):
 * <ul>
 *   <li>params de geração ({@code model}, {@code temperature}, {@code maxTokens})
 *       vêm do {@link AgentConfig} (nulos → default do provider);</li>
 *   <li>geração via {@link AiChatFailover}: timeout controlado, erros classificados,
 *       failover limitado (primário → fallback, nunca infinito);</li>
 *   <li>contexto real da conversa (Conversation/Message, INBOUND→user,
 *       OUTBOUND→assistant) com janela limitada E consistente com o orçamento de
 *       tokens configurado (prioridade: system → mais recentes → mensagem atual).</li>
 * </ul>
 *
 * <p>O pipeline é: reserva → IA (via {@link AiChatFailover}, sem hardcode de
 * prompt) → persiste OUTBOUND pendente → publica {@link WhatsAppSendEvent}
 * (sender consumer envia via {@code WhatsAppProvider}).</p>
 */
@Service
public class WhatsAppInboundAutoReplyProcessor {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppInboundAutoReplyProcessor.class);

    private static final int HISTORY_LIMIT = 20;
    /** Janela usada quando a equipe atendeu a conversa (retomada após humano). */
    private static final int HUMAN_HANDOFF_HISTORY_LIMIT = 40;
    /** Marca, no histórico do agente, as mensagens escritas por uma pessoa da equipe. */
    static final String HUMAN_PREFIX = "[Atendente humano] ";
    /** Mensagens recentes analisadas para reconhecer repetição de robô. */
    private static final int BOT_CHECK_WINDOW = 10;

    private AutomatedSenderGuard automatedSenderGuard;

    /** Opcional (testes legados não o informam): sem ele, não há detecção automática de robô. */
    @Autowired(required = false)
    public void setAutomatedSenderGuard(AutomatedSenderGuard automatedSenderGuard) {
        this.automatedSenderGuard = automatedSenderGuard;
    }
    private static final int DEFAULT_MAX_TOKENS = 600;
    /**
     * Sem tokenizer (o projeto não possui utilitário de contagem; decisão do
     * Sprint 2), estima-se grosseiramente 1 token ≈ 4 caracteres. O histórico é
     * limitado a ~{@code HISTORY_TOKEN_MULTIPLIER} × o orçamento de saída
     * ({@code maxTokens}), priorizando as mensagens MAIS RECENTES.
     */
    private static final int CHARS_PER_TOKEN = 4;
    private static final int HISTORY_TOKEN_MULTIPLIER = 2;

    private final AgentConfigRepository agentConfigRepository;
    /** Fase 3 (opcionais, por setter, para não mudar os construtores usados em testes). */
    private AgentRoutingService agentRouting;
    private CompanyRepository companyRepository;
    private KnowledgeService knowledgeService;
    private AgentLabRepository agentLab;

    static final String OUT_OF_HOURS_NOTICE = "Olá! Nosso horário de atendimento terminou. "
            + "Recebemos a sua mensagem e respondemos assim que voltarmos.";
    static final java.time.ZoneId BUSINESS_ZONE = java.time.ZoneId.of("America/Sao_Paulo");
    private final AgentAutoReplyRepository autoReplyRepository;
    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelChannelRepository channelRepository;
    private final OmnichannelMessageRepository messageRepository;
    private final AiChatFailover aiChatFailover;
    private final OmnichannelMessagePersister messagePersister;
    private final WhatsAppEventPublisher eventPublisher;
    /**
     * Janela de agrupamento: espera o paciente terminar de digitar. Se chegar
     * outra mensagem nesse intervalo, esta é descartada e a mais recente
     * responde a todas (as anteriores já estão no histórico).
     */
    private final long replyDebounceMillis;
    /** Áudio/foto/PDF → texto. Nulo em testes antigos (mídia fica como placeholder). */
    private final WhatsAppMediaInterpreter mediaInterpreter;
    /** Ponto único de montagem do contexto (configuração + CRM + memória + ferramentas). */
    private final AgentContextBuilder contextBuilder;

    /** Onde o assistente foi reiniciado; ausente nos testes que montam o processador à mão. */
    private ConversationEventRepository eventRepository;

    private RegistrationLinkToolProvider registrationLinks;

    @Autowired(required = false)
    void setRegistrationLinks(RegistrationLinkToolProvider registrationLinks) {
        this.registrationLinks = registrationLinks;
    }

    @Autowired(required = false)
    void setEventRepository(ConversationEventRepository eventRepository) {
        this.eventRepository = eventRepository;
    }

    /** Rodadas máximas de ferramenta por resposta (evita laço infinito do modelo). */
    private static final int MAX_TOOL_ROUNDS = 4;

    public WhatsAppInboundAutoReplyProcessor(AgentConfigRepository agentConfigRepository,
                                             AgentAutoReplyRepository autoReplyRepository,
                                             OmnichannelConversationRepository conversationRepository,
                                             OmnichannelChannelRepository channelRepository,
                                             OmnichannelMessageRepository messageRepository,
                                             AiChatFailover aiChatFailover,
                                             OmnichannelMessagePersister messagePersister,
                                             WhatsAppEventPublisher eventPublisher) {
        this(agentConfigRepository, autoReplyRepository, conversationRepository, channelRepository,
                messageRepository, aiChatFailover, messagePersister, eventPublisher, 0L);
    }

    public WhatsAppInboundAutoReplyProcessor(AgentConfigRepository agentConfigRepository,
                                             AgentAutoReplyRepository autoReplyRepository,
                                             OmnichannelConversationRepository conversationRepository,
                                             OmnichannelChannelRepository channelRepository,
                                             OmnichannelMessageRepository messageRepository,
                                             AiChatFailover aiChatFailover,
                                             OmnichannelMessagePersister messagePersister,
                                             WhatsAppEventPublisher eventPublisher,
                                             long replyDebounceSeconds) {
        this(agentConfigRepository, autoReplyRepository, conversationRepository, channelRepository,
                messageRepository, aiChatFailover, messagePersister, eventPublisher, replyDebounceSeconds,
                null, (WhatsAppSchedulingTools) null);
    }

    /**
     * Construtor legado (testes): contexto sem fontes do CRM e, se informada,
     * apenas a agenda como ferramenta.
     */
    public WhatsAppInboundAutoReplyProcessor(AgentConfigRepository agentConfigRepository,
                                             AgentAutoReplyRepository autoReplyRepository,
                                             OmnichannelConversationRepository conversationRepository,
                                             OmnichannelChannelRepository channelRepository,
                                             OmnichannelMessageRepository messageRepository,
                                             AiChatFailover aiChatFailover,
                                             OmnichannelMessagePersister messagePersister,
                                             WhatsAppEventPublisher eventPublisher,
                                             long replyDebounceSeconds,
                                             WhatsAppMediaInterpreter mediaInterpreter,
                                             WhatsAppSchedulingTools schedulingTools) {
        this(agentConfigRepository, autoReplyRepository, conversationRepository, channelRepository,
                messageRepository, aiChatFailover, messagePersister, eventPublisher, replyDebounceSeconds,
                mediaInterpreter, AgentContextBuilder.withoutCrmContext(new AgentToolbox(schedulingTools == null
                        ? List.of() : List.of(new SchedulingToolProvider(schedulingTools)))));
    }

    @Autowired
    public WhatsAppInboundAutoReplyProcessor(AgentConfigRepository agentConfigRepository,
                                             AgentAutoReplyRepository autoReplyRepository,
                                             OmnichannelConversationRepository conversationRepository,
                                             OmnichannelChannelRepository channelRepository,
                                             OmnichannelMessageRepository messageRepository,
                                             AiChatFailover aiChatFailover,
                                             OmnichannelMessagePersister messagePersister,
                                             WhatsAppEventPublisher eventPublisher,
                                             @Value("${omnichannel.whatsapp.reply-debounce-seconds:8}")
                                             long replyDebounceSeconds,
                                             WhatsAppMediaInterpreter mediaInterpreter,
                                             AgentContextBuilder contextBuilder) {
        this.replyDebounceMillis = Math.max(0L, replyDebounceSeconds) * 1000L;
        this.mediaInterpreter = mediaInterpreter;
        this.contextBuilder = contextBuilder;
        this.agentConfigRepository = agentConfigRepository;
        this.autoReplyRepository = autoReplyRepository;
        this.conversationRepository = conversationRepository;
        this.channelRepository = channelRepository;
        this.messageRepository = messageRepository;
        this.aiChatFailover = aiChatFailover;
        this.messagePersister = messagePersister;
        this.eventPublisher = eventPublisher;
    }

    @Autowired(required = false)
    void setCompanyRepository(CompanyRepository companyRepository) {
        this.companyRepository = companyRepository;
    }

    @Autowired(required = false)
    void setAgentRouting(AgentRoutingService agentRouting) {
        this.agentRouting = agentRouting;
    }

    @Autowired(required = false)
    void setAgentLab(AgentLabRepository agentLab) {
        this.agentLab = agentLab;
    }

    /** Tempo de "digitando…" mostrado enquanto a IA agrupa as mensagens e pensa. */
    static final int THINKING_TYPING_MILLIS = 20_000;

    private static final java.util.concurrent.ExecutorService TYPING = java.util.concurrent.Executors
            .newCachedThreadPool(r -> {
                Thread t = new Thread(r, "ia-digitando");
                t.setDaemon(true);
                return t;
            });

    private com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider typingProvider;

    /** Opcional: com ele, a pessoa vê "digitando…" desde que a mensagem chega. */
    @Autowired(required = false)
    void setTypingProvider(
            com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider typingProvider) {
        this.typingProvider = typingProvider;
    }

    /** Dispara o "digitando…" em paralelo: a chamada da Evolution segura a presença pelo tempo pedido. */
    private void showTyping(UUID companyId, Channel channel, Conversation conversation, AgentConfig agentConfig) {
        if (typingProvider == null || agentConfig.isShadowMode() || conversation.getExternalPhone() == null) {
            return;
        }
        var request = new com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider
                .SendRequest(companyId, channel.getId(), channel.getExternalId(), conversation.getExternalPhone(),
                null, channel.getCredentialRef());
        try {
            TYPING.execute(() -> {
                try {
                    TenantContext.setCompanyId(companyId);
                    typingProvider.sendTyping(request, THINKING_TYPING_MILLIS);
                } catch (RuntimeException e) {
                    log.debug("\"Digitando\" falhou (company={}): {}", companyId, e.getMessage());
                } finally {
                    TenantContext.clear();
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            log.debug("\"Digitando\" ignorado: {}", e.getMessage());
        }
    }

    @Autowired(required = false)
    void setKnowledgeService(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    /**
     * Processa uma mensagem entrante e, se o agente estiver habilitado, produz a
     * resposta autônoma (persistida como PENDING e enfileirada para envio).
     * Sempre informacional: falhas do agente/IA são registradas e não propagadas
     * (o webhook já confirmou o recebimento).
     */
    public void processInbound(UUID companyId, UUID conversationId, UUID inboundMessageId,
                               String from, String body) {
        processInbound(companyId, conversationId, inboundMessageId, from, body, null);
    }

    public void processInbound(UUID companyId, UUID conversationId, UUID inboundMessageId,
                               String from, String body, String senderName) {
        try {
            TenantContext.setCompanyId(companyId);

            AgentConfig agentConfig = agentConfigRepository.findByCompanyId(companyId).orElse(null);
            if (agentConfig == null) {
                log.debug("Sem AgentConfig (company={}); nenhuma auto-resposta", companyId);
                return;
            }
            if (!agentConfig.canAutoReply()) {
                log.debug("Agente desabilitado (company={}); nenhuma auto-resposta", companyId);
                return;
            }

            Conversation conversation = conversationRepository.findById(conversationId).orElse(null);
            if (conversation == null || !conversation.getCompanyId().equals(companyId)) {
                log.warn("Conversa não encontrada (company={}, conversation={})", companyId, conversationId);
                return;
            }
            if (conversation.isInHumanMode()) {
                log.debug("Conversa em modo humano (company={}, conversation={}); IA autônoma suspensa",
                        companyId, conversationId);
                return;
            }
            Channel channel = channelRepository.findById(conversation.getChannelId()).orElse(null);
            if (channel == null) {
                log.warn("Canal não encontrado (company={}, channel={})", companyId, conversation.getChannelId());
                return;
            }

            // Fase 3: o agente vem do número (ou do handoff da conversa); sem perfil, vale o legado.
            if (agentRouting != null) {
                agentConfig = agentRouting.resolve(agentConfig, companyId, channel.getId(), conversationId);
            }
            // As instruções contam depois do roteamento: empresa nova não tem prompt na configuração
            // geral, só nos agentes da lista (perfil do número, do handoff ou o padrão).
            if (!agentConfig.hasUsablePrompt()) {
                log.info("Agente sem instruções (company={}, conversation={}); nenhuma auto-resposta",
                        companyId, conversationId);
                return;
            }

            // Fase 3.1: fora do horário comercial da conta, o agente avisa, deixa com a equipe ou ignora.
            Optional<String> outOfHours = agentRouting == null ? Optional.empty()
                    : agentRouting.outOfHoursAction(companyId, agentConfig, java.time.ZonedDateTime.now(BUSINESS_ZONE));
            TenantContext.setCompanyId(companyId);
            if (outOfHours.isPresent() && !"AVISAR".equals(outOfHours.get())) {
                log.info("Fora do horário: {} (company={}, conversation={})", outOfHours.get(), companyId,
                        conversationId);
                return;
            }

            if (isWithinCooldown(agentConfig, companyId, conversationId)) {
                log.debug("Auto-resposta em cooldown (company={}, conversation={})", companyId, conversationId);
                return;
            }

            // A pessoa vê "digitando…" durante o agrupamento e enquanto a IA pensa.
            showTyping(companyId, channel, conversation, agentConfig);

            // Mídia é interpretada ANTES do agrupamento: mesmo um áudio "engolido" por
            // uma mensagem seguinte entra transcrito no histórico.
            Message inboundMessage = inboundMessageId == null ? null
                    : messageRepository.findById(inboundMessageId).orElse(null);
            boolean inboundIsAudio = inboundMessage != null && inboundMessage.getType() == MessageType.AUDIO;
            String currentText = body;
            boolean skipAudio = inboundIsAudio && !agentConfig.isUnderstandAudio();
            if (mediaInterpreter != null && inboundMessage != null && inboundMessage.getType() != null
                    && inboundMessage.getType() != MessageType.TEXT && !skipAudio) {
                currentText = mediaInterpreter.interpret(channel, inboundMessage);
                TenantContext.setCompanyId(companyId);
            }

            if (supersededByNewerInbound(conversationId, inboundMessageId)) {
                log.info("Auto-resposta agrupada: mensagem mais nova na conversa (company={}, conversation={}, inbound={})",
                        companyId, conversationId, inboundMessageId);
                return;
            }

            // Reserva idempotente: no máximo 1 resposta por mensagem entrante.
            if (!autoReplyRepository.reserve(companyId, conversationId, inboundMessageId)) {
                log.debug("Mensagem já respondida (company={}, inbound={}); ignorando", companyId, inboundMessageId);
                return;
            }

            // Outro robô do outro lado: com sinal forte (menu, "mensagem automática",
            // template) o Leo ignora o número; com indício fraco (mensagem repetida)
            // só deixa a conversa com a equipe — pessoas também repetem.
            if (automatedSenderGuard != null) {
                List<Message> recent = messageRepository.findRecentByConversation(conversationId, BOT_CHECK_WINDOW);
                Optional<String> automated = AutomatedSenderDetector.detect(currentText, recent);
                if (automated.isPresent()) {
                    automatedSenderGuard.ignore(companyId, conversationId, conversation.getExternalPhone(),
                            automated.get());
                    return;
                }
                Optional<String> repeated = AutomatedSenderDetector.detectRepeated(currentText, recent);
                // Indício fraco não vale logo depois que a equipe devolveu a conversa: é gente pedindo de novo.
                if (repeated.isPresent() && !recentlyReturnedToAi(companyId, conversationId)) {
                    automatedSenderGuard.handToTeam(companyId, conversationId, conversation.getExternalPhone(),
                            repeated.get());
                    return;
                }
            }

            if (outOfHours.isPresent()) {
                List<Message> recent = messageRepository.findRecentByConversation(conversationId, BOT_CHECK_WINDOW);
                boolean noticed = recent.stream().anyMatch(m -> OUT_OF_HOURS_NOTICE.equals(m.getBody()));
                if (!noticed) {
                    enqueue(companyId, conversationId, channel, conversation, OUT_OF_HOURS_NOTICE, false);
                }
                return;
            }

            AgentRuntimeInput input = new AgentRuntimeInput(companyId, conversationId, conversation.getContactId(),
                    conversation.getExternalPhone(), senderName, inboundMessageId, currentText,
                    loadHistory(agentConfig, companyId, conversationId, inboundMessageId));
            String reply = generateReply(agentConfig, input);
            if (reply == null) {
                return;
            }
            // O agente chamou deixar_com_equipe: nada é enviado.
            if (reply.contains(BotDetectionToolProvider.SILENCE)) {
                log.info("Auto-resposta suprimida: robô identificado pelo agente (company={}, conversation={})",
                        companyId, conversationId);
                return;
            }
            AgentMarkers.Parsed parsed = AgentMarkers.parse(reply);
            if (parsed.unanswered() && knowledgeService != null) {
                knowledgeService.recordUnanswered(companyId, agentConfig.getProfileId(), conversationId, currentText);
                TenantContext.setCompanyId(companyId);
            }
            if (parsed.handoff() && agentRouting != null) {
                agentRouting.handoff(companyId, conversationId, agentConfig);
            }
            if (parsed.text() == null || parsed.text().isBlank()) {
                return;
            }
            // Modo sombra: a resposta é só registrada para comparar com a da equipe; nada é enviado.
            if (agentConfig.isShadowMode() && agentLab != null && agentConfig.getProfileId() != null) {
                agentLab.addShadowLog(companyId, agentConfig.getProfileId(), conversationId, inboundMessageId,
                        parsed.text());
                log.info("Modo sombra: resposta registrada sem envio (company={}, conversation={})",
                        companyId, conversationId);
                return;
            }
            // A pessoa mandou outra mensagem enquanto a IA pensava: a resposta dela (com o histórico
            // inteiro) substitui esta, que já estaria desatualizada.
            if (newerInboundArrived(conversationId, inboundMessageId)) {
                log.info("Auto-resposta descartada: mensagem mais nova chegou durante a resposta "
                        + "(company={}, conversation={}, inbound={})", companyId, conversationId, inboundMessageId);
                return;
            }
            // Formata só o texto final: os marcadores internos (__SILENCIO__, [[...]]) já foram tratados.
            String text = parsed.text();
            if (registrationLinks != null) {
                text = registrationLinks.applyPendingLink(conversationId, text);
            }
            text = WhatsAppTextFormatter.toWhatsApp(text);
            // Saudação configurada: abre a primeira resposta da conversa.
            if (agentConfig.getGreetingMessage() != null) {
                boolean answeredBefore = messageRepository.findRecentByConversation(conversationId, BOT_CHECK_WINDOW)
                        .stream().anyMatch(m -> m.getDirection() == MessageDirection.OUTBOUND);
                if (!answeredBefore) {
                    text = greeting(agentConfig.getGreetingMessage(), companyName(companyId)) + "\n\n" + text;
                }
            }
            String capped = capLength(text, agentConfig.getMaxChars());
            enqueue(companyId, conversationId, channel, conversation, capped,
                    shouldReplyWithVoice(agentConfig.getVoiceReplyMode(), inboundIsAudio));
        } finally {
            TenantContext.clear();
        }
    }

    private void enqueue(UUID companyId, UUID conversationId, Channel channel, Conversation conversation,
                         String capped, boolean voice) {
        {
            Message outbound = Message.createOutbound(companyId, conversationId, channel.getId(),
                    channel.getExternalId(), conversation.getExternalPhone(), capped, UUID.randomUUID());
            outbound.markSentBy(MessageAuthor.AI);
            Message persisted = messagePersister.persistPending(outbound);

            try {
                eventPublisher.publishSend(voice
                        ? WhatsAppSendEvent.voice(companyId, conversationId, persisted.getId(), channel.getId(),
                                conversation.getExternalPhone(), capped)
                        : WhatsAppSendEvent.of(companyId, conversationId, persisted.getId(), channel.getId(),
                                conversation.getExternalPhone(), capped));
            } catch (Exception e) {
                messagePersister.markFailed(persisted.getId(), conversationId, e.getMessage());
                log.warn("Falha ao enfileirar envio de auto-resposta company={} conversation={}: {}",
                        companyId, conversationId, e.getMessage());
            }
        }
    }

    /**
     * Espera a janela de agrupamento e verifica se o paciente mandou outra
     * mensagem depois desta. Sem janela configurada, nunca agrupa.
     */
    private boolean newerInboundArrived(UUID conversationId, UUID inboundMessageId) {
        if (replyDebounceMillis <= 0 || inboundMessageId == null) {
            return false;
        }
        return messageRepository.findById(inboundMessageId)
                .map(inbound -> messageRepository.existsInboundAfter(conversationId, inbound.getCreatedAt()))
                .orElse(false);
    }

    private boolean supersededByNewerInbound(UUID conversationId, UUID inboundMessageId) {
        if (replyDebounceMillis <= 0 || inboundMessageId == null) {
            return false;
        }
        try {
            Thread.sleep(replyDebounceMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        return messageRepository.findById(inboundMessageId)
                .map(inbound -> messageRepository.existsInboundAfter(conversationId, inbound.getCreatedAt()))
                .orElse(false);
    }

    private com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository flowRepository;

    /** Opcional: com ele, a IA recebe o que o fluxo do canal coletou antes dela. */
    @Autowired(required = false)
    public void setFlowRepository(
            com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository flowRepository) {
        this.flowRepository = flowRepository;
    }

    /** Variáveis da última execução de fluxo do protocolo atual, como contexto de sistema. */
    private java.util.Optional<AiProvider.ChatMessage> flowVariablesMessage(AgentRuntimeInput input) {
        if (flowRepository == null || input.conversationId() == null) {
            return java.util.Optional.empty();
        }
        try {
            return flowRepository.lastRunInCurrentTicket(input.companyId(), input.conversationId())
                    .map(run -> flowRepository.variables(input.companyId(), run.id()))
                    .filter(vars -> vars != null && !vars.isEmpty())
                    .map(vars -> new AiProvider.ChatMessage("system",
                            "Dados já coletados pelo fluxo de atendimento desta conversa (use-os, não pergunte de novo): "
                                    + new com.fasterxml.jackson.databind.ObjectMapper().valueToTree(vars)));
        } catch (RuntimeException e) {
            log.warn("[AI][FLUXO] conversationId={} variáveis do fluxo indisponíveis: {}", input.conversationId(),
                    e.getMessage());
            return java.util.Optional.empty();
        }
    }

    static boolean shouldReplyWithVoice(VoiceReplyMode mode, boolean inboundIsAudio) {
        return mode == VoiceReplyMode.ALWAYS || (mode == VoiceReplyMode.MIRROR && inboundIsAudio);
    }

    private String generateReply(AgentConfig agentConfig, AgentRuntimeInput input) {
        UUID conversationId = input.conversationId();
        long generationStart = System.nanoTime();
        try {
            // Contexto montado em UM lugar (AgentContextBuilder) e renderizado em UM lugar.
            AgentContext context = contextBuilder.build(agentConfig, input);
            List<AiProvider.ChatMessage> messages = new ArrayList<>(AgentContextRenderer.render(context));
            flowVariablesMessage(input).ifPresent(m -> messages.add(Math.min(1, messages.size()), m));
            List<AiProvider.ToolDefinition> tools = context.tools().definitions();
            AgentToolSession toolSession = contextBuilder.toolSession(agentConfig, input, context.patient());

            AiProvider.GenerationParams params = new AiProvider.GenerationParams(
                    agentConfig.getModel(), agentConfig.getTemperature(), agentConfig.getMaxTokens(), null);
            AiProvider.ChatResult result = null;
            for (int round = 0; round <= MAX_TOOL_ROUNDS; round++) {
                // Na última rodada, sem ferramentas: o modelo é obrigado a responder em texto.
                List<AiProvider.ToolDefinition> roundTools = round < MAX_TOOL_ROUNDS ? tools : List.of();
                result = aiChatFailover.chat(new AiProvider.ChatRequest(
                        agentConfig.getCompanyId(), null, messages, roundTools).withParams(params)
                        .withUsage(AiUsageSource.AGENT, "agent.whatsapp_auto_reply", conversationId.toString()));
                if (result == null || !result.hasToolCalls()) {
                    break;
                }
                messages.add(new AiProvider.ChatMessage("assistant", result.content(), result.toolCalls(), null));
                for (AiProvider.ToolCall call : result.toolCalls()) {
                    String output = context.tools().execute(toolSession, call);
                    TenantContext.setCompanyId(agentConfig.getCompanyId());
                    messages.add(new AiProvider.ChatMessage("tool", output, null, call.id()));
                }
            }

            String reply = result != null ? result.content() : null;
            if (reply == null || reply.isBlank()) {
                log.warn("IA retornou resposta vazia (company={}, elapsedMs={})",
                        agentConfig.getCompanyId(), elapsedMillis(generationStart));
                return null;
            }
            log.info("Auto-resposta gerada (company={}, conversation={}, model={}, elapsedMs={})",
                    agentConfig.getCompanyId(), conversationId,
                    params.model() != null ? params.model() : "default", elapsedMillis(generationStart));
            return reply.trim();
        } catch (AiProviderException e) {
            log.error("Falha na geração da auto-resposta (company={}, conversation={}, recuperável={}, elapsedMs={}): {}",
                    agentConfig.getCompanyId(), conversationId, e.isRecoverable(),
                    elapsedMillis(generationStart), safeMessage(e));
            return null;
        }
    }

    /**
     * Histórico recente da conversa REAL de WhatsApp (Conversation/Message — NUNCA
     * AiConversation/AiMessage): INBOUND→user / OUTBOUND→assistant; janela de 20
     * mensagens com poda consistente com o orçamento de tokens ({@code maxTokens}),
     * priorizando as mais recentes. A mensagem em processamento é excluída — ela
     * entra uma única vez como mensagem atual. Histórico NÃO é memória.
     */
    private ConversationHistory loadHistory(AgentConfig agentConfig, UUID companyId, UUID conversationId,
                                            UUID inboundMessageId) {
        // "Reiniciar IA": o que veio antes do reinício não entra no contexto.
        LocalDateTime restartedAt = eventRepository == null ? null
                : eventRepository.lastAt(companyId, conversationId, ConversationEventType.AI_RESTARTED).orElse(null);
        int outputBudget = agentConfig.getMaxTokens() != null && agentConfig.getMaxTokens() > 0
                ? agentConfig.getMaxTokens() : DEFAULT_MAX_TOKENS;
        List<Message> content = messageRepository.findRecentByConversation(conversationId,
                HUMAN_HANDOFF_HISTORY_LIMIT);
        if (restartedAt != null) {
            content = content.stream()
                    .filter(m -> m.getCreatedAt() == null || !m.getCreatedAt().isBefore(restartedAt))
                    .toList();
        }
        // A equipe atendeu nesta janela: o agente retoma com contexto ampliado
        // (mais mensagens e o dobro do orçamento) para não perder o assunto.
        boolean humanHandled = content.stream().anyMatch(m -> m.getSentBy() == MessageAuthor.HUMAN);
        // Fase 3.1: a janela de memória do agente (10/20/40) substitui o padrão.
        int window = agentConfig.getMemoryWindow() > 0 ? agentConfig.getMemoryWindow() : HISTORY_LIMIT;
        if (!humanHandled && content.size() > window) {
            content = content.subList(content.size() - window, content.size());
        }
        int historyCharBudget = outputBudget * HISTORY_TOKEN_MULTIPLIER * CHARS_PER_TOKEN * (humanHandled ? 2 : 1);

        List<ConversationHistory.Entry> kept = new ArrayList<>();
        int usedChars = 0;
        // Histórico vem em ordem cronológica; percorre dos mais recentes aos mais antigos.
        for (int i = content.size() - 1; i >= 0; i--) {
            Message m = content.get(i);
            if (m.getBody() == null || m.getBody().isBlank()) {
                continue;
            }
            if (inboundMessageId != null && inboundMessageId.equals(m.getId())) {
                continue;
            }
            String role = m.getDirection() == MessageDirection.INBOUND ? "user" : "assistant";
            String text = m.getSentBy() == MessageAuthor.HUMAN ? HUMAN_PREFIX + m.getBody() : m.getBody();
            int estimated = text.length() + role.length();
            // Sempre mantém pelo menos a mensagem mais recente; depois obedece ao orçamento.
            if (usedChars + estimated > historyCharBudget && !kept.isEmpty()) {
                break;
            }
            kept.add(0, new ConversationHistory.Entry(role, text));
            usedChars += estimated;
        }
        return new ConversationHistory(kept, humanHandled);
    }

    /** Troca {{empresa}} pelo nome da empresa; sem nome, usa "nossa empresa". */
    static String greeting(String template, String companyName) {
        return AgentTemplateCatalog.fillCompany(template, companyName);
    }

    private String companyName(UUID companyId) {
        if (companyRepository == null) {
            return null;
        }
        try {
            return companyRepository.findById(companyId)
                    .map(c -> c.getTradingName() != null && !c.getTradingName().isBlank()
                            ? c.getTradingName() : c.getLegalName())
                    .orElse(null);
        } catch (RuntimeException e) {
            log.warn("Nome da empresa indisponível para a saudação (company={}): {}", companyId, e.getMessage());
            return null;
        } finally {
            TenantContext.setCompanyId(companyId);
        }
    }

    private boolean isWithinCooldown(AgentConfig agentConfig, UUID companyId, UUID conversationId) {
        if (agentConfig.getCooldownMinutes() <= 0) {
            return false;
        }
        return autoReplyRepository.lastAutoReplyAt(companyId, conversationId)
                .map(last -> last.plusMinutes(agentConfig.getCooldownMinutes()).isAfter(LocalDateTime.now()))
                .orElse(false);
    }

    private String capLength(String value, int maxChars) {
        return value.length() <= maxChars ? value : value.substring(0, maxChars);
    }

    private static long elapsedMillis(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private static String safeMessage(Throwable t) {
        String msg = t.getMessage();
        return msg == null ? t.getClass().getSimpleName() : msg;
    }

    private boolean recentlyReturnedToAi(UUID companyId, UUID conversationId) {
        if (eventRepository == null) {
            return false;
        }
        try {
            return eventRepository.lastAt(companyId, conversationId, ConversationEventType.RETURNED_TO_ASSISTANT)
                    .map(at -> at.isAfter(java.time.LocalDateTime.now().minus(BotDetectionToolProvider.RETURNED_GRACE)))
                    .orElse(false);
        } catch (RuntimeException e) {
            return false;
        } finally {
            TenantContext.setCompanyId(companyId);
        }
    }
}
