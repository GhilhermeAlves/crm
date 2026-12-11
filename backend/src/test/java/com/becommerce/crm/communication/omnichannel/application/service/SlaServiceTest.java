package com.becommerce.crm.communication.omnichannel.application.service;

import com.becommerce.crm.sales.holiday.application.port.out.HolidayRepository;
import com.becommerce.crm.sales.holiday.domain.CompanyHoliday;
import com.becommerce.crm.sales.scheduling.application.service.HolidayPolicy;
import com.becommerce.crm.communication.omnichannel.application.dto.SlaPolicyDto;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxRealtimePublisher;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelQueueRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.SlaRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.SlaRepository.OpenTicket;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.omnichannel.domain.SlaClock;
import com.becommerce.crm.communication.omnichannel.domain.SlaPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class SlaServiceTest {

    private final SlaRepository repository = mock(SlaRepository.class);
    private final ConversationEventRepository events = mock(ConversationEventRepository.class);
    private final HolidayRepository holidays = mock(HolidayRepository.class);
    private final SlaService service = new SlaService(repository, mock(OmnichannelQueueRepository.class), events,
            new CompanyHolidays(holidays, mock(HolidayPolicy.class)), mock(InboxRealtimePublisher.class));

    private final UUID company = UUID.randomUUID();
    private final UUID conversation = UUID.randomUUID();
    private final UUID sector = UUID.randomUUID();
    /** Quinta-feira, 10h. */
    private final LocalDateTime opened = LocalDateTime.of(2026, 12, 10, 10, 0);

    /** Guarda o relógio como o banco faria. */
    private SlaClock clock = new SlaClock(opened, null, null, 0, SlaClock.Deadlines.NONE, 0, 0);
    private UUID queue;
    private boolean withAssistant;
    private LocalDateTime snoozedUntil;

    private static SlaPolicy policy(UUID queueId, boolean enabled, int attention, int critical, boolean business,
                                    boolean countWithAssistant) {
        return new SlaPolicy(queueId, enabled, attention, critical, null, null, business, LocalTime.of(8, 0),
                LocalTime.of(18, 0), EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), countWithAssistant);
    }

    private void policies(SlaPolicy... policies) {
        when(repository.findPolicies(company)).thenReturn(Arrays.asList(policies));
        when(repository.activeSince(company)).thenReturn(Optional.of(opened.minusDays(1)));
    }

    private OpenTicket ticket() {
        return new OpenTicket(UUID.randomUUID(), conversation, queue, null, "Maria", withAssistant, snoozedUntil,
                clock);
    }

    @BeforeEach
    void data() {
        when(repository.findOpenTickets(any(), any())).thenAnswer(i -> List.of(ticket()));
        when(repository.findOpenTicket(any(), any(), any())).thenAnswer(i -> Optional.of(ticket()));
        doAnswer(i -> {
            clock = i.getArgument(3);
            return true;
        }).when(repository).saveClock(any(), any(), any(), any());
    }

    private List<SlaService.Alert> tick(LocalDateTime now) {
        return service.tick(company, now);
    }

    @Test
    void cadaAvisoSaiUmaVez_eRegistraAHoraEmQueVenceu() {
        policies(policy(null, true, 5, 15, false, false));

        assertTrue(tick(opened.plusMinutes(4)).isEmpty());
        assertEquals(List.of(false), tick(opened.plusMinutes(5)).stream().map(SlaService.Alert::critical).toList());
        assertTrue(tick(opened.plusMinutes(6)).isEmpty());
        assertEquals(List.of(true), tick(opened.plusMinutes(16)).stream().map(SlaService.Alert::critical).toList());
        assertTrue(tick(opened.plusMinutes(17)).isEmpty());

        verify(events).append(company, conversation, ConversationEventType.DEADLINE_ATTENTION, null,
                SlaService.FIRST_RESPONSE, opened.plusMinutes(5));
        verify(events).append(company, conversation, ConversationEventType.DEADLINE_CRITICAL, null,
                SlaService.FIRST_RESPONSE, opened.plusMinutes(15));
        verifyNoMoreInteractions(events);
    }

    @Test
    void jobAtrasado_registraOsDoisNiveis_masAvisaUmaVez() {
        policies(policy(null, true, 5, 15, false, false));
        assertEquals(1, tick(opened.plusHours(3)).size());
        verify(events).append(any(), any(), org.mockito.ArgumentMatchers.eq(ConversationEventType.DEADLINE_ATTENTION),
                any(), any(), any());
        verify(events).append(any(), any(), org.mockito.ArgumentMatchers.eq(ConversationEventType.DEADLINE_CRITICAL),
                any(), any(), any());
    }

    @Test
    void respondidoATempo_naoAvisaDepois() {
        policies(policy(null, true, 5, 15, false, false));
        clock = new SlaClock(opened, opened.plusMinutes(3), null, 0, SlaClock.Deadlines.NONE, 0, 0);
        assertTrue(tick(opened.plusHours(5)).isEmpty());
        assertEquals(0, clock.firstLevel());
    }

    @Test
    void comOAssistente_oPrazoEspera_aMenosQueAPoliticaMandeContar() {
        policies(policy(null, true, 5, 15, false, false));
        withAssistant = true;
        assertTrue(tick(opened).isEmpty());
        assertTrue(tick(opened.plusHours(2)).isEmpty());

        withAssistant = false;
        assertTrue(tick(opened.plusHours(2)).isEmpty());
        assertEquals(opened.plusHours(2).plusMinutes(5), clock.deadlines().firstAttentionAt());

        clock = new SlaClock(opened, null, null, 0, SlaClock.Deadlines.NONE, 0, 0);
        policies(policy(null, true, 5, 15, false, true));
        withAssistant = true;
        assertEquals(1, tick(opened.plusMinutes(20)).size());
    }

    @Test
    void emEspera_oPrazoPara_eVoltaNaHoraMarcada() {
        policies(policy(null, true, 30, 60, false, false));
        snoozedUntil = opened.plusHours(3);
        tick(opened.plusMinutes(10));
        assertEquals(opened.plusMinutes(10), clock.pausedSince());
        assertTrue(tick(opened.plusHours(2)).isEmpty());

        // O job só roda 10 min depois do fim da espera: esses 10 min contam.
        tick(opened.plusHours(3).plusMinutes(10));
        assertNull(clock.pausedSince());
        assertEquals(opened.plusHours(3).plusMinutes(20), clock.deadlines().firstAttentionAt());
    }

    @Test
    void horarioUtil_respeitaFeriadoDaEmpresa() {
        policies(policy(null, true, 30, 60, true, false));
        when(holidays.findByCompanyId(company)).thenReturn(List.of(
                CompanyHoliday.create(company, LocalDate.of(2020, 12, 11), "Aniversário da cidade", true, true)));
        clock = new SlaClock(opened.withHour(17).withMinute(45), null, null, 0, SlaClock.Deadlines.NONE, 0, 0);

        tick(opened.withHour(17).withMinute(50));
        // Sexta 11 é feriado e depois vem o fim de semana.
        assertEquals(LocalDateTime.of(2026, 12, 14, 8, 15), clock.deadlines().firstAttentionAt());
    }

    @Test
    void setorTemPrazoProprio_ouDispensaPrazo() {
        queue = sector;
        policies(policy(null, true, 5, 15, false, false), policy(sector, true, 60, 90, false, false));
        tick(opened);
        assertEquals(opened.plusMinutes(60), clock.deadlines().firstAttentionAt());

        policies(policy(null, true, 5, 15, false, false), policy(sector, false, 60, 90, false, false));
        assertTrue(tick(opened.plusDays(1)).isEmpty());
        assertEquals(SlaClock.Deadlines.NONE, clock.deadlines());
    }

    @Test
    void protocoloAnteriorAoPrazo_naoNasceAtrasado() {
        policies(policy(null, true, 5, 15, false, false));
        when(repository.activeSince(company)).thenReturn(Optional.of(opened.plusMinutes(1)));
        assertTrue(tick(opened.plusDays(3)).isEmpty());
        assertEquals(SlaClock.Deadlines.NONE, clock.deadlines());
    }

    @Test
    void mudancaNaConversa_acertaORelogioSemAvisar() {
        policies(policy(null, true, 5, 15, false, false));
        Conversation c = Conversation.create(company, UUID.randomUUID(), null, "+5511999998888");
        c.accept(UUID.randomUUID());
        service.conversationChanged(c, opened.plusHours(1));

        assertEquals(opened.plusMinutes(5), clock.deadlines().firstAttentionAt());
        assertEquals(0, clock.firstLevel());
        verify(events, never()).append(any(), any(), any(), any(), any(), any());
        assertEquals(1, tick(opened.plusHours(1)).size());
    }

    @Test
    void semPoliticaLigada_naoFazNada() {
        policies(policy(null, false, 5, 15, false, false));
        assertTrue(tick(opened.plusDays(1)).isEmpty());
        verify(repository, never()).findOpenTickets(any(), any());
    }

    @Test
    void politicaInvalida_eRecusada() {
        LocalTime eight = LocalTime.of(8, 0);
        LocalTime six = LocalTime.of(18, 0);
        List<SlaPolicyDto> invalid = List.of(
                new SlaPolicyDto(null, true, null, null, null, null, true, eight, six, List.of(1), false),
                new SlaPolicyDto(null, true, 15, 5, null, null, true, eight, six, List.of(1), false),
                new SlaPolicyDto(null, true, 5, null, null, null, true, eight, six, List.of(1), false),
                new SlaPolicyDto(null, true, 5, 15, null, null, true, six, eight, List.of(1), false),
                new SlaPolicyDto(null, true, 5, 15, null, null, true, eight, six, List.of(), false),
                new SlaPolicyDto(null, true, 5, 15, null, null, true, eight, six, List.of(8), false));
        for (SlaPolicyDto dto : invalid) {
            assertThrows(OmnichannelValidationException.class, () -> service.save(company, dto));
        }
        verify(repository, never()).savePolicy(any(), any(), any());
    }
}
