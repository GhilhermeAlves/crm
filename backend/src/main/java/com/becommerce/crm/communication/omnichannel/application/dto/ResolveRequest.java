package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Motivo e observação são opcionais: finalizar sem corpo continua valendo. */
public record ResolveRequest(UUID closeReasonId,
                             @Size(max = 500, message = "A observação pode ter até 500 caracteres.") String note) {

    public static ResolveRequest empty() {
        return new ResolveRequest(null, null);
    }
}
