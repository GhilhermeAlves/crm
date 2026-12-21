package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.ChannelTemplateRepository;
import com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageMedia;
import com.becommerce.crm.communication.omnichannel.application.dto.OutboundFile;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.MediaFile;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.MediaRules;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.masterdata.company.application.service.CompanyQuotaService;
import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationDetailResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationEventResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxListResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageHit;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageQuery;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ResolveRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.CloseReasonRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxQueryRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppAutoAiEvent;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.MessageAuthor;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.becommerce.crm.communication.omnichannel.domain.ConversationResolvedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationPinRepository;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Inbox omnichannel: listar conversas, detalhar, enviar e marcar como lida (Sprint 16). */
@Service
public class OmnichannelInboxService implements OmnichannelInboxUseCase {

    private static final Logger log = LoggerFactory.getLogger(OmnichannelInboxService.class);

    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelMessageRepository messageRepository;
    private final OmnichannelChannelRepository channelRepository;
    private final WhatsAppEventPublisher eventPublisher;
    private final OmnichannelMessagePersister messagePersister;
    private final TenantAuditRecorder auditor;
    private final OmnichannelInboxQueryRepository inboxQuery;
    private final OmnichannelQueueRepository queueRepository;
    private final ConversationEventRepository eventRepository;
    private final InboxAgentRepository agentRepository;
    private final CloseReasonRepository closeReasonRepository;
    private final TicketService ticketService;
    private final MessageWindowPolicy windowPolicy;
    private final MessageMediaRepository mediaRepository;
    private final CompanyQuotaService quota;
    private final ChannelTemplateRepository templateRepository;
    private final ConversationPinRepository pinRepository;
    private ApplicationEventPublisher domainEvents;

    /** Opcional (setter) para não mudar o construtor usado em testes. */
    @Autowired(required = false)
    void setDomainEvents(ApplicationEventPublisher domainEvents) {
        this.domainEvents = domainEvents;
    }

    public OmnichannelInboxService(OmnichannelConversationRepository conversationRepository,
                                   OmnichannelMessageRepository messageRepository,
                                   OmnichannelChannelRepository channelRepository,
                                   WhatsAppEventPublisher eventPublisher,
                                   OmnichannelMessagePersister messagePersister,
                                   TenantAuditRecorder auditor,
                                   OmnichannelInboxQueryRepository inboxQuery,
                                   OmnichannelQueueRepository queueRepository,
                                   ConversationEventRepository eventRepository,
                                   InboxAgentRepository agentRepository,
                                   CloseReasonRepository closeReasonRepository,
                                   TicketService ticketService,
                                   MessageWindowPolicy windowPolicy,
                                   MessageMediaRepository mediaRepository,
                                   CompanyQuotaService quota,
                                   ChannelTemplateRepository templateRepository,
                                   ConversationPinRepository pinRepository) {
        this.templateRepository = templateRepository;
        this.pinRepository = pinRepository;
        this.mediaRepository = mediaRepository;
        this.quota = quota;
        this.windowPolicy = windowPolicy;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.channelRepository = channelRepository;
        this.eventPublisher = eventPublisher;
        this.messagePersister = messagePersister;
        this.auditor = auditor;
        this.inboxQuery = inboxQuery;
        this.queueRepository = queueRepository;
        this.eventRepository = eventRepository;
        this.agentRepository = agentRepository;
        this.closeReasonRepository = closeReasonRepository;
        this.ticketService = ticketService;
    }

    @Override
    @Transactional(readOnly = true)
    public InboxListResponse listConversations(UUID companyId, UUID userId, InboxFilter filter,
                                               int page, int pageSize) {
        try {
            TenantContext.setCompanyId(companyId);
            InboxFilter f = filter != null ? filter : InboxFilter.none();
            LocalDateTime now = LocalDateTime.now();
            PageResponse<ConversationResponse> result = inboxQuery.search(companyId, userId, f, now, page, pageSize);
            Map<InboxTab, Long> counts = inboxQuery.countByTab(companyId, userId, f, now);
            return new InboxListResponse(result.content(), result.page(), result.pageSize(),
                    result.totalElements(), result.totalPages(), counts);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ConversationDetailResponse getConversation(UUID companyId, UUID conversationId, int page, int pageSize) {
        try {
            TenantContext.setCompanyId(companyId);
            Conversation c = requireOwned(companyId, conversationId);
            PageResponse<Message> messages = messageRepository.findByConversation(conversationId, page, pageSize);
            Map<UUID, MessageMedia> media = mediaRepository.findByMessages(companyId,
                    messages.content().stream().map(Message::getId).toList());
            PageResponse<MessageResponse> messageContent = PageResponse.of(
                    messages.content().stream().map(m -> toMessageResponse(m, media.get(m.getId()))).toList(),
                    page, pageSize, messages.totalElements());
            return ConversationDetailResponse.of(toConversationResponse(c), messageContent);
        } finally {
            TenantContext.clear();
        }
    }

    private static final int SEARCH_MIN_LENGTH = 2;
    private static final int SEARCH_LIMIT = 50;

    @Override
    @Transactional(readOnly = true)
    public java.util.List<MessageSearchResult> searchMessages(UUID companyId, UUID conversationId, String text) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwned(companyId, conversationId);
            String q = text == null ? "" : text.trim();
            return q.length() < SEARCH_MIN_LENGTH ? java.util.List.of()
                    : inboxQuery.searchMessages(companyId, conversationId, q, SEARCH_LIMIT);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InboxMessageHit> searchAllMessages(UUID companyId, UUID userId, InboxMessageQuery query,
                                                           int page, int pageSize) {
        MessageSearchText text = MessageSearchText.parse(query.text());
        if (text.isTooShort()) {
            return PageResponse.of(List.of(), page, pageSize, 0);
        }
        return inTenant(companyId, () -> inboxQuery.searchAllMessages(companyId, userId, query, text,
                LocalDateTime.now(), page, pageSize));
    }

    /**
     * Grava a mensagem e devolve na hora; quem envia é o consumidor da fila. Sem transação
     * externa: a mensagem já está gravada quando o evento sai.
     */
    @Override
    public MessageResponse send(UUID companyId, UUID conversationId, String body, String senderName) {
        try {
            TenantContext.setCompanyId(companyId);
            Conversation conversation = requireOwned(companyId, conversationId);
            Channel channel = channelRepository.findById(conversation.getChannelId())
                    .orElseThrow(() -> new OmnichannelNotFoundException(conversation.getChannelId(), "Canal"));
            windowPolicy.requireOpen(channel, conversationId);

            Message message = Message.createOutbound(companyId, conversationId, channel.getId(),
                    channel.getExternalId(), conversation.getExternalPhone(), body, UUID.randomUUID());
            message.markSentBy(MessageAuthor.HUMAN);
            message.markOrigin(MessageOrigin.AGENT, senderName);
            Message persisted = messagePersister.persistPending(message);
            enqueue(persisted);
            return toMessageResponse(persisted);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    public MessageResponse retry(UUID companyId, UUID conversationId, UUID messageId) {
        try {
            TenantContext.setCompanyId(companyId);
            Conversation conversation = requireOwned(companyId, conversationId);
            Message message = requireMessage(conversationId, messageId);
            if (templateRepository.findByMessage(companyId, messageId).isEmpty()) {
                channelRepository.findById(conversation.getChannelId())
                        .ifPresent(channel -> windowPolicy.requireOpen(channel, conversationId));
            }
            if (!messagePersister.requeueFailed(companyId, messageId)) {
                // Clique repetido: a mensagem já voltou para a fila ou já saiu.
                return toMessageResponse(message);
            }
            Message requeued = requireMessage(conversationId, messageId);
            enqueue(requeued);
            return toMessageResponse(requeued);
        } finally {
            TenantContext.clear();
        }
    }

    /** Limite da Meta para legendas. */
    private static final int CAPTION_MAX = 1024;

    @Override
    public MessageResponse sendMedia(UUID companyId, UUID conversationId, OutboundFile file, Actor actor) {
        String mimeType = MediaRules.requireSendable(file.data(), file.fileName());
        String caption = file.caption() == null || file.caption().isBlank() ? null : file.caption().trim();
        MessageType type = MediaRules.messageType(mimeType);
        if (caption != null && caption.length() > CAPTION_MAX) {
            throw new OmnichannelValidationException("A legenda pode ter até " + CAPTION_MAX + " caracteres.");
        }
        if (caption != null && type == MessageType.AUDIO) {
            throw new OmnichannelValidationException("Áudio não leva legenda. Envie o texto em outra mensagem.");
        }
        try {
            TenantContext.setCompanyId(companyId);
            Conversation conversation = requireOwned(companyId, conversationId);
            Channel channel = channelRepository.findById(conversation.getChannelId())
                    .orElseThrow(() -> new OmnichannelNotFoundException(conversation.getChannelId(), "Canal"));
            if (channel.getType() == ChannelType.INSTAGRAM) {
                throw new OmnichannelValidationException("Ainda não é possível enviar arquivos pelo Instagram.");
            }
            windowPolicy.requireOpen(channel, conversationId);
            quota.assertCanAddSpace(companyId, file.data().length);

            String fileName = file.fileName() == null || file.fileName().isBlank() ? "arquivo" : file.fileName();
            Message message = Message.createOutbound(companyId, conversationId, channel.getId(),
                    channel.getExternalId(), conversation.getExternalPhone(),
                    caption != null ? caption : fileLabel(type, fileName), UUID.randomUUID());
            message.markType(type);
            message.markSentBy(MessageAuthor.HUMAN);
            message.markOrigin(MessageOrigin.AGENT, actor.name());
            Message persisted = messagePersister.persistPending(message, saved -> mediaRepository.store(companyId,
                    saved.getId(), new MediaFile(file.data(), mimeType, fileName, caption), actor.userId()));
            enqueue(persisted);
            return toMessageResponse(persisted,
                    new MessageMedia(fileName, mimeType, (long) file.data().length, MediaStatus.STORED));
        } finally {
            TenantContext.clear();
        }
    }

    /** Texto da mensagem sem legenda: é o que aparece na lista de conversas e na busca. */
    private static String fileLabel(MessageType type, String fileName) {
        return switch (type) {
            case IMAGE -> "🖼️ Imagem";
            case AUDIO -> "🎤 Áudio";
            default -> "📎 " + fileName;
        };
    }

    private Message requireMessage(UUID conversationId, UUID messageId) {
        return messageRepository.findById(messageId)
                .filter(m -> m.getConversationId().equals(conversationId))
                .orElseThrow(() -> new OmnichannelNotFoundException(messageId, "Registro de mensagem"));
    }

    /** Se a fila estiver fora do ar, a mensagem fica PENDING e a recuperação a republica. */
    private void enqueue(Message m) {
        SendQueue.enqueue(eventPublisher, m);
    }

    @Override
    @Transactional
    public void markRead(UUID companyId, UUID conversationId) {
        try {
            TenantContext.setCompanyId(companyId);
            Conversation conversation = requireOwned(companyId, conversationId);
            conversation.markRead();
            conversationRepository.save(conversation);
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public ConversationResponse takeover(UUID companyId, UUID conversationId, Actor actor) {
        return change(companyId, conversationId, c -> c.accept(actor.userId()), actor,
                ConversationEventType.ACCEPTED, null,
                "Conversa assumida por atendimento humano (IA autônoma suspensa)");
    }

    @Override
    @Transactional
    public ConversationResponse release(UUID companyId, UUID conversationId, Actor actor) {
        ConversationResponse response = change(companyId, conversationId, Conversation::releaseAutomation, actor,
                ConversationEventType.RETURNED_TO_ASSISTANT, null,
                "Atendimento automático (IA) restabelecido na conversa");
        replyPendingAfterRelease(companyId, conversationId);
        return response;
    }

    /** Mensagem do cliente mais antiga que isto não é respondida ao devolver: virou conversa velha. */
    static final java.time.Duration PENDING_REPLY_WINDOW = java.time.Duration.ofHours(24);

    /**
     * Ao devolver para a IA, ela responde o que ficou sem resposta durante a pausa: a última mensagem do
     * cliente, se nada foi enviado depois dela (as anteriores entram no histórico). Antes a pessoa precisava
     * mandar tudo de novo. A publicação sai depois do commit; o consumer revalida o modo da conversa.
     */
    private void replyPendingAfterRelease(UUID companyId, UUID conversationId) {
        try {
            TenantContext.setCompanyId(companyId);
            Conversation conversation = conversationRepository.findById(conversationId).orElse(null);
            if (conversation == null || conversation.getExternalPhone() == null) {
                return;
            }
            List<Message> recent = messageRepository.findRecentByConversation(conversationId, 1);
            if (recent.isEmpty()) {
                return;
            }
            Message last = recent.get(recent.size() - 1);
            if (last.getDirection() != MessageDirection.INBOUND || last.getCreatedAt() == null
                    || last.getCreatedAt().isBefore(LocalDateTime.now().minus(PENDING_REPLY_WINDOW))) {
                return;
            }
            eventPublisher.publishAutoAi(WhatsAppAutoAiEvent.of(companyId, conversationId, last.getId(),
                    conversation.getExternalPhone(), last.getBody(), last.getSenderName()));
            log.info("[INBOX] conversa devolvida para a IA com mensagem pendente (company={}, conversation={})",
                    companyId, conversationId);
        } catch (RuntimeException e) {
            log.warn("Falha ao acionar a IA após devolver (company={}, conversation={}): {}",
                    companyId, conversationId, e.getMessage());
        } finally {
            TenantContext.clear();
        }
    }

    @Override
    @Transactional
    public ConversationResponse accept(UUID companyId, UUID conversationId, Actor actor) {
        return change(companyId, conversationId, c -> c.accept(actor.userId()), actor,
                ConversationEventType.ACCEPTED, null, "Conversa aceita por atendente (IA autônoma suspensa)");
    }

    @Override
    @Transactional
    public ConversationResponse resolve(UUID companyId, UUID conversationId, ResolveRequest request, Actor actor) {
        ResolveRequest r = request != null ? request : ResolveRequest.empty();
        CloseReasonResponse reason = r.closeReasonId() == null ? null
                : inTenant(companyId, () -> closeReasonRepository.findActive(companyId, r.closeReasonId()))
                        .orElseThrow(() -> new OmnichannelNotFoundException(r.closeReasonId(), "Motivo"));
        String note = r.note() == null || r.note().isBlank() ? null : r.note().trim();
        ConversationResponse resolved = change(companyId, conversationId, c -> {
            c.resolve();
            ticketService.close(c, reason, note, actor);
        }, actor, ConversationEventType.RESOLVED, reason == null ? null : reason.name(), "Conversa resolvida");
        if (domainEvents != null) {
            domainEvents.publishEvent(new ConversationResolvedEvent(companyId, conversationId, actor == null ? null : actor.userId()));
        }
        return resolved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketResponse> listTickets(UUID companyId, UUID conversationId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, conversationId);
            return ticketService.history(companyId, conversationId);
        });
    }

    private static final DateTimeFormatter SNOOZE_DETAIL = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    @Override
    @Transactional
    public ConversationResponse snooze(UUID companyId, UUID conversationId, LocalDateTime until, Actor actor) {
        return change(companyId, conversationId, c -> c.snooze(until), actor,
                ConversationEventType.SNOOZED, until.format(SNOOZE_DETAIL), "Conversa adiada até " + until);
    }

    @Override
    @Transactional
    public ConversationResponse assign(UUID companyId, UUID conversationId, UUID userId, Actor actor) {
        AgentOption agent = inTenant(companyId, () -> agentRepository.findActive(companyId, userId))
                .orElseThrow(() -> new OmnichannelNotFoundException(userId, "Atendente"));
        ConversationResponse r = change(companyId, conversationId, c -> c.accept(agent.id()), actor,
                ConversationEventType.ASSIGNED, agent.name(), "Conversa encaminhada para " + agent.name());
        return withNames(r, r.queueId(), r.queueName(), agent.name());
    }

    @Override
    @Transactional
    public ConversationResponse unassign(UUID companyId, UUID conversationId, Actor actor) {
        return change(companyId, conversationId, Conversation::unassign, actor,
                ConversationEventType.UNASSIGNED, null, "Responsável removido da conversa");
    }

    @Override
    @Transactional
    public ConversationResponse setPending(UUID companyId, UUID conversationId, Actor actor) {
        return change(companyId, conversationId, Conversation::setPending, actor,
                ConversationEventType.SET_PENDING, null, "Conversa devolvida para Aguardando");
    }

    @Override
    @Transactional
    public ConversationResponse restartAi(UUID companyId, UUID conversationId, Actor actor) {
        // Nada muda na conversa: o evento marca de onde o assistente volta a ler.
        return change(companyId, conversationId, c -> { }, actor, ConversationEventType.AI_RESTARTED, null,
                "Assistente reiniciado: mensagens anteriores deixam de ser consideradas");
    }

    @Override
    @Transactional
    public void setPinned(UUID companyId, UUID conversationId, UUID userId, boolean pinned) {
        inTenant(companyId, () -> {
            requireOwned(companyId, conversationId);
            if (pinned) {
                pinRepository.pin(companyId, userId, conversationId);
            } else {
                pinRepository.unpin(companyId, userId, conversationId);
            }
            return null;
        });
    }

    @Override
    @Transactional
    public ConversationResponse markUnread(UUID companyId, UUID conversationId, Actor actor) {
        return change(companyId, conversationId, Conversation::markUnread, actor,
                ConversationEventType.MARKED_UNREAD, null, "Conversa marcada como não lida");
    }

    private static final int EVENTS_LIMIT = 200;

    @Override
    @Transactional(readOnly = true)
    public List<ConversationEventResponse> listEvents(UUID companyId, UUID conversationId) {
        return inTenant(companyId, () -> {
            requireOwned(companyId, conversationId);
            return eventRepository.findRecent(companyId, conversationId, EVENTS_LIMIT);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<AgentOption> listAgents(UUID companyId) {
        return inTenant(companyId, () -> agentRepository.findActive(companyId));
    }

    @Override
    @Transactional
    public ConversationResponse moveToQueue(UUID companyId, UUID conversationId, UUID queueId, Actor actor) {
        String queueName = queueId == null ? null : inTenant(companyId, () -> queueRepository
                .findById(companyId, queueId)
                .orElseThrow(() -> new OmnichannelNotFoundException(queueId, "Setor")).name());
        String label = queueName != null ? queueName : "Geral";
        ConversationResponse r = change(companyId, conversationId, c -> c.moveToQueue(queueId), actor,
                ConversationEventType.SECTOR_CHANGED, label, "Conversa movida para o setor " + label);
        return withNames(r, queueId, queueName, r.assigneeName());
    }

    /** Nomes que a consulta ainda não enxerga, porque a mudança é desta mesma transação. */
    private static ConversationResponse withNames(ConversationResponse r, UUID queueId, String queueName,
                                                  String assigneeName) {
        return new ConversationResponse(r.id(), r.channelId(), r.contactId(), r.externalPhone(), r.status(),
                r.mode(), r.lastMessageAt(), r.lastMessage(), r.unreadCount(), r.createdAt(), r.contactName(),
                r.contactAvatarUrl(), r.channelName(), queueId, queueName, r.assigneeId(), assigneeName,
                r.waitingSince(), r.firstResponseAt(), r.snoozedUntil(), r.isGroup(), r.sla(), r.window(),
                r.lastMessageDirection(), r.lastMessageStatus(), r.pinned(), r.agentName());
    }

    /** Muda a conversa e grava o registro na mesma transação: não há mudança sem autor e hora. */
    private ConversationResponse change(UUID companyId, UUID conversationId, Consumer<Conversation> action,
                                        Actor actor, ConversationEventType type, String detail,
                                        String description) {
        return inTenant(companyId, () -> {
            Conversation conversation = requireOwned(companyId, conversationId);
            action.accept(conversation);
            conversationRepository.save(conversation);
            ticketService.ensureOpen(conversation, LocalDateTime.now());
            eventRepository.append(companyId, conversationId, type, actor, detail);
            audit(companyId, conversationId, description);
            return toConversationResponse(conversation);
        });
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }

    private void audit(UUID companyId, UUID conversationId, String description) {
        try {
            auditor.record(companyId, AuditAction.UPDATE, AuditModule.OMNICHANNEL,
                    "Conversation", conversationId.toString(), description, null, null);
        } catch (RuntimeException e) {
            log.warn("Falha ao registrar auditoria (company={}, conversation={}): {}",
                    companyId, conversationId, e.getMessage());
        }
    }

    /** Resposta enriquecida (contato, canal, atendente); cai nos dados do domínio se a consulta falhar. */
    private ConversationResponse toConversationResponse(Conversation c) {
        return inboxQuery.findById(c.getCompanyId(), c.getId(), LocalDateTime.now())
                .map(row -> withDomainState(row, c))
                .orElseGet(() -> new ConversationResponse(c.getId(), c.getChannelId(), c.getContactId(),
                        c.getExternalPhone(), c.getStatus(), c.getMode(), c.getLastMessageAt(),
                        messageRepository.findLastBodyByConversation(c.getId()).orElse(null),
                        c.getUnreadCount(), c.getCreatedAt(), null, null, null, c.getQueueId(), null,
                        c.getAssigneeId(), null, c.getWaitingSince(), c.getFirstResponseAt(),
                        c.getSnoozedUntil(), c.isGroup()));
    }

    /** O estado vem do domínio (pode ainda não ter sido gravado); só os nomes vêm da consulta. */
    private static ConversationResponse withDomainState(ConversationResponse row, Conversation c) {
        return new ConversationResponse(c.getId(), c.getChannelId(), c.getContactId(), c.getExternalPhone(),
                c.getStatus(), c.getMode(), c.getLastMessageAt(), row.lastMessage(), c.getUnreadCount(),
                c.getCreatedAt(), row.contactName(), row.contactAvatarUrl(), row.channelName(), c.getQueueId(),
                java.util.Objects.equals(row.queueId(), c.getQueueId()) ? row.queueName() : null,
                c.getAssigneeId(), java.util.Objects.equals(row.assigneeId(), c.getAssigneeId()) ? row.assigneeName() : null,
                c.getWaitingSince(), c.getFirstResponseAt(), c.getSnoozedUntil(), c.isGroup(), row.sla(), row.window(),
                row.lastMessageDirection(), row.lastMessageStatus(), row.pinned(), row.agentName());
    }

    private Conversation requireOwned(UUID companyId, UUID conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
        if (!conversation.getCompanyId().equals(companyId)) {
            throw new OmnichannelNotFoundException(conversationId, "Conversa");
        }
        return conversation;
    }

    private static MessageResponse toMessageResponse(Message m) {
        return toMessageResponse(m, null);
    }

    private static MessageResponse toMessageResponse(Message m, MessageMedia media) {
        return new MessageResponse(m.getId(), m.getConversationId(), m.getDirection(),
                m.getSenderPhone(), m.getRecipientPhone(), m.getType(), m.getBody(),
                m.getStatus(), m.getExternalMessageId(), m.getProviderError(), m.getSentAt(), m.getCreatedAt(),
                m.getOrigin(), m.getSenderName(), media);
    }
}
