package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdateItemRequest(
        @NotNull(message = "Informe a quantidade.")
        @DecimalMin(value = "0.01", message = "A quantidade deve ser maior que zero.")
        @DecimalMax(value = "999999", message = "A quantidade é alta demais.")
        @Digits(integer = 6, fraction = 2, message = "A quantidade aceita até 2 casas decimais.")
        BigDecimal quantity,
        @NotNull(message = "Informe o preço.")
        @DecimalMin(value = "0.00", message = "O preço não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "Preço inválido.")
        BigDecimal unitPrice) {
}
