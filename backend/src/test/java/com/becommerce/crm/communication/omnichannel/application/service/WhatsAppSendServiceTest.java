package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.sales.followup.application.service.FollowUpSendOutcomeHandler;
import com.becommerce.crm.communication.omnichannel.application.event.WhatsAppSendEvent;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationMode;
import com.becommerce.crm.communication.omnichannel.domain.ConversationStatus;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.MessageStatus;
import com.becommerce.crm.communication.omnichannel.domain.MessageType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelProviderException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Sender lógico da fila {@code crm.whatsapp.sender} (Sprint 23): único ponto
 * de ENVIO efetivo via {@link WhatsAppProvider} (Evolution) fora do request HTTP.
 * Cobre idempotência por estado (apenas PENDING), desfecho de mensagem e de
 * follow-up, e o retry/DLQ (regra de falha: provider → FAILED; runtime → propaga).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WhatsAppSendServiceTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID conversationId = UUID.randomUUID();
    private final UUID channelId = UUID.randomUUID();
    private final UUID messageId = UUID.randomUUID();
    private final UUID followUpId = UUID.randomUUID();

    @Mock OmnichannelMessageRepository messageRepository;
    @Mock OmnichannelConversationRepository conversationRepository;
    @Mock OmnichannelChannelRepository channelRepository;
    @Mock WhatsAppProvider whatsAppProvider;
    @Mock OmnichannelMessagePersister messagePersister;
    @Mock FollowUpSendOutcomeHandler followUpOutcome;
    @Mock MessageWindowPolicy windowPolicy;

    private WhatsAppSendService service;

    private Conversation conversation;
    private Channel channel;

    @BeforeEach
    void setUp() {
        service = new WhatsAppSendService(messageRepository, conversationRepository,
                channelRepository, whatsAppProvider, messagePersister, followUpOutcome, windowPolicy);
        conversation = Conversation.reconstitute(conversationId, companyId, channelId, null,
                "+5511999998888", ConversationStatus.OPEN, ConversationMode.AUTOMATIC, null, 0,
                LocalDateTime.now(), LocalDateTime.now());
        when(conversationRepository.findById(conversationId)).thenReturn(Optional.of(conversation));
        channel = Channel.reconstitute(channelId, companyId, ChannelType.WHATSAPP, ChannelProvider.FAKE,
                "Comercial", ChannelStatus.ACTIVE, "espaco-a", null, "secrets-ref",
                LocalDateTime.now(), LocalDateTime.now());
        when(channelRepository.findById(channelId)).thenReturn(Optional.of(channel));
        when(whatsAppProvider.send(any())).thenReturn(new WhatsAppProvider.SendResult("wamid-1"));
        when(whatsAppProvider.providerName()).thenReturn("FAKE");
        when(messagePersister.claimForSend(any(), any())).thenReturn(true);
    }

    @AfterEach
    void cleanTenant() {
        TenantContext.clear();
    }

    private Message pendingMessage() {
        return Message.reconstitute(messageId, companyId, conversationId, channelId,
                MessageDirection.OUTBOUND, "espaco-a", "+5511999998888", MessageType.TEXT,
                "Olá!", MessageStatus.PENDING, null, UUID.randomUUID(), null, null, null,
                LocalDateTime.now(), LocalDateTime.now());
    }

    private Message sentMessage() {
        return Message.reconstitute(messageId, companyId, conversationId, channelId,
                MessageDirection.OUTBOUND, "espaco-a", "+5511999998888", MessageType.TEXT,
                "Olá!", MessageStatus.SENT, "wamid-1", UUID.randomUUID(), null, LocalDateTime.now(), null,
                LocalDateTime.now(), LocalDateTime.now());
    }

    private WhatsAppSendEvent event(UUID followUp) {
        return WhatsAppSendEvent.ofFollowUp(companyId, conversationId, messageId, channelId,
                "+5511999998888", "Olá!", followUp);
    }

    private WhatsAppSendEvent voiceEvent(String body) {
        return WhatsAppSendEvent.voice(companyId, conversationId, messageId, channelId, "+5511999998888", body);
    }

    @Test
    void voz_geraFalaEEnviaNotaDeVoz_eHorarioTambemPorEscrito() {
        com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider media =
                org.mockito.Mockito.mock(com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider.class);
        service = new WhatsAppSendService(messageRepository, conversationRepository, channelRepository,
                whatsAppProvider, messagePersister, followUpOutcome, windowPolicy, media);
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(media.speech("Olá!")).thenReturn(new byte[]{1, 2, 3});
        when(whatsAppProvider.sendVoice(any(), any())).thenReturn(new WhatsAppProvider.SendResult("wamid-voz"));

        service.send(voiceEvent("Olá!"));

        verify(whatsAppProvider).sendVoice(any(), org.mockito.ArgumentMatchers.eq(new byte[]{1, 2, 3}));
        verify(whatsAppProvider, never()).send(any());
        verify(messagePersister).markSent(messageId, conversationId, "wamid-voz");
    }

    @Test
    void voz_falhou_enviaTexto() {
        com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider media =
                org.mockito.Mockito.mock(com.becommerce.crm.automation.ai.application.port.output.AiMediaProvider.class);
        service = new WhatsAppSendService(messageRepository, conversationRepository, channelRepository,
                whatsAppProvider, messagePersister, followUpOutcome, windowPolicy, media);
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(media.speech(any())).thenThrow(new com.becommerce.crm.automation.ai.domain.AiProviderException("x", true));

        service.send(voiceEvent("Olá!"));

        verify(whatsAppProvider).send(any());
        verify(messagePersister).markSent(messageId, conversationId, "wamid-1");
    }

    @Test
    void keyInfo_extraiSoFrasesComNumeros() {
        assertEquals("📌 Tenho quinta, 16/10, às 15h30.",
                WhatsAppSendService.keyInfo("Claro, Maria! Tenho quinta, 16/10, às 15h30. Pode ser?"));
        assertNull(WhatsAppSendService.keyInfo("Oi! Tudo bem?"));
    }

    @Test
    void send_invalidEvent_shouldRejectSafely() {
        service.send(null);
        service.send(WhatsAppSendEvent.of(null, conversationId, messageId, channelId, "x", "y"));

        verify(messageRepository, never()).findById(any());
    }

    @Test
    void send_messageMissingOrForeign_shouldDiscard() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.empty());

        service.send(event(null));

        verify(whatsAppProvider, never()).send(any());
    }

    @Test
    void send_notPending_shouldSkipDuplicate() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(sentMessage()));

        service.send(event(null));

        verify(whatsAppProvider, never()).send(any());
        verify(messagePersister, never()).markSent(any(), any(), any());
    }

    @Test
    void send_conversationMissing_shouldFailPermanentlyWithoutRetry() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(conversationRepository.findById(conversationId)).thenReturn(Optional.empty());

        service.send(event(followUpId));

        verify(messagePersister).markFailed(eq(messageId), eq(conversationId), any());
        verify(followUpOutcome).onSendFailed(eq(companyId), eq(followUpId), any());
        verify(whatsAppProvider, never()).send(any());
    }

    @Test
    void send_channelMissing_shouldFailPermanentlyWithoutRetry() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(channelRepository.findById(channelId)).thenReturn(Optional.empty());

        service.send(event(null));

        verify(messagePersister).markFailed(eq(messageId), eq(conversationId), any());
        verify(whatsAppProvider, never()).send(any());
    }

    @Test
    void send_success_shouldProviderSendMarkSentAndFollowUpOutcome() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));

        service.send(event(followUpId));

        verify(whatsAppProvider).send(argThat(r ->
                r.companyId().equals(companyId)
                        && r.channelId().equals(channelId)
                        && "espaco-a".equals(r.phoneNumberId())
                        && "+5511999998888".equals(r.to())
                        && "Olá!".equals(r.body())
                        && "secrets-ref".equals(r.secretsRef())));
        verify(messagePersister).markSent(eq(messageId), eq(conversationId), eq("wamid-1"));
        verify(followUpOutcome).markSent(eq(companyId), eq(followUpId), eq("wamid-1"));
    }

    @Test
    void send_success_withoutFollowUp_shouldNotTouchFollowUp() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));

        service.send(event(null));

        verify(messagePersister).markSent(eq(messageId), eq(conversationId), eq("wamid-1"));
        verify(followUpOutcome, never()).markSent(any(), any(), any());
    }

    @Test
    void send_providerFails_shouldMarkFailedAndRouteFollowUpBackoff() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        doThrow(new OmnichannelProviderException("provider down")).when(whatsAppProvider).send(any());

        service.send(event(followUpId));

        verify(messagePersister).markFailed(eq(messageId), eq(conversationId), eq("provider down"));
        verify(followUpOutcome).onSendFailed(eq(companyId), eq(followUpId), eq("provider down"));
        verify(messagePersister, never()).markSent(any(), any(), any());
    }

    @Test
    void send_runtimeFailure_shouldPropagateForRabbitRetry() {
        when(messageRepository.findById(messageId))
                .thenThrow(new IllegalStateException("db down"));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> service.send(event(null)));
    }

    @Test
    void send_shouldSetAndClearTenantContext() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));

        service.send(event(null));

        assertNull(TenantContext.getCompanyId(), "TenantContext deve ser limpo");
    }

    private Message teamMessage(String body) {
        Message m = Message.createOutbound(companyId, conversationId, channelId,
                "espaco-a", "+5511999998888", body, UUID.randomUUID());
        m.markSentBy(com.becommerce.crm.communication.omnichannel.domain.MessageAuthor.HUMAN);
        return m;
    }

    @Test
    void send_jaReservadaPorOutroConsumidor_naoEnvia() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(messagePersister.claimForSend(companyId, messageId)).thenReturn(false);

        service.send(event(null));

        verify(whatsAppProvider, never()).send(any());
        verify(messagePersister, never()).markFailed(any(), any(), any());
    }

    @Test
    void equipe_enviaNaOrdemEContinuaDepoisDeFalha() {
        Message first = teamMessage("primeira");
        Message second = teamMessage("segunda");
        // O evento da segunda chegou antes: a primeira sai na frente mesmo assim.
        when(messageRepository.findById(second.getId())).thenReturn(Optional.of(second));
        when(messagePersister.claimNextFromTeam(companyId, conversationId))
                .thenReturn(Optional.of(first), Optional.of(second), Optional.empty());
        when(whatsAppProvider.send(any())).thenThrow(new OmnichannelProviderException("fora do ar"))
                .thenReturn(new WhatsAppProvider.SendResult("wamid-2"));

        service.send(WhatsAppSendEvent.of(companyId, conversationId, second.getId(), channelId, "x", "segunda"));

        var order = org.mockito.Mockito.inOrder(whatsAppProvider);
        order.verify(whatsAppProvider).send(argThat(r -> "primeira".equals(r.body())));
        order.verify(whatsAppProvider).send(argThat(r -> "segunda".equals(r.body())));
        verify(messagePersister).markFailed(first.getId(), conversationId, "fora do ar");
        verify(messagePersister).markSent(second.getId(), conversationId, "wamid-2");
    }

    @Test
    void equipe_comEnvioEmAndamento_naoEnviaEmParalelo() {
        Message m = teamMessage("segunda");
        when(messageRepository.findById(m.getId())).thenReturn(Optional.of(m));
        when(messagePersister.claimNextFromTeam(companyId, conversationId)).thenReturn(Optional.empty());

        service.send(WhatsAppSendEvent.of(companyId, conversationId, m.getId(), channelId, "x", "segunda"));

        verify(whatsAppProvider, never()).send(any());
    }

    @Test
    void janelaFechouNaFila_naoChamaOProvedor() {
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(windowPolicy.blocked(channel, conversationId)).thenReturn(Optional.of("fechada"));

        service.send(WhatsAppSendEvent.of(companyId, conversationId, messageId, channelId, "x", "Olá!"));

        verify(whatsAppProvider, never()).send(any());
        verify(messagePersister).markFailed(messageId, conversationId, "fechada");
    }

    @Test
    void mensagemComArquivo_enviaOArquivo() {
        var files = org.mockito.Mockito.mock(com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.class);
        service = new WhatsAppSendService(messageRepository, conversationRepository, channelRepository,
                whatsAppProvider, messagePersister, followUpOutcome, windowPolicy, null, files, null);
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(files.find(any(), any())).thenReturn(Optional.of(new com.becommerce.crm.communication.omnichannel.application.dto.MessageMedia("a.pdf",
                "application/pdf", 3L, com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus.STORED)));
        when(files.load(any(), any(), any())).thenReturn(
                Optional.of(new com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository.MediaFile(new byte[]{1},
                        "application/pdf", "a.pdf", "Segue")),
                Optional.empty());
        when(whatsAppProvider.sendMedia(any(), any())).thenReturn(new WhatsAppProvider.SendResult("wamid-arq"));

        service.send(voiceEvent("Olá!"));
        // Na segunda vez o arquivo já não existe: falha, em vez de mandar só o texto.
        service.send(voiceEvent("Olá!"));

        verify(messagePersister).markSent(messageId, conversationId, "wamid-arq");
        verify(messagePersister).markFailed(messageId, conversationId, "O arquivo não está mais guardado");
        verify(whatsAppProvider, never()).send(any());
    }

    @Test
    void modeloAprovado_saiMesmoComAJanelaFechada() {
        var templates = org.mockito.Mockito.mock(com.becommerce.crm.communication.omnichannel.application.port.output.ChannelTemplateRepository.class);
        service = new WhatsAppSendService(messageRepository, conversationRepository, channelRepository,
                whatsAppProvider, messagePersister, followUpOutcome, windowPolicy, null, null, templates);
        var template = new WhatsAppProvider.TemplateMessage("retorno", "pt_BR", java.util.List.of());
        when(messageRepository.findById(messageId)).thenReturn(Optional.of(pendingMessage()));
        when(templates.findByMessage(any(), any())).thenReturn(Optional.of(template), Optional.empty());
        when(windowPolicy.blocked(any(), any(UUID.class))).thenReturn(Optional.of("fechada"));
        when(whatsAppProvider.sendTemplate(any(), any())).thenReturn(new WhatsAppProvider.SendResult("wamid-t"));

        service.send(voiceEvent("Olá!"));
        // A segunda mensagem é texto livre: a janela fechada a impede.
        service.send(voiceEvent("Olá!"));

        verify(messagePersister).markSent(messageId, conversationId, "wamid-t");
        verify(messagePersister).markFailed(messageId, conversationId, "fechada");
        verify(whatsAppProvider, never()).send(any());
    }
}
