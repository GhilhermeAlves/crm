package com.becommerce.crm.sales.order.domain;

/** Etapas do pedido, na ordem do quadro. CANCELLED fica fora da sequência. */
public enum OrderStatus {
    NEW, CONFIRMED, PREPARING, READY, OUT_FOR_DELIVERY, DELIVERED, CANCELLED;

    public boolean isClosed() {
        return this == DELIVERED || this == CANCELLED;
    }
}
