package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Mensagem presa em PENDING: volta para a fila ou vira falha, sem nunca arriscar envio em dobro. */
class PendingMessageRecoveryServiceTest {

    private final OmnichannelMessageRepository messages = mock(OmnichannelMessageRepository.class);
    private final OmnichannelMessagePersister persister = mock(OmnichannelMessagePersister.class);
    private final WhatsAppEventPublisher publisher = mock(WhatsAppEventPublisher.class);
    private final PendingMessageRecoveryService service =
            new PendingMessageRecoveryService(messages, persister, publisher);

    private final UUID companyId = UUID.randomUUID();
    private final Message message = Message.createOutbound(companyId, UUID.randomUUID(), UUID.randomUUID(),
            "espaco-a", "+5511999998888", "Olá", UUID.randomUUID());

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    @Test
    void semReservaERecente_voltaParaAFila() {
        when(messages.findById(message.getId())).thenReturn(Optional.of(message));

        service.recover(companyId, message.getId(), LocalDateTime.now().minusMinutes(3), null);

        verify(publisher).publishSend(argThat(e -> e.outboundMessageId().equals(message.getId())
                && e.companyId().equals(companyId)));
        verify(persister, never()).expirePending(any(), any(), any(), any());
        assertNull(TenantContext.getCompanyId());
    }

    @Test
    void reservadaEInterrompida_viraFalhaSemReenviar() {
        service.recover(companyId, message.getId(), LocalDateTime.now().minusMinutes(6),
                LocalDateTime.now().minusMinutes(6));

        verify(persister).expirePending(eq(companyId), eq(message.getId()), any(),
                eq(PendingMessageRecoveryService.UNCONFIRMED));
        verify(publisher, never()).publishSend(any());
    }

    @Test
    void antigaDemais_viraFalhaSemEnviar() {
        service.recover(companyId, message.getId(), LocalDateTime.now().minusDays(40), null);

        verify(persister).expirePending(eq(companyId), eq(message.getId()), any(),
                eq(PendingMessageRecoveryService.EXPIRED));
        verify(publisher, never()).publishSend(any());
    }

    @Test
    void jaEnviadaNesseMeioTempo_naoFazNada() {
        message.markSent("wamid-1");
        when(messages.findById(message.getId())).thenReturn(Optional.of(message));

        service.recover(companyId, message.getId(), LocalDateTime.now().minusMinutes(3), null);

        verify(publisher, never()).publishSend(any());
    }
}
