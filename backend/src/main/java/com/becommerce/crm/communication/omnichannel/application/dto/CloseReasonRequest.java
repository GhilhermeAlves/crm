package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CloseReasonRequest(
        @NotBlank(message = "Informe o nome do motivo.")
        @Size(max = 80, message = "O nome pode ter até 80 caracteres.") String name) {
}
