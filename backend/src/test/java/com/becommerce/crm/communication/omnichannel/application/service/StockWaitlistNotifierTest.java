package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.StockWaitlistRepository;
import com.becommerce.crm.masterdata.inventory.domain.event.StockReplenishedEvent;
import com.becommerce.crm.sales.followup.application.dto.FollowUpRequest;
import com.becommerce.crm.sales.followup.application.port.in.FollowUpUseCase;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StockWaitlistNotifierTest {

    private final StockWaitlistRepository waitlist = mock(StockWaitlistRepository.class);
    private final FollowUpUseCase followUps = mock(FollowUpUseCase.class);
    private final StockWaitlistNotifier notifier = new StockWaitlistNotifier(waitlist, followUps);

    private final UUID companyId = UUID.randomUUID();
    private final UUID itemId = UUID.randomUUID();

    private StockReplenishedEvent event(int newQuantity) {
        return new StockReplenishedEvent(companyId, itemId, "Kit brinde", 0, newQuantity);
    }

    @Test
    void avisaQuemEsperavaEMarcaComoAvisado() {
        StockWaitlistRepository.Entry entry = new StockWaitlistRepository.Entry(UUID.randomUUID(),
                UUID.randomUUID(), 10);
        when(waitlist.pending(companyId, itemId)).thenReturn(List.of(entry));

        assertEquals(1, notifier.notifyWaiting(event(10)));

        ArgumentCaptor<FollowUpRequest> request = ArgumentCaptor.forClass(FollowUpRequest.class);
        verify(followUps).create(eq(companyId), request.capture());
        assertEquals(entry.conversationId(), request.getValue().conversationId());
        assertTrue(request.getValue().content().contains("Kit brinde voltou ao estoque"));
        verify(waitlist).markNotified(companyId, entry.id());
    }

    @Test
    void quemQuerMaisDoQueOSaldoContinuaNaLista() {
        StockWaitlistRepository.Entry entry = new StockWaitlistRepository.Entry(UUID.randomUUID(),
                UUID.randomUUID(), 20);
        when(waitlist.pending(companyId, itemId)).thenReturn(List.of(entry));

        assertEquals(0, notifier.notifyWaiting(event(10)));

        verify(followUps, never()).create(any(), any());
        verify(waitlist, never()).markNotified(any(), any());
    }

    @Test
    void falhaAoAgendarMantemNaLista() {
        StockWaitlistRepository.Entry entry = new StockWaitlistRepository.Entry(UUID.randomUUID(),
                UUID.randomUUID(), null);
        when(waitlist.pending(companyId, itemId)).thenReturn(List.of(entry));
        when(followUps.create(any(), any())).thenThrow(new IllegalStateException("atendimento humano"));

        assertEquals(0, notifier.notifyWaiting(event(3)));

        verify(waitlist, never()).markNotified(any(), any());
    }
}
