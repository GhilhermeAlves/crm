package com.becommerce.crm.sales.order.application;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Pedido lançado pela equipe. {@code fulfillment}: DELIVERY ou PICKUP. */
public record OrderRequest(
        UUID contactId,
        @NotBlank(message = "Informe o nome do cliente.") @Size(max = 150) String customerName,
        @Size(max = 30) String customerPhone,
        @NotBlank(message = "Informe como o cliente recebe.") String fulfillment,
        @Size(max = 500) String address,
        @Size(max = 40) String paymentMethod,
        boolean paid,
        @DecimalMin(value = "0", message = "A taxa de entrega não pode ser negativa.") BigDecimal deliveryFee,
        @Size(max = 1000) String notes,
        @NotEmpty(message = "Adicione ao menos um item.") @Size(max = 100)
        List<@NotNull @Valid Item> items) {

    public record Item(
            UUID itemId,
            @NotBlank(message = "Há um item sem nome.") @Size(max = 200) String name,
            @NotNull @DecimalMin(value = "0.001", message = "A quantidade deve ser maior que zero.") BigDecimal quantity,
            @NotNull @DecimalMin(value = "0", message = "O preço não pode ser negativo.") BigDecimal unitPrice) {
    }
}
