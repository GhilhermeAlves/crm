package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.ResolveRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxListResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.CloseReasonRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxQueryRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.domain.InboxQueue;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OmnichannelInboxServiceTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID channelId = UUID.randomUUID();
    private final UUID contactId = UUID.randomUUID();

    @Mock OmnichannelConversationRepository conversationRepository;
    @Mock OmnichannelMessageRepository messageRepository;
    @Mock OmnichannelChannelRepository channelRepository;
    @Mock WhatsAppEventPublisher eventPublisher;
    @Mock OmnichannelMessagePersister messagePersister;
    @Mock TenantAuditRecorder auditor;
    @Mock OmnichannelInboxQueryRepository inboxQuery;
    @Mock OmnichannelQueueRepository queueRepository;
    @Mock ConversationEventRepository eventRepository;
    @Mock InboxAgentRepository agentRepository;
    @Mock CloseReasonRepository closeReasonRepository;
    @Mock TicketService ticketService;
    @Mock MessageWindowPolicy windowPolicy;
    @Mock com.becommerce.crm.communication.omnichannel.application.port.output.ChannelTemplateRepository templateRepository;
    @Mock com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository mediaRepository;
    @Mock com.becommerce.crm.masterdata.company.application.service.CompanyQuotaService quota;
    private final UUID userId = UUID.randomUUID();
    private final Actor actor = new Actor(userId, "Ana Lima");

    @InjectMocks OmnichannelInboxService service;

    @BeforeEach
    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    private Conversation conversation() {
        return Conversation.reconstitute(UUID.randomUUID(), companyId, channelId, contactId,
                "+5511999998888", com.becommerce.crm.communication.omnichannel.domain.ConversationStatus.OPEN,
                null, 0, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
    }

    private Channel channel() {
        return Channel.reconstitute(channelId, companyId, ChannelType.WHATSAPP, ChannelProvider.FAKE,
                "Comercial", ChannelStatus.ACTIVE, "espaco-a", null, null,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
    }

    @Test
    void send_gravaPendenteEEnfileiraSemChamarOProvedor() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        when(messagePersister.persistPending(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        MessageResponse response = service.send(companyId, c.getId(), "Bom dia!");

        assertEquals(MessageStatus.PENDING, response.status());
        var order = org.mockito.Mockito.inOrder(messagePersister, eventPublisher);
        order.verify(messagePersister).persistPending(any(Message.class));
        order.verify(eventPublisher).publishSend(org.mockito.ArgumentMatchers.argThat(e ->
                e.outboundMessageId().equals(response.id()) && e.followUpId() == null && !e.voice()));
        verify(messagePersister, never()).markSent(any(), any(), any());
    }

    @Test
    void send_comFilaForaDoAr_respondeMesmoAssim() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        when(messagePersister.persistPending(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new IllegalStateException("rabbit down")).when(eventPublisher).publishSend(any());

        MessageResponse response = service.send(companyId, c.getId(), "oi");

        assertEquals(MessageStatus.PENDING, response.status());
        verify(messagePersister, never()).markFailed(any(), any(), any());
    }

    private Message failedMessage(UUID conversationId) {
        Message m = Message.createOutbound(companyId, conversationId, channelId,
                "espaco-a", "+5511999998888", "Bom dia!", UUID.randomUUID());
        m.markStatus(MessageStatus.FAILED, "Evolution HTTP 500");
        return m;
    }

    @Test
    void retry_devolveAFilaUmaVezSo() {
        Conversation c = conversation();
        Message failed = failedMessage(c.getId());
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(messageRepository.findById(failed.getId())).thenReturn(Optional.of(failed));
        when(messagePersister.requeueFailed(companyId, failed.getId())).thenReturn(true, false);

        service.retry(companyId, c.getId(), failed.getId());
        service.retry(companyId, c.getId(), failed.getId());

        verify(eventPublisher, org.mockito.Mockito.times(1)).publishSend(any());
    }

    @Test
    void retry_mensagemDeOutraConversa_naoEncontrada() {
        Conversation c = conversation();
        Message other = failedMessage(UUID.randomUUID());
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(messageRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.retry(companyId, c.getId(), other.getId()));
        verify(messagePersister, never()).requeueFailed(any(), any());
    }

    @Test
    void send_whenConversationFromOtherCompany_shouldThrowNotFound() {
        Conversation other = Conversation.reconstitute(UUID.randomUUID(), UUID.randomUUID(), channelId, null,
                "+5511999998888", com.becommerce.crm.communication.omnichannel.domain.ConversationStatus.OPEN,
                null, 0, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(conversationRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.send(companyId, other.getId(), "oi"));
        verify(eventPublisher, never()).publishSend(any());
    }

    @Test
    void listConversations_shouldReturnPageWithTabCounts() {
        ConversationResponse row = response(UUID.randomUUID());
        InboxFilter filter = new InboxFilter(InboxTab.MINE, "maria", null, ChannelType.WHATSAPP, null, false);
        when(inboxQuery.search(eq(companyId), eq(userId), eq(filter), any(), eq(0), eq(20)))
                .thenReturn(PageResponse.of(List.of(row), 0, 20, 1));
        Map<InboxTab, Long> counts = new EnumMap<>(InboxTab.class);
        counts.put(InboxTab.MINE, 1L);
        counts.put(InboxTab.PENDING, 2L);
        when(inboxQuery.countByTab(eq(companyId), eq(userId), eq(filter), any())).thenReturn(counts);

        InboxListResponse result = service.listConversations(companyId, userId, filter, 0, 20);

        assertEquals(1, result.totalElements());
        assertEquals("Maria Souza", result.content().get(0).contactName());
        assertEquals(2L, result.counts().get(InboxTab.PENDING));
    }

    @Test
    void listConversations_withoutFilter_shouldUseNone() {
        when(inboxQuery.search(eq(companyId), eq(userId), eq(InboxFilter.none()), any(), eq(0), eq(20)))
                .thenReturn(PageResponse.of(List.of(), 0, 20, 0));
        when(inboxQuery.countByTab(eq(companyId), eq(userId), eq(InboxFilter.none()), any()))
                .thenReturn(Map.of());

        InboxListResponse result = service.listConversations(companyId, userId, null, 0, 20);

        assertEquals(0, result.totalElements());
    }

    @Test
    void send_shouldRecordAgentOriginAndName() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        when(messagePersister.persistPending(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        MessageResponse response = service.send(companyId, c.getId(), "Bom dia!", "Ana Lima");

        assertEquals(MessageOrigin.AGENT, response.origin());
        assertEquals("Ana Lima", response.senderName());
    }

    @Test
    void accept_shouldAssignCurrentUserAndSwitchToHuman() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        ConversationResponse row = response(c.getId());
        when(inboxQuery.findById(eq(companyId), eq(c.getId()), any())).thenReturn(Optional.of(row));

        ConversationResponse response = service.accept(companyId, c.getId(), actor);

        assertEquals(userId, c.getAssigneeId());
        assertEquals(ConversationMode.HUMAN, response.mode());
        assertEquals(userId, response.assigneeId());
        assertEquals("Maria Souza", response.contactName());
        verify(conversationRepository).save(c);
    }

    @Test
    void takeover_shouldAlsoAssignCurrentUser() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.takeover(companyId, c.getId(), actor);

        assertEquals(userId, response.assigneeId());
    }

    @Test
    void release_shouldClearAssignee() {
        Conversation c = conversation();
        c.accept(userId);
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.release(companyId, c.getId(), actor);

        assertNull(response.assigneeId());
    }

    @Test
    void resolve_shouldCloseConversation() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.resolve(companyId, c.getId(), null, actor);

        assertEquals(ConversationStatus.CLOSED, response.status());
        verify(auditor).record(eq(companyId), eq(AuditAction.UPDATE), eq(AuditModule.OMNICHANNEL),
                eq("Conversation"), eq(c.getId().toString()), eq("Conversa resolvida"), isNull(), isNull());
    }

    @Test
    void searchMessages_exigeDoisCaracteresEConversaDaEmpresa() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        var hit = new com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult(
                UUID.randomUUID(), LocalDateTime.now(), 42);
        when(inboxQuery.searchMessages(companyId, c.getId(), "laudo", 50)).thenReturn(java.util.List.of(hit));

        assertEquals(java.util.List.of(hit), service.searchMessages(companyId, c.getId(), " laudo "));
        assertTrue(service.searchMessages(companyId, c.getId(), "l").isEmpty());
        UUID otherCompany = UUID.randomUUID();
        assertThrows(OmnichannelNotFoundException.class,
                () -> service.searchMessages(otherCompany, c.getId(), "laudo"));
    }

    @Test
    void snooze_shouldStoreDeadline() {
        Conversation c = conversation();
        LocalDateTime until = LocalDateTime.now().plusHours(2);
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.snooze(companyId, c.getId(), until, actor);

        assertEquals(until, response.snoozedUntil());
        assertTrue(c.isSnoozed());
    }

    @Test
    void resolve_whenConversationFromOtherCompany_shouldThrow() {
        Conversation other = Conversation.reconstitute(UUID.randomUUID(), UUID.randomUUID(), channelId, null,
                "+5511999998888", ConversationStatus.OPEN, null, 0, LocalDateTime.now(), LocalDateTime.now());
        when(conversationRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class, () -> service.resolve(companyId, other.getId(), null, actor));
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void moveToQueue_shouldSetQueueAndReturnItsName() {
        Conversation c = conversation();
        UUID queueId = UUID.randomUUID();
        when(queueRepository.findById(companyId, queueId))
                .thenReturn(Optional.of(new InboxQueue(queueId, companyId, "Comercial", LocalDateTime.now())));
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.moveToQueue(companyId, c.getId(), queueId, actor);

        assertEquals(queueId, c.getQueueId());
        assertEquals("Comercial", response.queueName());
    }

    @Test
    void moveToQueue_whenQueueFromOtherCompany_shouldThrow() {
        UUID queueId = UUID.randomUUID();
        when(queueRepository.findById(companyId, queueId)).thenReturn(Optional.empty());

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.moveToQueue(companyId, UUID.randomUUID(), queueId, actor));
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void moveToQueue_withNull_shouldGoBackToGeral() {
        Conversation c = conversation();
        c.moveToQueue(UUID.randomUUID());
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.moveToQueue(companyId, c.getId(), null, actor);

        assertNull(c.getQueueId());
        assertNull(response.queueName());
    }

    private ConversationResponse response(UUID id) {
        return new ConversationResponse(id, channelId, contactId, "+5511999998888", ConversationStatus.OPEN,
                ConversationMode.AUTOMATIC, null, "Oi", 0, LocalDateTime.now(), "Maria Souza", null, "suporte",
                null, null, null, null, null, null, null, false);
    }

    @Test
    void markRead_shouldClearUnread() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        service.markRead(companyId, c.getId());
        assertEquals(0, c.getUnreadCount());
    }

    @Test
    void takeover_shouldSwitchConversationToHumanMode() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.takeover(companyId, c.getId(), actor);

        assertEquals(ConversationMode.HUMAN, c.getMode());
        assertEquals(ConversationMode.HUMAN, response.mode());
        verify(conversationRepository).save(c);
        verify(auditor).record(eq(companyId), eq(AuditAction.UPDATE), eq(AuditModule.OMNICHANNEL),
                eq("Conversation"), eq(c.getId().toString()), any(), isNull(), isNull());
    }

    @Test
    void takeover_whenConversationFromOtherCompany_shouldThrow() {
        Conversation other = Conversation.reconstitute(UUID.randomUUID(), UUID.randomUUID(), channelId, null,
                "+5511999998888", com.becommerce.crm.communication.omnichannel.domain.ConversationStatus.OPEN,
                null, 0, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(conversationRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.takeover(companyId, other.getId(), actor));
        verify(conversationRepository, never()).save(any());
        verify(auditor, never()).record(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void release_shouldRestoreAutomaticMode() {
        Conversation c = conversation();
        c.takeover();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.release(companyId, c.getId(), actor);

        assertEquals(ConversationMode.AUTOMATIC, c.getMode());
        assertEquals(ConversationMode.AUTOMATIC, response.mode());
        verify(conversationRepository).save(c);
        verify(auditor).record(eq(companyId), eq(AuditAction.UPDATE), eq(AuditModule.OMNICHANNEL),
                eq("Conversation"), eq(c.getId().toString()), any(), isNull(), isNull());
    }

    private Message pending(com.becommerce.crm.communication.omnichannel.domain.MessageDirection direction,
                            LocalDateTime at) {
        return Message.reconstitute(UUID.randomUUID(), companyId, UUID.randomUUID(), channelId, direction,
                "5511999998888", "120000000", com.becommerce.crm.communication.omnichannel.domain.MessageType.TEXT,
                "Quero um orçamento", MessageStatus.SENT, "w1", UUID.randomUUID(), null, null, null, at, at);
    }

    @Test
    void release_withUnansweredCustomerMessage_shouldAskTheAiToReply() {
        Conversation c = conversation();
        c.takeover();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        Message last = pending(com.becommerce.crm.communication.omnichannel.domain.MessageDirection.INBOUND,
                LocalDateTime.now().minusMinutes(3));
        when(messageRepository.findRecentByConversation(c.getId(), 1)).thenReturn(List.of(last));

        service.release(companyId, c.getId(), actor);

        verify(eventPublisher).publishAutoAi(org.mockito.ArgumentMatchers.argThat(e ->
                e.conversationId().equals(c.getId()) && e.inboundMessageId().equals(last.getId())
                        && "Quero um orçamento".equals(e.body())));
    }

    @Test
    void release_whenLastMessageIsOursOrOld_shouldNotTriggerTheAi() {
        Conversation c = conversation();
        c.takeover();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.findRecentByConversation(c.getId(), 1)).thenReturn(List.of(
                pending(com.becommerce.crm.communication.omnichannel.domain.MessageDirection.OUTBOUND,
                        LocalDateTime.now())));
        service.release(companyId, c.getId(), actor);

        when(messageRepository.findRecentByConversation(c.getId(), 1)).thenReturn(List.of(
                pending(com.becommerce.crm.communication.omnichannel.domain.MessageDirection.INBOUND,
                        LocalDateTime.now().minusDays(2))));
        service.release(companyId, c.getId(), actor);

        verify(eventPublisher, never()).publishAutoAi(any());
    }

    @Test
    void takeover_whenAuditFails_shouldNotFailOperation() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("audit down")).when(auditor).record(any(), any(), any(), any(), any(), any(), any(), any());

        ConversationResponse response = service.takeover(companyId, c.getId(), actor);

        assertEquals(ConversationMode.HUMAN, response.mode());
        verify(conversationRepository).save(c);
    }

    @Test
    void assign_soParaPessoaAtivaDaEmpresa() {
        Conversation c = conversation();
        UUID bruno = UUID.randomUUID();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(agentRepository.findActive(companyId, bruno)).thenReturn(Optional.of(new AgentOption(bruno, "Bruno")));

        ConversationResponse response = service.assign(companyId, c.getId(), bruno, actor);

        assertEquals(bruno, response.assigneeId());
        assertEquals("Bruno", response.assigneeName());
        assertEquals(ConversationMode.HUMAN, response.mode());
        verify(eventRepository).append(companyId, c.getId(), ConversationEventType.ASSIGNED, actor, "Bruno");
    }

    @Test
    void assign_pessoaDeOutraEmpresaOuInativa_naoMuda() {
        UUID stranger = UUID.randomUUID();
        when(agentRepository.findActive(companyId, stranger)).thenReturn(Optional.empty());

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.assign(companyId, UUID.randomUUID(), stranger, actor));
        verifyNoInteractions(eventRepository);
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void acoes_deixamAConversaNaAbaCerta() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));

        service.accept(companyId, c.getId(), actor);
        ConversationResponse semDono = service.unassign(companyId, c.getId(), actor);
        assertNull(semDono.assigneeId());
        assertEquals(ConversationMode.HUMAN, semDono.mode());

        service.resolve(companyId, c.getId(), null, actor);
        ConversationResponse aguardando = service.setPending(companyId, c.getId(), actor);
        assertEquals(ConversationStatus.OPEN, aguardando.status());
        assertNull(aguardando.assigneeId());
        assertNull(aguardando.snoozedUntil());

        assertEquals(1, service.markUnread(companyId, c.getId(), actor).unreadCount());

        var order = inOrder(eventRepository);
        for (ConversationEventType type : List.of(ConversationEventType.ACCEPTED, ConversationEventType.UNASSIGNED,
                ConversationEventType.RESOLVED, ConversationEventType.SET_PENDING,
                ConversationEventType.MARKED_UNREAD)) {
            order.verify(eventRepository).append(companyId, c.getId(), type, actor, null);
        }
    }

    @Test
    void listEvents_deOutraEmpresa_naoEncontrada() {
        Conversation other = Conversation.create(UUID.randomUUID(), channelId, null, "+5511900000000");
        when(conversationRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class, () -> service.listEvents(companyId, other.getId()));
        verifyNoInteractions(eventRepository);
    }

    @Test
    void resolve_comMotivo_fechaOProtocoloERegistra() {
        Conversation c = conversation();
        CloseReasonResponse reason = new CloseReasonResponse(UUID.randomUUID(), "Venda realizada");
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(closeReasonRepository.findActive(companyId, reason.id())).thenReturn(Optional.of(reason));

        service.resolve(companyId, c.getId(), new ResolveRequest(reason.id(), "  pagou no Pix "), actor);

        verify(ticketService).close(c, reason, "pagou no Pix", actor);
        verify(eventRepository).append(companyId, c.getId(), ConversationEventType.RESOLVED, actor, "Venda realizada");
    }

    @Test
    void resolve_comMotivoDeOutraEmpresa_naoFinaliza() {
        UUID reasonId = UUID.randomUUID();
        when(closeReasonRepository.findActive(companyId, reasonId)).thenReturn(Optional.empty());

        assertThrows(OmnichannelNotFoundException.class, () -> service.resolve(companyId, UUID.randomUUID(),
                new ResolveRequest(reasonId, null), actor));
        verifyNoInteractions(ticketService, conversationRepository);
    }

    @Test
    void send_janelaFechada_recusaSemGravar() {
        Conversation c = conversation();
        Channel channel = channel();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel));
        doThrow(new com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException("fechada"))
                .when(windowPolicy).requireOpen(channel, c.getId());

        assertThrows(com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException.class,
                () -> service.send(companyId, c.getId(), "Bom dia!"));
        verifyNoInteractions(messagePersister, eventPublisher);
    }

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1};

    @Test
    void sendMedia_gravaArquivoEMensagemEEnfileira() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        when(messagePersister.persistPending(any(Message.class), any())).thenAnswer(inv -> {
            Message m = inv.getArgument(0);
            inv.<java.util.function.Consumer<Message>>getArgument(1).accept(m);
            return m;
        });

        MessageResponse response = service.sendMedia(companyId, c.getId(),
                new com.becommerce.crm.communication.omnichannel.application.dto.OutboundFile(PNG, "foto.png", " "), actor);

        assertEquals("🖼️ Imagem", response.body());
        assertEquals("image/png", response.media().mimeType());
        verify(mediaRepository).store(eq(companyId), eq(response.id()),
                argThat(f -> f.caption() == null && "foto.png".equals(f.fileName())), eq(userId));
        verify(eventPublisher).publishSend(any());
    }

    @Test
    void sendMedia_janelaFechada_naoGrava() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        doThrow(new com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException("fechada")).when(windowPolicy).requireOpen(any(), any());

        assertThrows(com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException.class, () -> service.sendMedia(companyId, c.getId(),
                new com.becommerce.crm.communication.omnichannel.application.dto.OutboundFile(PNG, "foto.png", null), actor));

        verify(messagePersister, never()).persistPending(any(), any());
    }
}
