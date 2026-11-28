package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.trichology.domain.CatalogItems.Marker;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabDocumentServiceParseTest {

    private final LabDocumentService service = new LabDocumentService(null, null, null, null, null, null, null,
            new ObjectMapper());

    private static Marker marker(String code, String label, String unit) {
        return new Marker(UUID.randomUUID(), UUID.randomUUID(), code, label, unit, "FERRO", null,
                new BigDecimal("15"), new BigDecimal("150"), 3, true);
    }

    @Test
    void mapsKnownMarkersAndKeepsUnknownAsUnmatched() {
        String json = """
                {"collectedOn":"2026-11-20","results":[
                  {"code":"FERRITIN","sourceLabel":"Ferritina","value":"35,4","unit":"ng/mL","reference":"15-150","confidence":0.92},
                  {"code":null,"sourceLabel":"pH urinário","value":"6,0","unit":"","reference":"5-8","confidence":0.8}
                ]}""";
        var result = service.parse(UUID.randomUUID(), json, List.of(marker("FERRITIN", "Ferritina", "ng/mL")), "F");
        assertEquals(LocalDate.of(2026, 11, 20), result.collectedOn());
        assertEquals(1, result.results().size());
        assertEquals(new BigDecimal("35.4"), result.results().get(0).value());
        assertEquals(1, result.unmatched().size());
        assertEquals("pH urinário", result.unmatched().get(0).sourceLabel());
    }

    @Test
    void invalidJsonAsksForManualEntry() {
        var result = service.parse(UUID.randomUUID(), "não é json", List.of(), "F");
        assertTrue(result.results().isEmpty());
        assertNotNull(result.warning());
    }

    @Test
    void noMatchedMarkerWarns() {
        var result = service.parse(UUID.randomUUID(), "{\"results\":[]}", List.of(), null);
        assertNotNull(result.warning());
    }
}
