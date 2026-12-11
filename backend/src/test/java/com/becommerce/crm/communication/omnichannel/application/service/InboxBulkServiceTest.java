package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkAction;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.BulkResult;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class InboxBulkServiceTest {

    private final OmnichannelInboxUseCase inbox = mock(OmnichannelInboxUseCase.class);
    private final InboxBulkService service = new InboxBulkService(inbox);
    private final UUID companyId = UUID.randomUUID();
    private final Actor actor = new Actor(UUID.randomUUID(), "Ana");

    @Test
    void falhaEmUma_naoImpedeAsOutras_eEInformada() {
        UUID ok = UUID.randomUUID();
        UUID missing = UUID.randomUUID();
        UUID broken = UUID.randomUUID();
        when(inbox.setPending(companyId, missing, actor))
                .thenThrow(new OmnichannelNotFoundException(missing, "Conversa"));
        when(inbox.setPending(companyId, broken, actor)).thenThrow(new IllegalStateException("detalhe interno"));

        BulkResult result = service.run(companyId, new BulkRequest(List.of(missing, broken, ok, ok),
                BulkAction.PENDING, null, null, null), actor);

        assertEquals(List.of(ok), result.succeeded());
        assertEquals(List.of(missing, broken), result.failed().stream().map(f -> f.conversationId()).toList());
        assertEquals("Não foi possível atualizar a conversa.", result.failed().get(1).message());
        verify(inbox, times(1)).setPending(companyId, ok, actor);
    }

    @Test
    void encaminharSemDestino_eRecusado() {
        assertThrows(OmnichannelValidationException.class, () -> service.run(companyId,
                new BulkRequest(List.of(UUID.randomUUID()), BulkAction.ASSIGN, null, null, null), actor));
        verifyNoInteractions(inbox);
    }
}
