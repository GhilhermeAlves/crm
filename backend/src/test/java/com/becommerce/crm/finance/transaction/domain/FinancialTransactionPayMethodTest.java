package com.becommerce.crm.finance.transaction.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FinancialTransactionPayMethodTest {

    private static FinancialTransaction consultation() {
        return FinancialTransaction.create(UUID.randomUUID(), UUID.randomUUID(), TransactionType.INCOME,
                "Procedimento: Consulta", TransactionCategory.PROCEDURE, 30000, 0, PaymentMethod.OTHER,
                LocalDate.of(2026, 12, 9), null, null, null, null, null, null);
    }

    @Test
    void payingWithMethodRecordsHowThePatientPaid() {
        FinancialTransaction t = consultation();
        t.pay(LocalDate.of(2026, 12, 9), PaymentMethod.PIX);
        assertEquals(TransactionStatus.PAID, t.getStatus());
        assertEquals(PaymentMethod.PIX, t.getPaymentMethod());
    }

    @Test
    void payingWithoutMethodKeepsTheCurrentOne() {
        FinancialTransaction t = consultation();
        t.pay(LocalDate.of(2026, 12, 9), null);
        assertEquals(PaymentMethod.OTHER, t.getPaymentMethod());
    }
}
