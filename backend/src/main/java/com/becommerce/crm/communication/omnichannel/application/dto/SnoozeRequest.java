package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/** Adiar a conversa até uma data/hora futura. */
public record SnoozeRequest(@NotNull @Future LocalDateTime until) {
}
