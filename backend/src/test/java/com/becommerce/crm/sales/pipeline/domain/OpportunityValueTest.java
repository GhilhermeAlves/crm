package com.becommerce.crm.sales.pipeline.domain;

import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OpportunityValueTest {

    private Opportunity create(BigDecimal value) {
        return Opportunity.create(UUID.randomUUID(), "Negócio", value, UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), null, null, null);
    }

    @Test
    void valorPodeFicarVazio() {
        assertNull(create(null).getValue());
    }

    @Test
    void valorInformado_temDeSerMaiorQueZero() {
        assertThrows(PipelineValidationException.class, () -> create(BigDecimal.ZERO));
    }

    @Test
    void atualizar_semValorMantem_eClearValueEsvazia() {
        Opportunity o = create(new BigDecimal("50"));
        o.update(null, null, false, null, null, null);
        assertEquals(new BigDecimal("50.00"), o.getValue());
        o.update(null, null, true, null, null, null);
        assertNull(o.getValue());
    }
}
