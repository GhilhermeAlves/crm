package com.becommerce.crm.sales.order.domain;

public class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException() {
        super("Pedido não encontrado.");
    }
}
