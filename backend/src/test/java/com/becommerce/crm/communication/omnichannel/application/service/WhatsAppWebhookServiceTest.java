package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.identity.application.port.output.EventPublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelCompanyResolver;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelIgnoredContactRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelInboxNotifier;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppWebhookParser;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.automation.workflow.domain.event.WorkflowTriggerEvent;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WhatsAppWebhookServiceTest {

    // Métodos default (splitEvents) executam a implementação real.
    private final WhatsAppWebhookParser parser =
            mock(WhatsAppWebhookParser.class, org.mockito.Mockito.CALLS_REAL_METHODS);
    private final OmnichannelCompanyResolver companyResolver = mock(OmnichannelCompanyResolver.class);
    private final OmnichannelChannelRepository channelRepository = mock(OmnichannelChannelRepository.class);
    private final OmnichannelConversationRepository conversationRepository = mock(OmnichannelConversationRepository.class);
    private final OmnichannelMessageRepository messageRepository = mock(OmnichannelMessageRepository.class);
    private final ContactRepository contactRepository = mock(ContactRepository.class);
    private final EventPublisher eventPublisher = mock(EventPublisher.class);
    private final WhatsAppEventPublisher whatsAppEventPublisher = mock(WhatsAppEventPublisher.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final OmnichannelInboxNotifier inboxNotifier = mock(OmnichannelInboxNotifier.class);
    private final OmnichannelIgnoredContactRepository ignoredContacts = mock(OmnichannelIgnoredContactRepository.class);

    private final TicketService ticketService = mock(TicketService.class);
    private final com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository mediaRepository =
            org.mockito.Mockito.mock(com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.class);
    private final WhatsAppWebhookService service =
            new WhatsAppWebhookService(parser, companyResolver, channelRepository, conversationRepository,
                    messageRepository, contactRepository, eventPublisher, whatsAppEventPublisher, jdbcTemplate, inboxNotifier, ignoredContacts,
                    ticketService, mediaRepository, 12);

    private final UUID companyId = UUID.randomUUID();
    private final UUID channelId = UUID.randomUUID();

    private Channel channel() {
        return Channel.reconstitute(channelId, companyId, ChannelType.WHATSAPP, ChannelProvider.FAKE,
                "Comercial", ChannelStatus.ACTIVE, "espaco-a", null, null,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
    }

    private Map<String, Object> inboundPayload() {
        return Map.of("event", "messages.upsert");
    }

    @Test
    void handleEvent_inbound_shouldPersistMessageAndPublishEvent() {
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(true);
        when(parser.parseInboundMessage(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.InboundMessageData(
                        "wamid-1", "+5511999998888", "espaco-a", "Oi")));
        when(messageRepository.findByExternalMessageId("wamid-1")).thenReturn(Optional.empty());
        when(channelRepository.findByCompanyAndExternalId(companyId, "espaco-a"))
                .thenReturn(Optional.of(channel()));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(contactRepository.findByCompanyIdAndPhone(any(), any())).thenReturn(Optional.empty());
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.saveByExternalId(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleEvent(inboundPayload());

        verify(messageRepository).saveByExternalId(any(Message.class));
        verify(conversationRepository, times(2)).save(any(Conversation.class));
        verify(eventPublisher).publish(any(WorkflowTriggerEvent.class));
        verify(whatsAppEventPublisher).publishInbound(any());
        verify(inboxNotifier).notifyNewInbound(eq(companyId), any(), any(), eq("+5511999998888"), eq("Oi"));
    }

    private void stubChannelAndMessage(WhatsAppWebhookParser.InboundMessageData data) {
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(true);
        when(parser.parseInboundMessage(any())).thenReturn(Optional.of(data));
        when(messageRepository.findByExternalMessageId(data.externalMessageId())).thenReturn(Optional.empty());
        when(channelRepository.findByCompanyAndExternalId(companyId, "espaco-a"))
                .thenReturn(Optional.of(channel()));
    }

    private Conversation existingConversation() {
        return Conversation.reconstitute(UUID.randomUUID(), companyId, channelId, null, "5511999998888",
                com.becommerce.crm.communication.omnichannel.domain.ConversationStatus.OPEN,
                java.time.LocalDateTime.now(), 0, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
    }

    private WhatsAppWebhookParser.InboundMessageData groupMessage() {
        return new WhatsAppWebhookParser.InboundMessageData("wamid-g", "120363000000@g.us", "espaco-a",
                "oi grupo", "Joana", false,
                com.becommerce.crm.communication.omnichannel.domain.MessageType.TEXT, true);
    }

    @Test
    void handleEvent_grupoComCanalIgnorandoGrupos_naoGravaNada() {
        stubChannelAndMessage(groupMessage());

        service.handleEvent(inboundPayload());

        verify(conversationRepository, never()).save(any());
        verify(messageRepository, never()).saveByExternalId(any());
    }

    @Test
    void handleEvent_grupoPermitido_gravaMasNuncaAcionaIaNemFluxo() {
        stubChannelAndMessage(groupMessage());
        Channel channel = channel();
        channel.setIgnoreGroups(false);
        when(channelRepository.findByCompanyAndExternalId(companyId, "espaco-a")).thenReturn(Optional.of(channel));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any())).thenReturn(Optional.empty());
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.saveByExternalId(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleEvent(inboundPayload());

        org.mockito.ArgumentCaptor<Message> saved = org.mockito.ArgumentCaptor.forClass(Message.class);
        verify(messageRepository).saveByExternalId(saved.capture());
        org.junit.jupiter.api.Assertions.assertEquals("Joana", saved.getValue().getSenderName());
        verify(eventPublisher, never()).publish(any(WorkflowTriggerEvent.class));
        verify(whatsAppEventPublisher, never()).publishInbound(any());
    }

    @Test
    void handleEvent_contatoIgnorado_naoGravaNada() {
        stubChannelAndMessage(new WhatsAppWebhookParser.InboundMessageData(
                "wamid-ign", "5511999998888", "espaco-a", "oi mãe"));
        when(ignoredContacts.existsByCompanyAndPhone(companyId, "5511999998888")).thenReturn(true);

        service.handleEvent(inboundPayload());

        verify(conversationRepository, never()).save(any());
        verify(messageRepository, never()).saveByExternalId(any());
        verify(whatsAppEventPublisher, never()).publishInbound(any());
    }

    @Test
    void handleEvent_contatoIgnoradoCadastradoComNoveMasChegaSem_ignora() {
        stubChannelAndMessage(new WhatsAppWebhookParser.InboundMessageData(
                "wamid-9", "553491546422", "espaco-a", "oi"));
        when(ignoredContacts.existsByCompanyAndPhone(companyId, "553491546422")).thenReturn(false);
        when(ignoredContacts.existsByCompanyAndPhone(companyId, "5534991546422")).thenReturn(true);

        service.handleEvent(inboundPayload());

        verify(messageRepository, never()).saveByExternalId(any());
        verify(whatsAppEventPublisher, never()).publishInbound(any());
    }

    @Test
    void handleEvent_donoRespondePeloCelular_registraEPausaIa() {
        stubChannelAndMessage(new WhatsAppWebhookParser.InboundMessageData(
                "wamid-own", "5511999998888", "espaco-a", "Oi, aqui é a Raquel!", null, true));
        Conversation conversation = existingConversation();
        when(conversationRepository.findByCompanyAndChannelAndPhone(companyId, channelId, "5511999998888"))
                .thenReturn(Optional.of(conversation));
        when(messageRepository.existsOutboundWithBodyAfter(any(), any(), any())).thenReturn(false);

        service.handleEvent(inboundPayload());

        verify(messageRepository).saveByExternalId(argThat(m ->
                m.getDirection() == com.becommerce.crm.communication.omnichannel.domain.MessageDirection.OUTBOUND
                        && m.getStatus() == MessageStatus.SENT
                        && "wamid-own".equals(m.getExternalMessageId())));
        verify(conversationRepository).save(conversation);
        assertTrue(conversation.isInHumanMode());
        assertTrue(conversation.getHumanUntil().isAfter(java.time.LocalDateTime.now().plusHours(11)));
        verify(whatsAppEventPublisher, never()).publishInbound(any());
    }

    @Test
    void handleEvent_ecoDeEnvioDoCrm_naoPausa() {
        stubChannelAndMessage(new WhatsAppWebhookParser.InboundMessageData(
                "wamid-echo", "5511999998888", "espaco-a", "Resposta da IA", null, true));
        Conversation conversation = existingConversation();
        when(conversationRepository.findByCompanyAndChannelAndPhone(companyId, channelId, "5511999998888"))
                .thenReturn(Optional.of(conversation));
        when(messageRepository.existsOutboundWithBodyAfter(eq(conversation.getId()), eq("Resposta da IA"), any()))
                .thenReturn(true);

        service.handleEvent(inboundPayload());

        verify(messageRepository, never()).saveByExternalId(any());
        assertFalse(conversation.isInHumanMode());
    }

    @Test
    void handleEvent_mensagemPropriaParaConversaForaDoCrm_ignorada() {
        stubChannelAndMessage(new WhatsAppWebhookParser.InboundMessageData(
                "wamid-pessoal", "5511888887777", "espaco-a", "bom dia", null, true));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any())).thenReturn(Optional.empty());

        service.handleEvent(inboundPayload());

        verify(conversationRepository, never()).save(any());
        verify(messageRepository, never()).saveByExternalId(any());
    }

    @Test
    void handleEvent_inbound_conversaComNaoLidas_naoNotificaDeNovo() {
        Conversation existing = Conversation.reconstitute(UUID.randomUUID(), companyId, channelId, null,
                "+5511999998888", com.becommerce.crm.communication.omnichannel.domain.ConversationStatus.OPEN,
                java.time.LocalDateTime.now(), 2, java.time.LocalDateTime.now(), java.time.LocalDateTime.now());
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(true);
        when(parser.parseInboundMessage(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.InboundMessageData(
                        "wamid-3", "+5511999998888", "espaco-a", "mais uma")));
        when(messageRepository.findByExternalMessageId("wamid-3")).thenReturn(Optional.empty());
        when(channelRepository.findByCompanyAndExternalId(companyId, "espaco-a"))
                .thenReturn(Optional.of(channel()));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any()))
                .thenReturn(Optional.of(existing));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.saveByExternalId(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleEvent(inboundPayload());

        verify(messageRepository).saveByExternalId(any(Message.class));
        verify(inboxNotifier, never()).notifyNewInbound(any(), any(), any(), any(), any());
    }

    @Test
    void handleEvent_inbound_falhaNaNotificacao_naoInterrompeWebhook() {
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(true);
        when(parser.parseInboundMessage(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.InboundMessageData(
                        "wamid-4", "+5511999998888", "espaco-a", "Oi")));
        when(messageRepository.findByExternalMessageId("wamid-4")).thenReturn(Optional.empty());
        when(channelRepository.findByCompanyAndExternalId(companyId, "espaco-a"))
                .thenReturn(Optional.of(channel()));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(contactRepository.findByCompanyIdAndPhone(any(), any())).thenReturn(Optional.empty());
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.saveByExternalId(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new IllegalStateException("db down")).when(inboxNotifier)
                .notifyNewInbound(any(), any(), any(), any(), any());

        service.handleEvent(inboundPayload());

        verify(whatsAppEventPublisher).publishInbound(any());
    }

    @Test
    void handleEvent_inbound_duplicate_shouldSkipPersistenceAndPublish() {
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(true);
        when(parser.parseInboundMessage(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.InboundMessageData(
                        "wamid-dup", "+5511999998888", "espaco-a", "Oi")));
        Message existing = Message.createInbound(companyId, UUID.randomUUID(), channelId,
                "+5511999998888", "espaco-a", "Oi", "wamid-dup");
        when(messageRepository.findByExternalMessageId("wamid-dup")).thenReturn(Optional.of(existing));

        service.handleEvent(inboundPayload());

        verify(messageRepository, never()).saveByExternalId(any());
        verify(eventPublisher, never()).publish(any());
    }

    private void stubStatus(MessageStatus status, boolean changed) {
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(false);
        when(parser.isStatusUpdate(any())).thenReturn(true);
        when(parser.parseStatusUpdate(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.StatusData("wamid-1", status, "131047")));
        when(messageRepository.updateStatusByExternalId(any(), any(), any(), any())).thenReturn(changed);
    }

    @Test
    void handleEvent_falhaDepoisDeAceita_voltaAEsperaDaConversa() {
        stubStatus(MessageStatus.FAILED, true);

        service.handleEvent(inboundPayload());

        verify(conversationRepository).restoreWaitingAfterFailure(companyId, "wamid-1");
    }

    @Test
    void handleEvent_falhaIgnoradaOuOutroStatus_naoMexeNaConversa() {
        stubStatus(MessageStatus.FAILED, false);
        service.handleEvent(inboundPayload());
        stubStatus(MessageStatus.READ, true);
        service.handleEvent(inboundPayload());

        verify(conversationRepository, never()).restoreWaitingAfterFailure(any(), any());
    }

    @Test
    void handleEvent_status_shouldUpdateStatus() {
        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(false);
        when(parser.isStatusUpdate(any())).thenReturn(true);
        when(parser.parseStatusUpdate(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.StatusData("wamid-1", MessageStatus.DELIVERED, null)));

        service.handleEvent(inboundPayload());

        verify(messageRepository).updateStatusByExternalId(companyId, "wamid-1", MessageStatus.DELIVERED, null);
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void handleEvent_inbound_contactFound_shouldLinkContactId() {
        Contact contact = Contact.reconstitute(UUID.randomUUID(), companyId, "Joao", "Silva", "j@x.com",
                "+5511999998888", null, null,
                null, null, null, null, null, null, null,
                java.time.LocalDateTime.now(), java.time.LocalDateTime.now(), null);

        when(parser.providerChannelReference(any())).thenReturn("espaco-a");
        when(companyResolver.resolveCompanyByChannelReference("espaco-a")).thenReturn(Optional.of(companyId));
        when(parser.isInboundMessage(any())).thenReturn(true);
        when(parser.parseInboundMessage(any()))
                .thenReturn(Optional.of(new WhatsAppWebhookParser.InboundMessageData(
                        "wamid-2", "+5511999998888", "espaco-a", "oi")));
        when(messageRepository.findByExternalMessageId("wamid-2")).thenReturn(Optional.empty());
        when(channelRepository.findByCompanyAndExternalId(companyId, "espaco-a"))
                .thenReturn(Optional.of(channel()));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(contactRepository.findByCompanyIdAndPhone(companyId, "+5511999998888"))
                .thenReturn(Optional.of(contact));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messageRepository.saveByExternalId(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleEvent(inboundPayload());

        verify(eventPublisher).publish(argThat(e ->
                e instanceof WorkflowTriggerEvent wt && contact.getId().equals(wt.contactId())));
    }

    private WhatsAppWebhookParser.InboundMessageData photo(boolean fromMe, boolean group) {
        return new WhatsAppWebhookParser.InboundMessageData("wamid-f", group ? "1203@g.us" : "5511999998888",
                "espaco-a", "[image]", "Joana", fromMe,
                com.becommerce.crm.communication.omnichannel.domain.MessageType.IMAGE, group,
                new WhatsAppWebhookParser.MediaRef("media-1", "image/jpeg", null, 10L));
    }

    @Test
    void handleEvent_mensagemComArquivo_anotaOArquivo() {
        WhatsAppWebhookParser.InboundMessageData data = photo(false, false);
        stubChannelAndMessage(data);
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any()))
                .thenReturn(Optional.of(existingConversation()));
        when(messageRepository.saveByExternalId(any(Message.class))).thenAnswer(inv -> inv.getArgument(0));

        service.handleEvent(inboundPayload());

        verify(mediaRepository).register(eq(companyId), any(), eq(data.media()));
    }

    @Test
    void handleEvent_ecoDeArquivoEnviadoPeloCrm_naoViraRespostaPeloCelular() {
        stubChannelAndMessage(photo(true, false));
        when(conversationRepository.findByCompanyAndChannelAndPhone(any(), any(), any()))
                .thenReturn(Optional.of(existingConversation()));
        when(mediaRepository.existsOutboundAfter(eq(companyId), any(), any())).thenReturn(true);

        service.handleEvent(inboundPayload());

        verify(messageRepository, never()).saveByExternalId(any());
    }
}
