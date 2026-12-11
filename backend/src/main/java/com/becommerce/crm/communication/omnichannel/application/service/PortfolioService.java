package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository.Profile;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Carteira do cliente: no protocolo que ele abre, a conversa já vai para o setor e o responsável
 * dele. O assistente continua atendendo; ao passar para uma pessoa, a conversa cai com o responsável.
 */
@Service
public class PortfolioService {

    private final ContactProfileRepository profiles;
    private final InboxAgentRepository agents;
    private final OmnichannelConversationRepository conversations;
    private final ConversationEventRepository events;

    public PortfolioService(ContactProfileRepository profiles, InboxAgentRepository agents,
                            OmnichannelConversationRepository conversations, ConversationEventRepository events) {
        this.profiles = profiles;
        this.agents = agents;
        this.conversations = conversations;
        this.events = events;
    }

    public void apply(Conversation conversation, LocalDateTime at) {
        if (conversation.getContactId() == null) {
            return;
        }
        UUID companyId = conversation.getCompanyId();
        Profile profile = profiles.find(companyId, conversation.getContactId()).orElse(Profile.EMPTY);
        boolean sector = profile.queueId() != null && !profile.queueId().equals(conversation.getQueueId());
        // Quem saiu da empresa não recebe conversa.
        AgentOption owner = profile.assigneeId() == null
                || profile.assigneeId().equals(conversation.getAssigneeId()) ? null
                : agents.findActive(companyId, profile.assigneeId()).orElse(null);
        if (!sector && owner == null) {
            return;
        }
        if (sector) {
            conversation.moveToQueue(profile.queueId());
        }
        if (owner != null) {
            conversation.assignTo(owner.id());
        }
        conversations.save(conversation);
        if (sector) {
            events.append(companyId, conversation.getId(), ConversationEventType.SECTOR_CHANGED, null,
                    profile.queueName(), at);
        }
        if (owner != null) {
            events.append(companyId, conversation.getId(), ConversationEventType.ASSIGNED, null, owner.name(), at);
        }
    }
}
