package com.becommerce.crm.masterdata.contact.profile.application.dto;

import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** Substitui a ficha inteira: campo nulo limpa o valor. */
public record ContactProfileRequest(
        @NotNull(message = "Informe a autorização de mensagens.") MessagingConsent consent,
        UUID defaultQueueId,
        UUID defaultAssigneeId,
        @Size(max = 30, message = "Número muito longo.") String preferredPhone) {
}
