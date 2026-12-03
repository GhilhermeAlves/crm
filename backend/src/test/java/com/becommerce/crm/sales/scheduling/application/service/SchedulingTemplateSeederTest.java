package com.becommerce.crm.sales.scheduling.application.service;

import com.becommerce.crm.sales.scheduling.application.port.out.AppointmentTypeRepository;
import com.becommerce.crm.sales.scheduling.application.port.out.AvailabilityRepository;
import com.becommerce.crm.sales.scheduling.domain.AppointmentType;
import com.becommerce.crm.sales.scheduling.domain.AvailabilityWindow;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SchedulingTemplateSeederTest {

    private final UUID companyId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final AppointmentTypeRepository types = mock(AppointmentTypeRepository.class);
    private final AvailabilityRepository availability = mock(AvailabilityRepository.class);
    private final SchedulingTemplateSeeder seeder = new SchedulingTemplateSeeder(types, availability);

    @Test
    @SuppressWarnings("unchecked")
    void empresaNovaGanhaAvaliacaoComCriadorEHorarioSegASex() {
        when(types.findByCompanyId(companyId)).thenReturn(List.of());
        when(availability.findWindowsByUserId(companyId, userId)).thenReturn(List.of());

        seeder.seedDefaults(companyId, userId);

        ArgumentCaptor<AppointmentType> type = ArgumentCaptor.forClass(AppointmentType.class);
        verify(types).save(type.capture());
        assertEquals("Avaliação", type.getValue().getName());
        assertTrue(type.getValue().isActive());
        assertEquals(List.of(userId), type.getValue().getHostIds());

        ArgumentCaptor<List<AvailabilityWindow>> windows = ArgumentCaptor.forClass(List.class);
        verify(availability).replaceWindows(eq(companyId), eq(userId), windows.capture());
        assertEquals(5, windows.getValue().size());
        assertTrue(windows.getValue().stream().noneMatch(w -> w.weekday() == DayOfWeek.SATURDAY
                || w.weekday() == DayOfWeek.SUNDAY));
        assertTrue(windows.getValue().stream().allMatch(w -> w.start().equals(LocalTime.of(8, 0))
                && w.end().equals(LocalTime.of(18, 0))));
    }

    @Test
    void naoSobrescreveTiposNemHorariosExistentes() {
        when(types.findByCompanyId(companyId)).thenReturn(List.of(mock(AppointmentType.class)));
        when(availability.findWindowsByUserId(companyId, userId)).thenReturn(List.of(
                new AvailabilityWindow(UUID.randomUUID(), companyId, userId, DayOfWeek.MONDAY,
                        LocalTime.of(9, 0), LocalTime.of(12, 0))));

        seeder.seedDefaults(companyId, userId);

        verify(types, never()).save(any());
        verify(availability, never()).replaceWindows(any(), any(), anyList());
    }
}
