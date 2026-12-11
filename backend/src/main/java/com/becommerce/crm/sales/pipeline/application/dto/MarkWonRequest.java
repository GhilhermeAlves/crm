package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Motivo e observação são opcionais ao ganhar. */
public record MarkWonRequest(
        UUID reasonId,
        @Size(max = 400, message = "Observação deve ter no máximo 400 caracteres.")
        String note) {
}
