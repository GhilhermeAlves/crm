package com.becommerce.crm.communication.omnichannel.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Status da mensagem, refletindo o ciclo de vida do provedor.
 * Só os estados necessários (FASE 8/10 do Sprint 16).
 */
public enum MessageStatus {
    /** Mensagem criada no CRM, ainda não confirmada pelo provedor. */
    PENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED;

    /**
     * De quais status o provedor pode trazer a mensagem para este. Os avisos chegam
     * fora de ordem: "entregue" atrasado não sobrescreve "lida", e uma falha não
     * desfaz uma entrega já confirmada.
     */
    public Set<MessageStatus> allowedFrom() {
        return switch (this) {
            case PENDING -> EnumSet.noneOf(MessageStatus.class);
            case SENT -> EnumSet.of(PENDING);
            case DELIVERED -> EnumSet.of(PENDING, SENT, FAILED);
            case READ -> EnumSet.of(PENDING, SENT, DELIVERED, FAILED);
            case FAILED -> EnumSet.of(PENDING, SENT);
        };
    }
}
