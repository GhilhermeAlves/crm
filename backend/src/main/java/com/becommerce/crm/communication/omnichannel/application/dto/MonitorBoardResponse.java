package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * Quadro: a fila e as conversas de cada pessoa. {@code truncated} = há mais conversas do que as
 * mostradas.
 */
public record MonitorBoardResponse(List<ConversationResponse> queue, List<AgentColumn> agents, boolean truncated) {

    public record AgentColumn(UUID userId, String name, PresenceState presence,
                              List<ConversationResponse> conversations) {
    }
}
