package com.becommerce.crm.masterdata.catalog.application.service;

import com.becommerce.crm.masterdata.catalog.domain.exception.InvalidCatalogItemException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductImportServiceTest {

    @Test
    void leCsvComPontoEVirgula_eCabecalhoComAcento() {
        String csv = "﻿Nome;Preço (R$);Código de barras;Descrição\n"
                + "Camiseta;49,90;789;\"Algodão; branca\"\n\n;;;\n";
        List<Map<String, String>> rows = ProductImportService.read("p.csv", csv.getBytes(StandardCharsets.UTF_8));
        assertEquals(1, rows.size());
        assertEquals("Camiseta", rows.get(0).get("nome"));
        assertEquals("49,90", rows.get(0).get("preco"));
        assertEquals("789", rows.get(0).get("codigo_de_barras"));
        assertEquals("Algodão; branca", rows.get(0).get("descricao"));
    }

    @Test
    void numerosNoFormatoBrasileiro() {
        assertEquals(new BigDecimal("1234.56"), ProductImportService.number("R$ 1.234,56", "Preço"));
        assertEquals(new BigDecimal("49.90"), ProductImportService.number("49.90", "Preço"));
    }

    @Test
    void semColunaNomeRecusa() {
        assertThrows(InvalidCatalogItemException.class,
                () -> ProductImportService.read("p.csv", "preco\n10\n".getBytes(StandardCharsets.UTF_8)));
    }
}
