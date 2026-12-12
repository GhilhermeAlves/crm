package com.becommerce.crm.communication.omnichannel.application.port.output;

import java.util.UUID;

/** Conversas que cada atendente fixou no topo da própria lista. */
public interface ConversationPinRepository {

    void pin(UUID companyId, UUID userId, UUID conversationId);

    void unpin(UUID companyId, UUID userId, UUID conversationId);
}
