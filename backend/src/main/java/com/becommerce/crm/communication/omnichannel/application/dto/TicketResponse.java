package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Um ciclo de atendimento; {@code closedAt} nulo = em andamento. */
public record TicketResponse(UUID id, long number, LocalDateTime openedAt, LocalDateTime closedAt,
                             String closeReason, String closeNote, String closedByName) {
}
