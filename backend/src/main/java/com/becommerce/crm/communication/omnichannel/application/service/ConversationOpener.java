package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.IgnoredContact;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Abre a conversa iniciada pela equipe. Transação própria: a mensagem só entra na fila depois dela. */
@Service
public class ConversationOpener {

    private final OmnichannelConversationRepository conversations;
    private final ConversationEventRepository events;
    private final TicketService tickets;

    public ConversationOpener(OmnichannelConversationRepository conversations, ConversationEventRepository events,
                              TicketService tickets) {
        this.conversations = conversations;
        this.events = events;
        this.tickets = tickets;
    }

    /** Reaproveita a conversa do número, com ou sem o nono dígito, e a coloca com quem iniciou. */
    @Transactional
    public UUID open(Channel channel, UUID contactId, String phone, Actor actor) {
        UUID companyId = channel.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            Conversation conversation = find(channel, phone).orElseGet(() -> conversations.save(
                    Conversation.create(companyId, channel.getId(), contactId, phone)));
            boolean withSomeoneElse = conversation.getStatus() == ConversationStatus.OPEN
                    && conversation.getAssigneeId() != null
                    && !Objects.equals(conversation.getAssigneeId(), actor.userId());
            if (withSomeoneElse) {
                throw new OmnichannelConflictException("Este cliente já está em atendimento com outra pessoa. "
                        + "Abra a conversa dele na caixa para transferir.");
            }
            conversation.accept(actor.userId());
            conversations.save(conversation);
            tickets.ensureOpen(conversation, LocalDateTime.now());
            events.append(companyId, conversation.getId(), ConversationEventType.STARTED, actor, null);
            return conversation.getId();
        } finally {
            TenantContext.clear();
        }
    }

    private Optional<Conversation> find(Channel channel, String phone) {
        return IgnoredContact.phoneVariants(phone).stream()
                .map(p -> conversations.findByCompanyAndChannelAndPhone(channel.getCompanyId(), channel.getId(), p))
                .flatMap(Optional::stream).findFirst();
    }
}
