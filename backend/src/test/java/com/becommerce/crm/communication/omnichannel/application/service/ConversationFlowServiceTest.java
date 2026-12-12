package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowRequest;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep;
import com.becommerce.crm.communication.omnichannel.application.dto.FlowStep.Type;
import com.becommerce.crm.communication.omnichannel.application.port.input.OmnichannelInboxUseCase;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.Run;
import com.becommerce.crm.communication.omnichannel.application.port.output.FlowRepository.RunStatus;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConversationFlowServiceTest {

    private final FlowRepository flows = mock(FlowRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final OmnichannelMessageRepository messages = mock(OmnichannelMessageRepository.class);
    private final ConversationEventRepository events = mock(ConversationEventRepository.class);
    private final MessageWindowPolicy window = mock(MessageWindowPolicy.class);
    private final OmnichannelInboxUseCase inbox = mock(OmnichannelInboxUseCase.class);
    private final ConversationFlowService service = new ConversationFlowService(flows, conversations, channels,
            messages, events, window, mock(InboxRealtimePublisher.class), inbox);

    private final UUID company = UUID.randomUUID();
    private final Actor ana = new Actor(UUID.randomUUID(), "Ana");
    private final Conversation conversation = Conversation.create(company, UUID.randomUUID(), null, "+5511999998888");
    private final LocalDateTime start = LocalDateTime.of(2026, 12, 11, 9, 0);
    private final UUID queue = UUID.randomUUID();

    private static FlowStep message(String text) {
        return new FlowStep(Type.MESSAGE, text, null, null, null);
    }

    private static FlowStep step(Type type) {
        return new FlowStep(type, null, null, null, null);
    }

    @BeforeEach
    void data() {
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(channels.findById(any())).thenReturn(Optional.of(Channel.reconstitute(conversation.getChannelId(),
                company, ChannelType.WHATSAPP, ChannelProvider.META_CLOUD, "Comercial", ChannelStatus.ACTIVE, "1",
                null, null, start, start)));
        when(window.blocked(any(), any(UUID.class))).thenReturn(Optional.empty());
        when(messages.save(any())).thenAnswer(i -> i.getArgument(0));
        when(flows.claim(any(), any(), anyInt(), any())).thenReturn(true);
        when(flows.finish(any(), any(), any(), any(), any())).thenReturn(true);
    }

    private Run run(int stepIndex, LocalDateTime next, boolean stopOnReply, FlowStep... steps) {
        Run run = new Run(UUID.randomUUID(), conversation.getId(), "Boas-vindas", List.of(steps), stopOnReply,
                stepIndex, next, RunStatus.RUNNING, ana.userId(), "Ana", start);
        when(flows.findRun(company, run.id())).thenReturn(Optional.of(run));
        return run;
    }

    @Test
    void rodaAteAEspera_eDepoisTerminaComAsAcoes() {
        FlowStep[] steps = {message("Oi! Tudo bem?"), new FlowStep(Type.WAIT, null, 60, null, null),
                message("Ainda tem interesse?"), new FlowStep(Type.QUEUE, null, null, queue, null), step(Type.RESOLVE)};
        Run first = run(0, start, true, steps);

        List<Message> sent = service.step(company, first.id(), start);
        assertEquals(1, sent.size());
        assertEquals("Oi! Tudo bem?", sent.get(0).getBody());
        assertEquals(MessageOrigin.FLOW, sent.get(0).getOrigin());
        verify(flows).advance(company, first.id(), 2, start.plusMinutes(60));
        verify(inbox, never()).resolve(any(), any(), any(), any());

        Run second = run(2, start.plusMinutes(60), true, steps);
        sent = service.step(company, second.id(), start.plusMinutes(61));
        assertEquals("Ainda tem interesse?", sent.get(0).getBody());
        verify(inbox).moveToQueue(eq(company), eq(conversation.getId()), eq(queue), any());
        verify(inbox).resolve(eq(company), eq(conversation.getId()), any(), any());
        verify(flows).finish(company, second.id(), RunStatus.DONE, null, start.plusMinutes(61));
        verify(events).append(eq(company), eq(conversation.getId()), eq(ConversationEventType.FLOW_FINISHED), any(),
                eq("Boas-vindas"));
    }

    @Test
    void clienteRespondeu_paraSemEnviar() {
        Run run = run(2, start.plusMinutes(60), true, message("a"), new FlowStep(Type.WAIT, null, 60, null, null),
                message("b"));
        when(messages.existsInboundAfter(conversation.getId(), start)).thenReturn(true);

        assertTrue(service.step(company, run.id(), start.plusMinutes(61)).isEmpty());
        verify(messages, never()).save(any());
        verify(flows).finish(company, run.id(), RunStatus.CANCELED, ConversationFlowService.CLIENT_REPLIED,
                start.plusMinutes(61));
    }

    @Test
    void semPararNaResposta_continuaMesmoComResposta() {
        Run run = run(0, start, false, message("a"));
        when(messages.existsInboundAfter(any(), any())).thenReturn(true);
        assertEquals(1, service.step(company, run.id(), start).size());
    }

    @Test
    void janelaFechada_falhaEAvisaNaConversa() {
        Run run = run(0, start, true, message("a"), step(Type.RESOLVE));
        when(window.blocked(any(), any(UUID.class))).thenReturn(Optional.of("Janela de 24h fechada."));

        assertTrue(service.step(company, run.id(), start).isEmpty());
        verify(flows).finish(company, run.id(), RunStatus.FAILED, "Janela de 24h fechada.", start);
        verify(events).append(eq(company), eq(conversation.getId()), eq(ConversationEventType.FLOW_STOPPED), any(),
                contains("Janela de 24h fechada."));
        verify(inbox, never()).resolve(any(), any(), any(), any());
    }

    @Test
    void foraDaHoraOuPegoPorOutroProcesso_naoFazNada() {
        Run run = run(0, start.plusMinutes(5), true, message("a"));
        assertTrue(service.step(company, run.id(), start).isEmpty());
        Run now = run(0, start, true, message("a"));
        when(flows.claim(any(), any(), anyInt(), any())).thenReturn(false);
        assertTrue(service.step(company, now.id(), start).isEmpty());
        verify(messages, never()).save(any());
    }

    @Test
    void mensagemDeCadaPassoTemIdentificadorEstavel() {
        Run run = run(0, start, true, message("a"));
        UUID first = service.step(company, run.id(), start).get(0).getClientMessageId();
        assertEquals(first, service.step(company, run.id(), start).get(0).getClientMessageId());
    }

    @Test
    void iniciar_umPorConversa() {
        UUID flowId = UUID.randomUUID();
        when(flows.find(company, flowId)).thenReturn(Optional.of(
                new FlowResponse(flowId, "Boas-vindas", true, List.of(message("a")))));
        when(flows.insertRun(eq(company), eq(flowId), any())).thenReturn(true, false);

        assertEquals(1, service.start(company, conversation.getId(), flowId, ana).totalSteps());
        verify(events).append(eq(company), eq(conversation.getId()), eq(ConversationEventType.FLOW_STARTED), eq(ana),
                eq("Boas-vindas"));
        assertThrows(OmnichannelConflictException.class,
                () -> service.start(company, conversation.getId(), flowId, ana));
    }

    @Test
    void cadastro_validaCadaPassoELimpaCamposDeOutroTipo() {
        FlowResponse ok = ConversationFlowService.validated(UUID.randomUUID(), new FlowRequest(" Retorno ", true,
                List.of(new FlowStep(Type.MESSAGE, " Oi ", 5, queue, null), step(Type.RETURN_TO_AI))));
        assertEquals("Retorno", ok.name());
        assertEquals(new FlowStep(Type.MESSAGE, "Oi", null, null, null), ok.steps().get(0));

        var e = assertThrows(OmnichannelValidationException.class, () -> ConversationFlowService.validated(
                UUID.randomUUID(), new FlowRequest("X", true,
                        List.of(message("a"), new FlowStep(Type.WAIT, null, 0, null, null)))));
        assertEquals("Passo 2: A espera vai de 1 minuto a 30 dias.", e.getMessage());
        assertThrows(OmnichannelValidationException.class, () -> ConversationFlowService.validated(UUID.randomUUID(),
                new FlowRequest("X", true, List.of(step(Type.ASSIGN)))));
    }
}
