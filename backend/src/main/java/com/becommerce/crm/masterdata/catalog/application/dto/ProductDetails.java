package com.becommerce.crm.masterdata.catalog.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Foto, código de barras, estoque, vitrine e variações de um produto (V197). */
public record ProductDetails(
        UUID itemId,
        UUID photoId,
        @Size(max = 32, message = "O código de barras deve ter no máximo 32 caracteres.") String barcode,
        boolean trackStock,
        boolean showInStore,
        @NotNull @Size(max = 2, message = "Use no máximo duas opções.") List<@Valid Option> options,
        @NotNull @Size(max = 100, message = "Use no máximo 100 variações.") List<@Valid Variant> variants) {

    public static ProductDetails empty(UUID itemId) {
        return new ProductDetails(itemId, null, null, false, true, List.of(), List.of());
    }

    public record Option(
            @NotBlank(message = "Informe o nome da opção.") @Size(max = 40) String name,
            @NotNull @Size(min = 1, max = 30, message = "Informe de 1 a 30 valores.")
            List<@NotBlank @Size(max = 40) String> values) {}

    public record Variant(
            UUID id,
            @NotBlank(message = "Informe o nome da variação.") @Size(max = 120) String name,
            @Size(max = 64) String sku,
            @DecimalMin(value = "0.00", message = "O preço não pode ser negativo.") BigDecimal price,
            @Min(value = 0, message = "O estoque não pode ser negativo.") Integer stock,
            boolean active) {}
}
