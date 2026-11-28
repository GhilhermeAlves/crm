package com.becommerce.crm.clinical.trichology.application.service;

import com.becommerce.crm.clinical.trichology.application.service.TreatmentPlanService.CatalogOption;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A IA só pode escolher itens do catálogo; sessões e meses ficam dentro dos limites. */
class TreatmentPlanServiceParseTest {

    private final TreatmentPlanService service = new TreatmentPlanService(null, null, null, null, null, null, null,
            null, new ObjectMapper());

    @Test
    void keepsOnlyCatalogItemsAndClampsSessions() throws Exception {
        UUID meso = UUID.randomUUID();
        var catalog = List.of(new CatalogOption(meso, "Mesoterapia", "Tricologia", 120000));
        String json = "{\"items\":[{\"id\":\"" + meso + "\",\"sessions\":99,\"reason\":\"queda difusa\"},"
                + "{\"id\":\"" + UUID.randomUUID() + "\",\"sessions\":2},{\"id\":\"lixo\"}],"
                + "\"reassessmentMonths\":40,\"notes\":\"ok\"}";
        var plan = service.parse(json, catalog);
        assertEquals(1, plan.items().size());
        assertEquals(TreatmentPlanService.MAX_SESSIONS, plan.items().get(0).sessions());
        assertEquals(120000, plan.items().get(0).priceCents());
        assertEquals(6, plan.reassessmentMonths());
    }
}
