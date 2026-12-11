package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.LastInboundRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.MessageWindow;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MessageWindowPolicyTest {

    private final LastInboundRepository lastInbound = mock(LastInboundRepository.class);
    private final MessageWindowPolicy policy = new MessageWindowPolicy(lastInbound);
    private final UUID conversation = UUID.randomUUID();

    private static Channel channel(ChannelProvider provider) {
        return Channel.reconstitute(UUID.randomUUID(), UUID.randomUUID(), ChannelType.WHATSAPP, provider,
                "Comercial", ChannelStatus.ACTIVE, "1", null, null, LocalDateTime.now(), LocalDateTime.now());
    }

    @Test
    void fechaExatamenteEm24Horas() {
        LocalDateTime last = LocalDateTime.of(2026, 12, 10, 9, 0);
        MessageWindow window = MessageWindow.since(last);
        assertTrue(window.isOpen(last.plusHours(24).minusNanos(1)));
        assertFalse(window.isOpen(last.plusHours(24)));
    }

    @Test
    void canalOficial_bloqueiaForaDaJanelaOuSemMensagemDoCliente() {
        for (ChannelProvider provider : List.of(ChannelProvider.META_CLOUD, ChannelProvider.META_INSTAGRAM)) {
            Channel channel = channel(provider);
            when(lastInbound.findByConversation(any(), any())).thenReturn(Optional.empty());
            assertThrows(OmnichannelConflictException.class, () -> policy.requireOpen(channel, conversation));
            when(lastInbound.findByConversation(any(), any()))
                    .thenReturn(Optional.of(LocalDateTime.now().minusHours(25)));
            assertTrue(policy.blocked(channel, conversation).isPresent());
            when(lastInbound.findByConversation(any(), any()))
                    .thenReturn(Optional.of(LocalDateTime.now().minusHours(23)));
            assertTrue(policy.blocked(channel, conversation).isEmpty());
        }
        when(lastInbound.findByPhone(any(), any(), anyString())).thenReturn(Optional.empty());
        assertTrue(policy.blocked(channel(ChannelProvider.META_CLOUD), "+5511999998888").isPresent());
    }

    @Test
    void qrCode_naoTemJanela() {
        assertTrue(policy.blocked(channel(ChannelProvider.EVOLUTION), conversation).isEmpty());
        assertTrue(policy.blocked(channel(ChannelProvider.EVOLUTION), "+5511999998888").isEmpty());
        verifyNoInteractions(lastInbound);
    }
}
