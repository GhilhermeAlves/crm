package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationEventResponse;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;

import java.util.List;
import java.util.UUID;

public interface ConversationEventRepository {

    /** {@code actor} nulo = o próprio sistema. */
    void append(UUID companyId, UUID conversationId, ConversationEventType type, Actor actor, String detail);

    /** Os mais recentes, do mais antigo para o mais novo. */
    List<ConversationEventResponse> findRecent(UUID companyId, UUID conversationId, int limit);
}
