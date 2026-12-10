package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.masterdata.contact.application.port.out.ContactRepository;
import com.becommerce.crm.masterdata.contact.domain.Contact;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;
import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.StartConversationRequest;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelIgnoredContactRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ConversationStartServiceTest {

    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final ContactRepository contacts = mock(ContactRepository.class);
    private final ContactProfileRepository profiles = mock(ContactProfileRepository.class);
    private final OmnichannelIgnoredContactRepository ignored = mock(OmnichannelIgnoredContactRepository.class);
    private final MessageWindowPolicy windowPolicy = mock(MessageWindowPolicy.class);
    private final ChannelTemplateService templates = mock(ChannelTemplateService.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final ConversationEventRepository events = mock(ConversationEventRepository.class);
    private final TicketService tickets = mock(TicketService.class);
    private final OmnichannelInboxUseCase inbox = mock(OmnichannelInboxUseCase.class);
    private final ConversationStartService service = new ConversationStartService(channels, contacts, profiles,
            ignored, windowPolicy, templates, new ConversationOpener(conversations, events, tickets), inbox);

    private final UUID companyId = UUID.randomUUID();
    private final Actor actor = new Actor(UUID.randomUUID(), "Ana");
    private final Channel channel = Channel.create(companyId, ChannelType.WHATSAPP, ChannelProvider.META_CLOUD,
            "Oficial", "123", null, null);

    @BeforeEach
    void setUp() {
        when(channels.findById(channel.getId())).thenReturn(Optional.of(channel));
        when(conversations.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(conversations.findByCompanyAndChannelAndPhone(any(), any(), any())).thenReturn(Optional.empty());
        when(windowPolicy.blocked(any(), anyString())).thenReturn(Optional.empty());
    }

    private StartConversationRequest text(UUID contactId, String phone, String body) {
        return new StartConversationRequest(channel.getId(), contactId, phone, body, null, null);
    }

    @Test
    void usaONumeroPreferidoDaFicha() {
        Contact contact = mock(Contact.class);
        UUID contactId = UUID.randomUUID();
        when(contact.getId()).thenReturn(contactId);
        when(contact.getCompanyId()).thenReturn(companyId);
        when(contacts.findById(contactId)).thenReturn(Optional.of(contact));
        when(profiles.find(companyId, contactId)).thenReturn(Optional.of(new ContactProfileRepository.Profile(
                MessagingConsent.UNKNOWN, null, null, null, null, "(11) 98888-7777")));

        UUID id = service.start(companyId, text(contactId, null, " Olá "), actor);

        verify(conversations, org.mockito.Mockito.atLeastOnce()).save(org.mockito.ArgumentMatchers.argThat(c ->
                c.getExternalPhone().equals("5511988887777") && contactId.equals(c.getContactId())
                        && actor.userId().equals(c.getAssigneeId())));
        verify(events).append(companyId, id, ConversationEventType.STARTED, actor, null);
        verify(inbox).send(companyId, id, "Olá", "Ana");
    }

    @Test
    void reaproveitaAConversaGravadaSemONonoDigito() {
        Conversation existing = Conversation.create(companyId, channel.getId(), null, "551188887777");
        when(conversations.findByCompanyAndChannelAndPhone(companyId, channel.getId(), "551188887777"))
                .thenReturn(Optional.of(existing));
        assertEquals(existing.getId(), service.start(companyId, text(null, "11988887777", "Oi"), actor));
    }

    @Test
    void conversaComOutraPessoa_naoTomaDela() {
        Conversation existing = Conversation.create(companyId, channel.getId(), null, "5511988887777");
        existing.accept(UUID.randomUUID());
        when(conversations.findByCompanyAndChannelAndPhone(any(), any(), eq("5511988887777")))
                .thenReturn(Optional.of(existing));
        assertThrows(OmnichannelConflictException.class,
                () -> service.start(companyId, text(null, "11988887777", "Oi"), actor));
        verifyNoInteractions(inbox);
    }

    @Test
    void canalOficialForaDaJanela_soComModelo() {
        when(windowPolicy.blocked(any(), anyString())).thenReturn(Optional.of("fechada"));
        assertThrows(OmnichannelConflictException.class,
                () -> service.start(companyId, text(null, "11988887777", "Oi"), actor));
        verify(conversations, never()).save(any());

        UUID templateId = UUID.randomUUID();
        UUID id = service.start(companyId, new StartConversationRequest(channel.getId(), null, "11988887777", null,
                templateId, List.of("Ana")), actor);
        verify(templates).send(companyId, id, templateId, List.of("Ana"), actor);
    }

    @Test
    void modeloInvalido_naoDeixaConversaVazia() {
        when(templates.fill(any(), any(), any(), any())).thenThrow(new OmnichannelValidationException("campos"));
        assertThrows(OmnichannelValidationException.class, () -> service.start(companyId,
                new StartConversationRequest(channel.getId(), null, "11988887777", null, UUID.randomUUID(), null),
                actor));
        verify(conversations, never()).save(any());
    }

    @Test
    void numeroInvalidoOuIgnorado_recusa() {
        assertThrows(OmnichannelValidationException.class,
                () -> service.start(companyId, text(null, "123", "Oi"), actor));
        assertThrows(OmnichannelValidationException.class,
                () -> service.start(companyId, text(null, null, "Oi"), actor));
        when(ignored.existsByCompanyAndPhone(companyId, "551188887777")).thenReturn(true);
        assertThrows(OmnichannelConflictException.class,
                () -> service.start(companyId, text(null, "11988887777", "Oi"), actor));
    }
}
