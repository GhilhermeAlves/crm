package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AgentProfile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Perfis de agente da empresa e o vínculo deles com números e conversas (V202). */
public interface AgentProfileRepository {

    List<AgentProfile> findAll(UUID companyId);

    Optional<AgentProfile> findById(UUID companyId, UUID id);

    Optional<AgentProfile> findDefault(UUID companyId);

    AgentProfile save(AgentProfile profile);

    void delete(UUID companyId, UUID id);

    /** True se o agente escreve os e-mails de alguma campanha (a exclusão quebraria o canal). */
    boolean usedByEmailCampaign(UUID companyId, UUID id);

    /** Números de WhatsApp da empresa com o agente vinculado. */
    List<ChannelLink> findChannels(UUID companyId);

    void linkChannel(UUID companyId, UUID channelId, UUID agentProfileId);

    Optional<UUID> findChannelProfileId(UUID companyId, UUID channelId);

    Optional<UUID> findConversationProfileId(UUID companyId, UUID conversationId);

    void setConversationProfile(UUID companyId, UUID conversationId, UUID agentProfileId);

    /** Conversas com resposta da IA nos últimos {@code days} dias. */
    long countAiConversations(UUID companyId, int days);

    record ChannelLink(UUID channelId, String name, String externalId, String status, String type,
                       UUID agentProfileId) {
    }
}
