package com.becommerce.crm.sales.order.application;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record OrderView(
        UUID id, int number, UUID contactId, String customerName, String customerPhone, String fulfillment,
        String address, String paymentMethod, boolean paid, String status, BigDecimal subtotal,
        BigDecimal deliveryFee, BigDecimal total, String notes, String cancelReason, LocalDateTime createdAt,
        LocalDateTime statusChangedAt, List<Item> items) {

    public record Item(UUID id, UUID itemId, String name, BigDecimal quantity, BigDecimal unitPrice) {
    }
}
