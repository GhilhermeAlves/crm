package com.becommerce.crm.sales.order.domain;

/** Pedido inválido ou mudança que não pode ser feita (400). */
public class OrderValidationException extends RuntimeException {
    public OrderValidationException(String message) {
        super(message);
    }
}
