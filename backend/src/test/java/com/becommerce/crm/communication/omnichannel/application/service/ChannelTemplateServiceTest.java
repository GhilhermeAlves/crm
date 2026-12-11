package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.ApprovedTemplate;
import com.becommerce.crm.communication.omnichannel.application.port.output.ChannelTemplateRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.TemplateCatalog;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppEventPublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateParameter;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ChannelTemplateServiceTest {

    private final ChannelTemplateRepository templates = mock(ChannelTemplateRepository.class);
    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final TemplateCatalog catalog = mock(TemplateCatalog.class);
    private final ChannelTemplateService service = new ChannelTemplateService(templates, channels,
            mock(OmnichannelConversationRepository.class), mock(OmnichannelMessagePersister.class),
            mock(WhatsAppEventPublisher.class), catalog);
    private final UUID companyId = UUID.randomUUID();

    private Channel channel(ChannelProvider provider, String config) {
        Channel channel = Channel.create(companyId, ChannelType.WHATSAPP, provider, "WhatsApp", "123", config, null);
        when(channels.findById(channel.getId())).thenReturn(Optional.of(channel));
        return channel;
    }

    private UUID template(UUID channelId, String body, String... variables) {
        ApprovedTemplate t = new ApprovedTemplate(UUID.randomUUID(), "retorno", "pt_BR", "UTILITY", body,
                List.of(variables));
        when(templates.findApproved(companyId, channelId)).thenReturn(List.of(t));
        return t.id();
    }

    @Test
    void preencheOsCamposNaOrdemELimpaQuebraDeLinha() {
        UUID channelId = UUID.randomUUID();
        UUID id = template(channelId, "Oi {{1}}, seu horário é {{2}}", "1", "2");

        var filled = service.fill(companyId, channelId, id, List.of(" Ana\n Lima ", "10h"));

        assertEquals("Oi Ana Lima, seu horário é 10h", filled.text());
        assertEquals(List.of(new TemplateParameter(null, "Ana Lima"), new TemplateParameter(null, "10h")),
                filled.message().parameters());
    }

    @Test
    void campoVazioOuModeloDeOutroCanal_recusa() {
        UUID channelId = UUID.randomUUID();
        UUID id = template(channelId, "Oi {{1}}", "1");
        assertThrows(OmnichannelValidationException.class,
                () -> service.fill(companyId, channelId, id, List.of(" ")));
        assertThrows(OmnichannelValidationException.class, () -> service.fill(companyId, channelId, id, null));
        assertThrows(OmnichannelNotFoundException.class,
                () -> service.fill(companyId, UUID.randomUUID(), id, List.of("Ana")));
    }

    @Test
    void pedidoDeAtualizacaoSoAnota() {
        Channel channel = channel(ChannelProvider.META_CLOUD, "{\"wabaId\":\"123456789\"}");
        service.requestSync(companyId, channel.getId());
        verify(templates).requestSync(eq(companyId), eq(channel.getId()), any());
        verifyNoInteractions(catalog);

        Channel semConta = channel(ChannelProvider.META_CLOUD, "{}");
        assertThrows(OmnichannelValidationException.class, () -> service.requestSync(companyId, semConta.getId()));
        Channel qr = channel(ChannelProvider.EVOLUTION, "{\"wabaId\":\"123456789\"}");
        assertThrows(OmnichannelValidationException.class, () -> service.requestSync(companyId, qr.getId()));
    }

    @Test
    void falhaNaMeta_ficaRegistradaEMantemALista() {
        Channel channel = channel(ChannelProvider.META_CLOUD, "{\"wabaId\":\"123456789\"}");
        when(catalog.list("123456789", null)).thenThrow(new OmnichannelProviderException("Meta HTTP 401"));

        service.sync(companyId, channel.getId());

        verify(templates, never()).replace(any(), any(), any(), any());
        verify(templates).finishSync(eq(companyId), eq(channel.getId()), contains("Meta HTTP 401"), any());
    }

    @Test
    void sucesso_trocaALista() {
        Channel channel = channel(ChannelProvider.META_CLOUD, "{\"wabaId\":123456789}");
        when(catalog.list("123456789", null)).thenReturn(List.of());
        service.sync(companyId, channel.getId());
        verify(templates).replace(eq(companyId), eq(channel.getId()), eq(List.of()), any());
        verify(templates).finishSync(eq(companyId), eq(channel.getId()), isNull(), any());
        assertNull(ChannelTemplateService.accountId(channel(ChannelProvider.META_CLOUD, "não é json")));
    }
}
