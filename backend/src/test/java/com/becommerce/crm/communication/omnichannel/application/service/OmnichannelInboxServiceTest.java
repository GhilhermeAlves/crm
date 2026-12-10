package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.analytics.audit.domain.AuditAction;
import com.becommerce.crm.analytics.audit.domain.AuditModule;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxListResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxQueryRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.domain.InboxQueue;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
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
    @Mock WhatsAppProvider whatsAppProvider;
    @Mock OmnichannelMessagePersister messagePersister;
    @Mock TenantAuditRecorder auditor;
    @Mock OmnichannelInboxQueryRepository inboxQuery;
    @Mock OmnichannelQueueRepository queueRepository;
    private final UUID userId = UUID.randomUUID();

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

    private Message outbound() {
        return Message.createOutbound(companyId, UUID.randomUUID(), channelId,
                "espaco-a", "+5511999998888", "Bom dia!", UUID.randomUUID());
    }

    @Test
    void send_shouldPersistPendingThenMarkSent() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        when(whatsAppProvider.send(any(WhatsAppProvider.SendRequest.class)))
                .thenReturn(new WhatsAppProvider.SendResult("wamid-1"));
        Message pending = outbound();
        when(messagePersister.persistPending(any(Message.class))).thenReturn(pending);

        service.send(companyId, c.getId(), "Bom dia!");

        verify(whatsAppProvider).send(any(WhatsAppProvider.SendRequest.class));
        verify(messagePersister).persistPending(any(Message.class));
        verify(messagePersister).markSent(eq(pending.getId()), eq(c.getId()), eq("wamid-1"));
        verify(messagePersister, never()).markFailed(any(), any(), any());
    }

    @Test
    void send_whenProviderFails_shouldPersistFailedInNewTransactionAndThrow() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel()));
        when(whatsAppProvider.send(any(WhatsAppProvider.SendRequest.class)))
                .thenThrow(new OmnichannelProviderException("131026: n invalid"));
        Message pending = outbound();
        when(messagePersister.persistPending(any(Message.class))).thenReturn(pending);

        assertThrows(OmnichannelProviderException.class, () -> service.send(companyId, c.getId(), "oi"));
        verify(messagePersister).persistPending(any(Message.class));
        verify(messagePersister).markFailed(eq(pending.getId()), eq(c.getId()), eq("131026: n invalid"));
        verify(messagePersister, never()).markSent(any(), any(), any());
    }

    @Test
    void send_whenConversationFromOtherCompany_shouldThrowNotFound() {
        Conversation other = Conversation.reconstitute(UUID.randomUUID(), UUID.randomUUID(), channelId, null,
                "+5511999998888", com.becommerce.crm.communication.omnichannel.domain.ConversationStatus.OPEN,
                null, 0, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(conversationRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.send(companyId, other.getId(), "oi"));
        verify(whatsAppProvider, never()).send(any());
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
        when(whatsAppProvider.send(any(WhatsAppProvider.SendRequest.class)))
                .thenReturn(new WhatsAppProvider.SendResult("wamid-1"));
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

        ConversationResponse response = service.accept(companyId, c.getId(), userId);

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

        ConversationResponse response = service.takeover(companyId, c.getId(), userId);

        assertEquals(userId, response.assigneeId());
    }

    @Test
    void release_shouldClearAssignee() {
        Conversation c = conversation();
        c.accept(userId);
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.release(companyId, c.getId());

        assertNull(response.assigneeId());
    }

    @Test
    void resolve_shouldCloseConversation() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.resolve(companyId, c.getId());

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

        ConversationResponse response = service.snooze(companyId, c.getId(), until);

        assertEquals(until, response.snoozedUntil());
        assertTrue(c.isSnoozed());
    }

    @Test
    void resolve_whenConversationFromOtherCompany_shouldThrow() {
        Conversation other = Conversation.reconstitute(UUID.randomUUID(), UUID.randomUUID(), channelId, null,
                "+5511999998888", ConversationStatus.OPEN, null, 0, LocalDateTime.now(), LocalDateTime.now());
        when(conversationRepository.findById(other.getId())).thenReturn(Optional.of(other));

        assertThrows(OmnichannelNotFoundException.class, () -> service.resolve(companyId, other.getId()));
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

        ConversationResponse response = service.moveToQueue(companyId, c.getId(), queueId);

        assertEquals(queueId, c.getQueueId());
        assertEquals("Comercial", response.queueName());
    }

    @Test
    void moveToQueue_whenQueueFromOtherCompany_shouldThrow() {
        UUID queueId = UUID.randomUUID();
        when(queueRepository.findById(companyId, queueId)).thenReturn(Optional.empty());

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.moveToQueue(companyId, UUID.randomUUID(), queueId));
        verify(conversationRepository, never()).save(any());
    }

    @Test
    void moveToQueue_withNull_shouldGoBackToGeral() {
        Conversation c = conversation();
        c.moveToQueue(UUID.randomUUID());
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.moveToQueue(companyId, c.getId(), null);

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

        ConversationResponse response = service.takeover(companyId, c.getId(), userId);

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
                () -> service.takeover(companyId, other.getId(), userId));
        verify(conversationRepository, never()).save(any());
        verify(auditor, never()).record(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void release_shouldRestoreAutomaticMode() {
        Conversation c = conversation();
        c.takeover();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));

        ConversationResponse response = service.release(companyId, c.getId());

        assertEquals(ConversationMode.AUTOMATIC, c.getMode());
        assertEquals(ConversationMode.AUTOMATIC, response.mode());
        verify(conversationRepository).save(c);
        verify(auditor).record(eq(companyId), eq(AuditAction.UPDATE), eq(AuditModule.OMNICHANNEL),
                eq("Conversation"), eq(c.getId().toString()), any(), isNull(), isNull());
    }

    @Test
    void takeover_whenAuditFails_shouldNotFailOperation() {
        Conversation c = conversation();
        when(conversationRepository.findById(c.getId())).thenReturn(Optional.of(c));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("audit down")).when(auditor).record(any(), any(), any(), any(), any(), any(), any(), any());

        ConversationResponse response = service.takeover(companyId, c.getId(), userId);

        assertEquals(ConversationMode.HUMAN, response.mode());
        verify(conversationRepository).save(c);
    }
}