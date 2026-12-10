package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Pessoas ativas da empresa que podem ser responsáveis por uma conversa. */
public interface InboxAgentRepository {

    List<AgentOption> findActive(UUID companyId);

    Optional<AgentOption> findActive(UUID companyId, UUID userId);
}
