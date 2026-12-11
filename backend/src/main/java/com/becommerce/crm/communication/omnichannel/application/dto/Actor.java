package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.UUID;

/** Quem fez a ação. O nome é gravado junto, para o registro não depender do cadastro. */
public record Actor(UUID userId, String name) {
}
