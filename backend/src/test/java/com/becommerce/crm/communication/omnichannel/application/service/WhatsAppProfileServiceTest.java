package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProfileRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WhatsAppProfileServiceTest {

    private final UUID company = UUID.randomUUID();
    private final UUID contact = UUID.randomUUID();
    private final WhatsAppProfileRepository profiles = mock(WhatsAppProfileRepository.class);
    private final WhatsAppProvider provider = mock(WhatsAppProvider.class);
    private final WhatsAppProfileService service = new WhatsAppProfileService(profiles, provider);
    private final Channel channel = Channel.create(company, ChannelType.WHATSAPP, ChannelProvider.EVOLUTION, "Canal",
            "inst", null, null);

    private Conversation conversation() {
        return Conversation.create(company, channel.getId(), contact, "5511999998888");
    }

    @Test
    void primeiraMensagem_gravaNomeEFoto() {
        Conversation c = conversation();
        when(profiles.isFirstInbound(company, c.getId())).thenReturn(true);
        when(provider.profilePictureUrl("inst", "5511999998888", null)).thenReturn(Optional.of("https://foto"));

        service.firstMessage(company, c, channel, "Ana Lima Souza");

        verify(profiles).setNameIfPlaceholder(company, contact, "Ana", "Lima Souza");
        verify(profiles).setAvatarIfMissing(company, contact, "https://foto");
    }

    @Test
    void mensagensSeguintes_naoBuscamNaApi() {
        Conversation c = conversation();
        when(profiles.isFirstInbound(company, c.getId())).thenReturn(false);
        service.firstMessage(company, c, channel, "Ana");
        verifyNoInteractions(provider);
        verify(profiles, never()).setNameIfPlaceholder(any(), any(), any(), any());
    }

    @Test
    void falhaNaApi_naoDerrubaOAtendimento() {
        Conversation c = conversation();
        when(profiles.isFirstInbound(company, c.getId())).thenReturn(true);
        when(provider.profilePictureUrl(any(), any(), any())).thenThrow(new OmnichannelProviderException("fora"));
        service.firstMessage(company, c, channel, null);
        verify(profiles, never()).setAvatarIfMissing(any(), any(), any());
    }

    @Test
    void conversaAntiga_semNomeNaMensagem_buscaONomeNaApi() {
        Conversation c = conversation();
        when(provider.profileName("inst", "5511999998888", null)).thenReturn(Optional.of("Bruno Alves"));
        service.fill(company, c, channel, null);
        verify(profiles).setNameIfPlaceholder(company, contact, "Bruno", "Alves");
        verify(profiles, never()).isFirstInbound(any(), any());
    }
}
