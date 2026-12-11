package com.becommerce.crm.sales.pipeline.application.service;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityReasonRepository;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineConflictException;
import com.becommerce.crm.sales.pipeline.domain.exception.PipelineValidationException;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpportunityReasonServiceTest {

    private final UUID company = UUID.randomUUID();
    private final OpportunityReasonRepository reasons = mock(OpportunityReasonRepository.class);
    private final OpportunityReasonService service = new OpportunityReasonService(reasons);

    @Test
    void criaOsIniciaisSoNaPrimeiraVez() {
        when(reasons.existsAny(company)).thenReturn(false, true);
        service.list(company, ReasonKind.LOST);
        service.list(company, ReasonKind.WON);
        verify(reasons, times(4)).add(eq(company), eq(ReasonKind.WON), any());
        verify(reasons, times(5)).add(eq(company), eq(ReasonKind.LOST), any());
    }

    @Test
    void recusaNomeRepetido_eMotivoInexistente() {
        var price = new OpportunityReason(UUID.randomUUID(), "Preço");
        when(reasons.add(company, ReasonKind.LOST, "Preço")).thenReturn(Optional.empty());
        when(reasons.findActive(company, ReasonKind.LOST, price.id())).thenReturn(Optional.of(price));
        when(reasons.existsOtherActive(company, ReasonKind.LOST, "Prazo", price.id())).thenReturn(true);

        assertThrows(PipelineConflictException.class, () -> service.create(company, ReasonKind.LOST, " Preço "));
        assertThrows(PipelineConflictException.class,
                () -> service.rename(company, ReasonKind.LOST, price.id(), "Prazo"));
        assertThrows(PipelineValidationException.class,
                () -> service.delete(company, ReasonKind.WON, price.id()));
        verify(reasons, never()).deactivate(any(), any());
    }
}
