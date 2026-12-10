package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ScheduleMessageRequest;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelChannelRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository.Scheduled;
import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository.Status;
import com.becommerce.crm.communication.omnichannel.domain.Channel;
import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.MessageOrigin;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelConflictException;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule.HolidayRule;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule.Recurrence;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduledMessageServiceTest {

    private final ScheduledMessageRepository schedules = mock(ScheduledMessageRepository.class);
    private final OmnichannelConversationRepository conversations = mock(OmnichannelConversationRepository.class);
    private final OmnichannelChannelRepository channels = mock(OmnichannelChannelRepository.class);
    private final OmnichannelMessageRepository messages = mock(OmnichannelMessageRepository.class);
    private final MessageWindowPolicy window = mock(MessageWindowPolicy.class);
    private final CompanyHolidays holidays = mock(CompanyHolidays.class);
    private final ScheduledMessageService service = new ScheduledMessageService(schedules, conversations, channels,
            messages, mock(ConversationEventRepository.class), window, holidays, mock(InboxRealtimePublisher.class));

    private final UUID company = UUID.randomUUID();
    private final Actor ana = new Actor(UUID.randomUUID(), "Ana");
    private final Conversation conversation = Conversation.create(company, UUID.randomUUID(), null, "+5511999998888");
    private final LocalDateTime due = LocalDateTime.of(2026, 12, 10, 9, 0);

    @BeforeEach
    void data() {
        when(conversations.findById(conversation.getId())).thenReturn(Optional.of(conversation));
        when(channels.findById(any())).thenReturn(Optional.of(Channel.reconstitute(conversation.getChannelId(),
                company, ChannelType.WHATSAPP, ChannelProvider.META_CLOUD, "Comercial", ChannelStatus.ACTIVE, "1",
                null, null, due, due)));
        when(holidays.of(company)).thenReturn(d -> false);
        when(window.blocked(any(), any(UUID.class))).thenReturn(Optional.empty());
        when(schedules.advance(any(), any(), any(), any(), any(), any())).thenReturn(true);
        when(messages.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private Scheduled scheduled(Recurrence recurrence) {
        Scheduled s = new Scheduled(UUID.randomUUID(), conversation.getId(), "Oi!",
                new SendSchedule(due, recurrence, HolidayRule.SEND), 0, due, Status.ACTIVE, null, ana.userId(), "Ana");
        when(schedules.find(company, s.id())).thenReturn(Optional.of(s));
        return s;
    }

    @Test
    void naHora_gravaAMensagemEEncerra() {
        Scheduled s = scheduled(Recurrence.ONCE);
        assertTrue(service.run(company, s.id(), due.minusSeconds(1)).isEmpty());
        var message = service.run(company, s.id(), due.plusSeconds(10)).orElseThrow().message();
        assertEquals("Oi!", message.getBody());
        assertEquals(MessageOrigin.FLOW, message.getOrigin());
        verify(schedules).advance(company, s, null, Status.DONE, null, due.plusSeconds(10));
    }

    @Test
    void doisJobsAoMesmoTempo_soUmEnvia() {
        Scheduled s = scheduled(Recurrence.DAILY);
        when(schedules.advance(any(), any(), any(), any(), any(), any())).thenReturn(true, false);
        assertTrue(service.run(company, s.id(), due).isPresent());
        assertTrue(service.run(company, s.id(), due).isEmpty());
        verify(messages).save(any());
    }

    @Test
    void cadaOcorrenciaTemUmIdentificadorEstavel() {
        Scheduled s = scheduled(Recurrence.DAILY);
        UUID first = service.run(company, s.id(), due).orElseThrow().message().getClientMessageId();
        assertEquals(first, service.run(company, s.id(), due).orElseThrow().message().getClientMessageId());
        when(schedules.find(company, s.id())).thenReturn(Optional.of(new Scheduled(s.id(), s.conversationId(),
                s.body(), s.schedule(), 1, due.plusDays(1), Status.ACTIVE, null, ana.userId(), "Ana")));
        assertNotEquals(first, service.run(company, s.id(), due.plusDays(1)).orElseThrow().message()
                .getClientMessageId());
    }

    @Test
    void janelaFechadaNaHora_naoEnviaEAvisaQuemProgramou() {
        Scheduled s = scheduled(Recurrence.DAILY);
        when(window.blocked(any(), any(UUID.class))).thenReturn(Optional.of("fechada"));
        var outcome = service.run(company, s.id(), due).orElseThrow();
        assertNull(outcome.message());
        assertEquals(ana.userId(), outcome.notifyUserId());
        verify(messages, never()).save(any());
        // A repetição continua: amanhã a janela pode estar aberta.
        verify(schedules).advance(company, s, new SendSchedule.Run(1, due.plusDays(1)), Status.ACTIVE, "fechada", due);
    }

    @Test
    void servidorFicouParado_naoEnviaForaDeHora() {
        Scheduled s = scheduled(Recurrence.ONCE);
        assertEquals(ScheduledMessageService.LATE,
                service.run(company, s.id(), due.plusHours(3)).orElseThrow().failure());
        verify(schedules).advance(eq(company), eq(s), eq(null), eq(Status.FAILED), any(), any());
    }

    @Test
    void programar_recusaPassadoELimite() {
        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);
        ScheduleMessageRequest past = new ScheduleMessageRequest("Oi", LocalDateTime.now().minusMinutes(1),
                Recurrence.ONCE, HolidayRule.SEND);
        ScheduleMessageRequest valid = new ScheduleMessageRequest(" Oi ", tomorrow, Recurrence.ONCE, HolidayRule.SEND);
        assertThrows(OmnichannelValidationException.class,
                () -> service.create(company, conversation.getId(), past, ana));
        var full = Collections.nCopies(20, scheduled(Recurrence.ONCE));
        when(schedules.findVisible(company, conversation.getId())).thenReturn(full);
        assertThrows(OmnichannelConflictException.class,
                () -> service.create(company, conversation.getId(), valid, ana));
        when(schedules.findVisible(company, conversation.getId())).thenReturn(Collections.emptyList());
        var created = service.create(company, conversation.getId(), valid, ana);
        assertEquals(tomorrow, created.nextRunAt());
        assertEquals("Oi", created.body());
    }
}
