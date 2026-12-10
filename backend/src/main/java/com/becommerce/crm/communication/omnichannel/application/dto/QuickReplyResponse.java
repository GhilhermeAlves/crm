package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.UUID;

/** {@code shortcut} sem a barra: "endereco" é usado como "/endereco". */
public record QuickReplyResponse(UUID id, String shortcut, String body) {
}
