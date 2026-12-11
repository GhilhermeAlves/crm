package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Um ciclo de atendimento; {@code closedAt} nulo = em andamento. Níveis: 0 no prazo, 1 atenção, 2 crítico. */
public record TicketResponse(UUID id, long number, LocalDateTime openedAt, LocalDateTime closedAt,
                             String closeReason, String closeNote, String closedByName,
                             LocalDateTime firstRespondedAt, int firstLevel, int resolutionLevel) {
}
