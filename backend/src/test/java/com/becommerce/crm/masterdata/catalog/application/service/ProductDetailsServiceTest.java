package com.becommerce.crm.masterdata.catalog.application.service;

import com.becommerce.crm.masterdata.catalog.application.dto.ProductDetails;
import com.becommerce.crm.masterdata.catalog.domain.exception.InvalidCatalogItemException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductDetailsServiceTest {

    private final UUID item = UUID.randomUUID();

    @Test
    void limpaTextos_eTiraValoresRepetidosDaOpcao() {
        var clean = ProductDetailsService.clean(item, new ProductDetails(null, null, " ", true, false,
                List.of(new ProductDetails.Option(" Tamanho ", List.of("P", " P", "M"))),
                List.of(new ProductDetails.Variant(null, " P ", " ", new BigDecimal("10"), 4, true))));

        assertEquals(item, clean.itemId());
        assertNull(clean.barcode());
        assertEquals("Tamanho", clean.options().get(0).name());
        assertEquals(List.of("P", "M"), clean.options().get(0).values());
        assertEquals("P", clean.variants().get(0).name());
        assertNull(clean.variants().get(0).sku());
    }

    @Test
    void recusaVariacaoRepetida() {
        var request = new ProductDetails(null, null, null, false, true, List.of(), List.of(
                new ProductDetails.Variant(null, "P", null, null, null, true),
                new ProductDetails.Variant(null, " p", null, null, null, true)));
        assertThrows(InvalidCatalogItemException.class, () -> ProductDetailsService.clean(item, request));
    }
}
