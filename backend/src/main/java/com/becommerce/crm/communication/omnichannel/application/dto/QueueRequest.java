package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Criar ou renomear uma fila. */
public record QueueRequest(@NotBlank @Size(max = 80) String name) {
}
