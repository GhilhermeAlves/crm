package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Fluxo rodando na conversa: em que passo está e quando sai o próximo. */
public record FlowRunResponse(UUID id, String flowName, int step, int totalSteps, LocalDateTime nextRunAt,
                              String startedByName) {
}
