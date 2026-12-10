package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.masterdata.company.application.service.CompanyQuotaService;
import com.becommerce.crm.masterdata.quota.domain.exception.QuotaExceededException;
import com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageMedia;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.MediaFile;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MessageMediaServiceTest {

    private final MessageMediaRepository repository = mock(MessageMediaRepository.class);
    private final WhatsAppProvider provider = mock(WhatsAppProvider.class);
    private final CompanyQuotaService quota = mock(CompanyQuotaService.class);
    private final MessageMediaService service = new MessageMediaService(repository, provider, quota,
            mock(InboxRealtimePublisher.class));
    private final UUID companyId = UUID.randomUUID();
    private final Channel channel = Channel.create(companyId, ChannelType.WHATSAPP, ChannelProvider.META_CLOUD,
            "Oficial", "123", null, null);
    private final Message message = Message.createInbound(companyId, UUID.randomUUID(), channel.getId(),
            "5511999998888", "123", "[image]", "wamid-1");

    @BeforeEach
    void setUp() {
        message.markType(MessageType.IMAGE);
        when(provider.downloadMedia(any(), any(), any())).thenReturn(
                Optional.of(new WhatsAppProvider.MediaContent(new byte[]{1, 2}, "image/jpeg", null)));
    }

    @Test
    void baixaPeloIdDoArquivoNaMetaEGuarda() {
        when(repository.findProviderMediaId(companyId, message.getId())).thenReturn(Optional.of("media-9"));

        assertArrayEquals(new byte[]{1, 2}, service.fetch(channel, message).orElseThrow().data());

        verify(provider).downloadMedia("123", "media-9", null);
        verify(repository).store(eq(companyId), eq(message.getId()), any(), eq(null));
    }

    @Test
    void arquivoJaGuardado_naoBaixaDeNovo() {
        when(repository.load(companyId, message.getConversationId(), message.getId()))
                .thenReturn(Optional.of(new MediaFile(new byte[]{7}, "image/jpeg", null, null)));

        assertTrue(service.fetch(channel, message).isPresent());

        verifyNoInteractions(provider);
    }

    @Test
    void semEspaco_oAssistenteAindaLeMasNadaEGuardado() {
        doThrow(new QuotaExceededException("cheio")).when(quota).assertCanAddSpace(eq(companyId), anyLong());

        assertTrue(service.fetch(channel, message).isPresent());

        verify(repository).markStatus(companyId, message.getId(), MediaStatus.NO_SPACE);
        verify(repository, never()).store(any(), any(), any(), any());
    }

    @Test
    void arquivoGrandeDemais_nemBaixa() {
        when(repository.find(companyId, message.getId())).thenReturn(
                Optional.of(new MessageMedia("v.mp4", "video/mp4", 90_000_000L, MediaStatus.PENDING)));

        assertTrue(service.fetch(channel, message).isEmpty());

        verify(repository).markStatus(companyId, message.getId(), MediaStatus.TOO_LARGE);
        verifyNoInteractions(provider);
    }

    @Test
    void falhaDoProvedor_tentaDeNovoEMarcaSemDerrubarOAtendimento() {
        when(provider.downloadMedia(any(), any(), any())).thenThrow(new OmnichannelProviderException("fora"));

        service.keepReceived(channel, message);

        verify(provider, times(2)).downloadMedia(any(), any(), any());
        verify(repository).markStatus(companyId, message.getId(), MediaStatus.UNAVAILABLE);
    }

    @Test
    void abrirArquivoDeOutraEmpresaOuConversa_naoEncontra() {
        UUID other = UUID.randomUUID();
        when(repository.load(other, message.getConversationId(), message.getId())).thenReturn(Optional.empty());

        assertThrows(OmnichannelNotFoundException.class,
                () -> service.open(other, message.getConversationId(), message.getId()));
    }
}
