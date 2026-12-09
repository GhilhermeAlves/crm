package com.becommerce.crm.finance.transaction.application.dto;

import com.becommerce.crm.finance.transaction.domain.PaymentMethod;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Payload de pagamento: {@code { "paidAt": "yyyy-MM-dd", "paymentMethod": "PIX" }}.
 * {@code paymentMethod} é opcional: quando vem, registra como o paciente pagou
 * (ex.: consulta lançada sozinha com "Outro").
 */
public record PayTransactionRequest(@NotNull LocalDate paidAt, PaymentMethod paymentMethod) {

    public PayTransactionRequest(LocalDate paidAt) {
        this(paidAt, null);
    }
}
