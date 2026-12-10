package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository.Profile;
import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PortfolioServiceTest {

    private final ContactProfileRepository profiles = mock(ContactProfileRepository.class);
    private final InboxAgentRepository agents = mock(InboxAgentRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final ConversationEventRepository events = mock(ConversationEventRepository.class);
    private final PortfolioService service = new PortfolioService(profiles, agents, conversations, events);

    private final UUID company = UUID.randomUUID();
    private final UUID contact = UUID.randomUUID();
    private final UUID queue = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private final LocalDateTime at = LocalDateTime.of(2026, 12, 10, 9, 0);
    private final Conversation conversation =
            Conversation.create(company, UUID.randomUUID(), contact, "5511999998888");

    private void profile(UUID queueId, UUID assigneeId) {
        when(profiles.find(company, contact)).thenReturn(Optional.of(new Profile(MessagingConsent.UNKNOWN,
                queueId, "Comercial", assigneeId, "Ana", null)));
    }

    @Test
    void mandaParaOSetorEOResponsavel_semTirarOAssistente() {
        profile(queue, ana);
        when(agents.findActive(company, ana)).thenReturn(Optional.of(new AgentOption(ana, "Ana")));

        service.apply(conversation, at);

        assertEquals(queue, conversation.getQueueId());
        assertEquals(ana, conversation.getAssigneeId());
        assertEquals(ConversationMode.AUTOMATIC, conversation.getMode());
        verify(conversations).save(conversation);
        verify(events).append(company, conversation.getId(), ConversationEventType.SECTOR_CHANGED, null,
                "Comercial", at);
        verify(events).append(company, conversation.getId(), ConversationEventType.ASSIGNED, null, "Ana", at);
    }

    @Test
    void responsavelQueSaiuDaEmpresa_naoRecebe() {
        profile(null, ana);
        when(agents.findActive(company, ana)).thenReturn(Optional.empty());

        service.apply(conversation, at);

        assertNull(conversation.getAssigneeId());
        verifyNoInteractions(conversations, events);
    }

    @Test
    void semCarteiraOuSemCliente_nadaMuda() {
        when(profiles.find(company, contact)).thenReturn(Optional.empty());
        service.apply(conversation, at);
        service.apply(Conversation.create(company, UUID.randomUUID(), null, "5511999998888"), at);
        verifyNoInteractions(conversations, events, agents);
    }
}
