package com.becommerce.crm.integration.application;

import java.util.UUID;

/** Uma entrega de aviso na fila: o corpo já pronto, para todas as tentativas mandarem o mesmo. */
public record OutboundDelivery(UUID deliveryId, UUID companyId, UUID webhookId, String eventType, String body) {
}
