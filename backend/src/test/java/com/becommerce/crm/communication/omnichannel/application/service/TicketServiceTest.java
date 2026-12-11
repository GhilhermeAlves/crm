package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.TicketRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.OptionalLong;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TicketServiceTest {

    private final TicketRepository tickets = mock(TicketRepository.class);
    private final ConversationEventRepository events = mock(ConversationEventRepository.class);
    private final SlaService sla = mock(SlaService.class);
    private final PortfolioService portfolio = mock(PortfolioService.class);
    private final TicketService service = new TicketService(tickets, events, sla, portfolio);

    private final UUID companyId = UUID.randomUUID();
    private final LocalDateTime at = LocalDateTime.of(2026, 12, 10, 9, 0);
    private final Conversation conversation =
            Conversation.create(companyId, UUID.randomUUID(), null, "+5511999998888");

    @Test
    void conversaAberta_abreProtocoloERegistraONumero() {
        when(tickets.openIfNone(companyId, conversation.getId(), at)).thenReturn(OptionalLong.of(12));

        service.ensureOpen(conversation, at);

        verify(events).append(companyId, conversation.getId(), ConversationEventType.TICKET_OPENED, null, "#12", at);
    }

    @Test
    void comProtocoloAberto_naoRegistraOutro() {
        when(tickets.openIfNone(companyId, conversation.getId(), at)).thenReturn(OptionalLong.empty());

        service.ensureOpen(conversation, at);

        verifyNoInteractions(events);
    }

    @Test
    void carteira_soQuandoAMensagemDoClienteAbreOProtocolo() {
        when(tickets.openIfNone(companyId, conversation.getId(), at))
                .thenReturn(OptionalLong.of(12), OptionalLong.empty(), OptionalLong.of(13));

        service.contactWrote(conversation, at);
        // Já aberto: a conversa continua com quem estiver atendendo.
        service.contactWrote(conversation, at);
        // Aberto por uma pessoa da equipe: vale a escolha dela.
        service.ensureOpen(conversation, at);

        var order = org.mockito.Mockito.inOrder(portfolio, sla);
        order.verify(portfolio).apply(conversation, at);
        order.verify(sla, org.mockito.Mockito.times(3)).conversationChanged(conversation, at);
        verify(portfolio, org.mockito.Mockito.times(1)).apply(conversation, at);
    }

    @Test
    void grupoEConversaFinalizada_naoAbremProtocolo() {
        service.ensureOpen(Conversation.createGroup(companyId, UUID.randomUUID(), "1@g.us"), at);
        conversation.resolve();
        service.ensureOpen(conversation, at);

        verifyNoInteractions(tickets, events, sla);
    }

    @Test
    void soRespostaDePessoa_contaComoPrimeiraResposta() {
        Message message = Message.createOutbound(companyId, conversation.getId(), UUID.randomUUID(), "a", "b", "oi",
                UUID.randomUUID());
        for (MessageOrigin origin : new MessageOrigin[] {MessageOrigin.AI, MessageOrigin.FLOW, MessageOrigin.SYSTEM}) {
            message.markOrigin(origin, null);
            service.messageSent(message, at);
        }
        verifyNoInteractions(tickets);

        message.markOrigin(MessageOrigin.AGENT, "Ana");
        service.messageSent(message, at);
        verify(tickets).markFirstResponse(companyId, conversation.getId(), at);
    }
}
