package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.List;
import java.util.UUID;

/** Modelo que pode ser enviado agora pelo canal. */
public record ApprovedTemplate(UUID id, String name, String language, String category, String body,
                               List<String> variables) {
}
