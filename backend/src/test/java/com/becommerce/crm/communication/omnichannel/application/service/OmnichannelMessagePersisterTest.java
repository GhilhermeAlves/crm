package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OmnichannelMessagePersisterTest {

    private final OmnichannelMessageRepository messages = mock(OmnichannelMessageRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelMessagePersister persister = new OmnichannelMessagePersister(messages, conversations,
            mock(TicketService.class));

    private final UUID companyId = UUID.randomUUID();
    private final Conversation conversation =
            Conversation.create(companyId, UUID.randomUUID(), null, "+5511999998888");
    private final Message message = Message.createOutbound(companyId, conversation.getId(),
            conversation.getChannelId(), "espaco-a", "+5511999998888", "Olá", UUID.randomUUID());

    private void waitingConversation() {
        conversation.touch(LocalDateTime.now().minusMinutes(10), true);
        when(messages.findById(message.getId())).thenReturn(Optional.of(message));
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
    }

    @Test
    void falha_naoContaComoResposta() {
        waitingConversation();

        persister.markFailed(message.getId(), conversation.getId(), "Evolution HTTP 500");

        assertEquals(MessageStatus.FAILED, message.getStatus());
        assertNotNull(conversation.getWaitingSince());
        assertNull(conversation.getFirstResponseAt());
    }

    @Test
    void envioConfirmado_contaComoResposta_eLimpaErroAnterior() {
        waitingConversation();
        message.markStatus(MessageStatus.FAILED, "Evolution HTTP 500");

        persister.markSent(message.getId(), conversation.getId(), "wamid-1");

        assertEquals(MessageStatus.SENT, message.getStatus());
        assertNull(message.getProviderError());
        assertNull(conversation.getWaitingSince());
        assertNotNull(conversation.getFirstResponseAt());
    }

    @Test
    void proximaDaEquipe_soSaiSeConseguirReservar() {
        when(messages.findFirstPendingFromTeam(eq(companyId), eq(conversation.getId()), any()))
                .thenReturn(Optional.of(message));
        when(messages.claimForSend(eq(companyId), eq(message.getId()), any())).thenReturn(true, false);

        assertEquals(message, persister.claimNextFromTeam(companyId, conversation.getId()).orElseThrow());
        assertTrue(persister.claimNextFromTeam(companyId, conversation.getId()).isEmpty());
    }

    @Test
    void proximaDaEquipe_ignoraMensagensAntigas() {
        persister.claimNextFromTeam(companyId, conversation.getId());

        LocalDateTime limit = LocalDateTime.now().minus(OmnichannelMessagePersister.AUTO_SEND_WINDOW);
        verify(messages).findFirstPendingFromTeam(eq(companyId), eq(conversation.getId()),
                org.mockito.ArgumentMatchers.argThat(after -> !after.isAfter(limit)
                        && after.isAfter(limit.minusMinutes(1))));
    }
}
