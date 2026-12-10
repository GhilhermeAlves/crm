package com.becommerce.crm.communication.omnichannel.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** {@code values} na ordem dos campos do modelo. */
public record SendTemplateRequest(@NotNull UUID templateId, @Size(max = 50) List<String> values) {
}
