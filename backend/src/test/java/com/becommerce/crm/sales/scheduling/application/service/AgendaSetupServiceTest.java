package com.becommerce.crm.sales.scheduling.application.service;

import com.becommerce.crm.analytics.audit.application.service.TenantAuditRecorder;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaSetupRequest;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaSetupRequest.Period;
import com.becommerce.crm.sales.scheduling.application.dto.AgendaStatusResponse.Missing;
import com.becommerce.crm.sales.scheduling.application.port.out.AgendaStatusRepository;
import com.becommerce.crm.sales.scheduling.application.port.out.AgendaStatusRepository.Status;
import com.becommerce.crm.sales.scheduling.application.port.out.AppointmentTypeRepository;
import com.becommerce.crm.sales.scheduling.application.port.out.AvailabilityRepository;
import com.becommerce.crm.sales.scheduling.domain.AppointmentType;
import com.becommerce.crm.sales.scheduling.domain.AvailabilityWindow;
import com.becommerce.crm.sales.scheduling.domain.exception.SchedulingValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgendaSetupServiceTest {

    private final AgendaStatusRepository status = mock(AgendaStatusRepository.class);
    private final AppointmentTypeRepository types = mock(AppointmentTypeRepository.class);
    private final AvailabilityRepository availability = mock(AvailabilityRepository.class);
    private final InboxAgentRepository people = mock(InboxAgentRepository.class);
    private final AgendaSetupService service = new AgendaSetupService(status, types, availability, people,
            mock(TenantAuditRecorder.class));
    private final UUID company = UUID.randomUUID();
    private final UUID ana = UUID.randomUUID();
    private final UUID bruno = UUID.randomUUID();
    private final Period morning = new Period(LocalTime.of(8, 0), LocalTime.of(12, 0));
    private final Period afternoon = new Period(LocalTime.of(14, 0), LocalTime.of(18, 0));

    @BeforeEach
    void setUp() {
        when(people.findActive(company)).thenReturn(List.of(new AgentOption(ana, "Ana"),
                new AgentOption(bruno, "Bruno")));
        when(status.find(company)).thenReturn(new Status(true, true, true, false));
        when(types.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private AgendaSetupRequest request(Set<UUID> hosts, String name, List<Period> periods) {
        return new AgendaSetupRequest(hosts, name, 45, Set.of(1, 3), periods);
    }

    @Test
    void dizOQueFalta_eAgendaEmUsoContaComoPronta() {
        when(status.find(company)).thenReturn(new Status(false, false, false, false),
                new Status(true, true, false, false), new Status(true, false, false, true));
        var empty = service.status(company);
        assertFalse(empty.configured());
        assertEquals(List.of(Missing.PROFESSIONALS, Missing.TYPES, Missing.HOURS), empty.missing());
        assertEquals(List.of(Missing.HOURS), service.status(company).missing());
        assertTrue(service.status(company).configured());
    }

    @Test
    void criaOTipoEOsHorarios() {
        service.setup(company, request(Set.of(ana), "Avaliação Clínica", List.of(afternoon, morning)));

        ArgumentCaptor<AppointmentType> type = ArgumentCaptor.forClass(AppointmentType.class);
        verify(types).save(type.capture());
        assertEquals("avaliacao-clinica", type.getValue().getSlug());
        assertEquals(45, type.getValue().getDurationMinutes());
        assertEquals(List.of(ana), type.getValue().getHostIds());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AvailabilityWindow>> windows = ArgumentCaptor.forClass(List.class);
        verify(availability).replaceWindows(eq(company), eq(ana), windows.capture());
        assertEquals(4, windows.getValue().size());
        assertEquals(LocalTime.of(8, 0), windows.getValue().get(0).start());
    }

    @Test
    void repetirNaoDuplica_eMantemQuemJaTemHorario() {
        AppointmentType existing = AppointmentType.create(company, "Avaliação", "avaliacao", "Texto", 30, 5, 0, 2,
                60, 30, "#112233", null, null, null, List.of(bruno));
        when(types.findByCompanyId(company)).thenReturn(List.of(existing));
        when(availability.findWindowsByUserId(company, ana)).thenReturn(List.of(mock(AvailabilityWindow.class)));

        service.setup(company, request(Set.of(ana), " avaliação ", List.of(morning)));
        service.setup(company, request(Set.of(ana), "Avaliacao", List.of(morning)));

        verify(types, times(2)).save(existing);
        assertEquals(List.of(bruno, ana), existing.getHostIds());
        assertEquals("Texto", existing.getDescription());
        assertEquals(5, existing.getBufferBeforeMinutes());
        verify(availability, never()).replaceWindows(any(), any(), any());
    }

    @Test
    void recusaPessoaDeForaEHorariosInvalidos_semGravarNada() {
        assertThrows(SchedulingValidationException.class, () -> service.setup(company,
                request(Set.of(ana, UUID.randomUUID()), "Avaliação", List.of(morning))));
        assertThrows(SchedulingValidationException.class, () -> service.setup(company,
                request(Set.of(ana), "Avaliação", List.of(new Period(LocalTime.NOON, LocalTime.NOON)))));
        assertThrows(SchedulingValidationException.class, () -> service.setup(company, request(Set.of(ana),
                "Avaliação", List.of(morning, new Period(LocalTime.of(11, 0), LocalTime.of(15, 0))))));
        verify(types, never()).save(any());
        verify(availability, never()).replaceWindows(any(), any(), any());
    }
}
