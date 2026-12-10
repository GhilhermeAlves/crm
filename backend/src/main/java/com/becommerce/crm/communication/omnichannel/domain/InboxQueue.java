package com.becommerce.crm.communication.omnichannel.domain;

import java.time.LocalDateTime;
import java.util.UUID;

/** Fila (setor) de atendimento do Inbox, por empresa. */
public record InboxQueue(UUID id, UUID companyId, String name, LocalDateTime createdAt) {
}
