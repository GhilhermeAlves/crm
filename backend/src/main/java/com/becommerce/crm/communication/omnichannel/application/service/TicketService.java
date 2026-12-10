package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.TicketRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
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

    public TicketService(TicketRepository tickets, ConversationEventRepository events) {
        this.tickets = tickets;
        this.events = events;
    }

    /** Abre o protocolo se a conversa está aberta e não tem um. */
    public void ensureOpen(Conversation conversation, LocalDateTime at) {
        if (conversation.isGroup() || conversation.getStatus() != ConversationStatus.OPEN) {
            return;
        }
        tickets.openIfNone(conversation.getCompanyId(), conversation.getId(), at).ifPresent(number ->
                events.append(conversation.getCompanyId(), conversation.getId(),
                        ConversationEventType.TICKET_OPENED, null, "#" + number, at));
    }

    public void close(Conversation conversation, CloseReasonResponse reason, String note, Actor actor) {
        tickets.closeOpen(conversation.getCompanyId(), conversation.getId(), reason, note, actor,
                LocalDateTime.now());
    }

    public List<TicketResponse> history(UUID companyId, UUID conversationId) {
        return tickets.findByConversation(companyId, conversationId, HISTORY_LIMIT);
    }
}
