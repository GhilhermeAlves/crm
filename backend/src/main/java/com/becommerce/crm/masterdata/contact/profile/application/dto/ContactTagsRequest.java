package com.becommerce.crm.masterdata.contact.profile.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Todas as etiquetas do cliente. Nome novo cria a etiqueta. */
public record ContactTagsRequest(
        @NotNull(message = "Informe as etiquetas.")
        @Size(max = 20, message = "Use no máximo 20 etiquetas por cliente.")
        List<@NotBlank(message = "Etiqueta sem nome.")
             @Size(max = 40, message = "A etiqueta deve ter no máximo 40 caracteres.") String> names) {
}
