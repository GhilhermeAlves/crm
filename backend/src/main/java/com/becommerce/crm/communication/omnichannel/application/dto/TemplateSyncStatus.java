package com.becommerce.crm.communication.omnichannel.application.dto;

import java.time.LocalDateTime;

/** Situação da lista de modelos do canal. {@code state} nulo = nunca atualizada. */
public record TemplateSyncStatus(String state, LocalDateTime finishedAt, String error) {
    public static final TemplateSyncStatus NEVER = new TemplateSyncStatus(null, null, null);
}
