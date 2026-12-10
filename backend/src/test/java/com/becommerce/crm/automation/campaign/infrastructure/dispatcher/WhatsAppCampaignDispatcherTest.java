package com.becommerce.crm.automation.campaign.infrastructure.dispatcher;

import com.becommerce.crm.automation.campaign.application.port.output.CampaignChannelDispatcher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.application.service.MessageWindowPolicy;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.masterdata.contact.profile.application.service.MessagingConsentPolicy;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class WhatsAppCampaignDispatcherTest {

    @Test
    void quemRecusouMensagens_naoRecebeCampanha() {
        UUID company = UUID.randomUUID();
        UUID channelId = UUID.randomUUID();
        WhatsAppProvider provider = mock(WhatsAppProvider.class);
        Channel channel = mock(Channel.class);
        when(channel.getCompanyId()).thenReturn(company);
        OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
        when(channels.findById(channelId)).thenReturn(Optional.of(channel));
        MessagingConsentPolicy consent = mock(MessagingConsentPolicy.class);
        when(consent.blocked(company, null, "5511999998888"))
                .thenReturn(Optional.of(MessagingConsentPolicy.DENIED));
        var dispatcher = new WhatsAppCampaignDispatcher(provider, channels, mock(MessageWindowPolicy.class), consent);
        var command = new CampaignChannelDispatcher.SendCommand(company, channelId, "5511999998888", "Oi");

        var error = assertThrows(CampaignChannelDispatcher.DispatchException.class, () -> dispatcher.send(command));

        assertEquals(MessagingConsentPolicy.DENIED, error.getMessage());
        verifyNoInteractions(provider);
    }
}
