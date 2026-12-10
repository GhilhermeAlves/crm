package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReasonRequest(
        @NotBlank(message = "Informe o nome do motivo.")
        @Size(max = 80, message = "O motivo deve ter no máximo 80 caracteres.")
        String name) {
}
