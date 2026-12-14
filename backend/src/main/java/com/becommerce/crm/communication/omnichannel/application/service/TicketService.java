package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.TicketRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Mantém o protocolo de acordo com a conversa: aberta tem exatamente um protocolo
 * aberto, finalizada não tem nenhum. Grupos não geram protocolo. Roda dentro da
 * transação de quem mudou a conversa.
 */
@Service
public class TicketService {

    private static final int HISTORY_LIMIT = 50;

    private final TicketRepository tickets;
    private final ConversationEventRepository events;
    private final SlaService sla;
    private final PortfolioService portfolio;

    public TicketService(TicketRepository tickets, ConversationEventRepository events, SlaService sla,
                         PortfolioService portfolio) {
        this.portfolio = portfolio;
        this.sla = sla;
        this.tickets = tickets;
        this.events = events;
    }

    /** Abre o protocolo se a conversa está aberta e não tem um, e acerta os prazos dele. */
    public void ensureOpen(Conversation conversation, LocalDateTime at) {
        open(conversation, at, false);
    }

    /** O cliente escreveu: se isso abriu um protocolo, ele já nasce na carteira do cliente. */
    public void contactWrote(Conversation conversation, LocalDateTime at) {
        open(conversation, at, true);
    }

    private void open(Conversation conversation, LocalDateTime at, boolean fromContact) {
        if (conversation.isGroup() || conversation.getStatus() != ConversationStatus.OPEN) {
            return;
        }
        tickets.openIfNone(conversation.getCompanyId(), conversation.getId(), at).ifPresent(number -> {
            events.append(conversation.getCompanyId(), conversation.getId(),
                    ConversationEventType.TICKET_OPENED, null, "#" + number, at);
            for (String type : new String[] {"ticket.opened", "conversation.opened"}) {
                com.becommerce.crm.shared.integration.IntegrationEvents.emit(conversation.getCompanyId(), type, com.becommerce.crm.shared.integration.IntegrationEvents.data("conversationId", conversation.getId(),
                        "ticket", number, "phone", conversation.getExternalPhone()),
                        com.becommerce.crm.shared.integration.IntegrationEvent.Scope.channel(conversation.getChannelId(), null));
            }
            if (fromContact) {
                portfolio.apply(conversation, at);
            }
        });
        // Depois da carteira: o prazo é o do setor em que a conversa ficou.
        sla.conversationChanged(conversation, at);
    }

    /** Mensagem que saiu. Só a de uma pessoa conta como resposta: a do assistente e a dos fluxos, não. */
    public void messageSent(Message message, LocalDateTime at) {
        com.becommerce.crm.shared.integration.IntegrationEvents.emit(message.getCompanyId(), "message.sent", com.becommerce.crm.shared.integration.IntegrationEvents.data("conversationId",
                message.getConversationId(), "messageId", message.getId(), "origin", String.valueOf(message.getOrigin()),
                "text", message.getBody()), com.becommerce.crm.shared.integration.IntegrationEvent.Scope.channel(message.getChannelId(), null));
        if (message.getOrigin() == MessageOrigin.AGENT) {
            tickets.markFirstResponse(message.getCompanyId(), message.getConversationId(), at);
        }
    }

    public void close(Conversation conversation, CloseReasonResponse reason, String note, Actor actor) {
        tickets.closeOpen(conversation.getCompanyId(), conversation.getId(), reason, note, actor,
                LocalDateTime.now());
    }

    public List<TicketResponse> history(UUID companyId, UUID conversationId) {
        return tickets.findByConversation(companyId, conversationId, HISTORY_LIMIT);
    }
}
