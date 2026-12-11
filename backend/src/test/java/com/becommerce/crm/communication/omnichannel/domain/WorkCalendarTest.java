package com.becommerce.crm.communication.omnichannel.domain;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WorkCalendarTest {

    /** Segunda a sexta, 8h às 18h; feriado na sexta 25/12/2026. */
    private final WorkCalendar clinic = WorkCalendar.of(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            LocalTime.of(8, 0), LocalTime.of(18, 0), LocalDate.of(2026, 12, 25)::equals);

    private static LocalDateTime at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute);
    }

    @Test
    void contaSoNoHorarioDeAtendimento() {
        // 10/12/2026 é quinta.
        assertEquals(at(10, 10, 30), clinic.plus(at(10, 10, 0), Duration.ofMinutes(30)));
        assertEquals(at(10, 8, 30), clinic.plus(at(10, 5, 0), Duration.ofMinutes(30)));
        // Vira o dia.
        assertEquals(at(11, 8, 20), clinic.plus(at(10, 17, 50), Duration.ofMinutes(30)));
        assertEquals(at(11, 8, 30), clinic.plus(at(10, 23, 0), Duration.ofMinutes(30)));
        // Exatamente até o fim do expediente, sem pular para o dia seguinte.
        assertEquals(at(10, 18, 0), clinic.plus(at(10, 17, 30), Duration.ofMinutes(30)));
    }

    @Test
    void pulaFimDeSemanaEFeriado() {
        assertEquals(at(14, 8, 20), clinic.plus(at(11, 17, 50), Duration.ofMinutes(30)));
        // Quinta 24 à tarde -> feriado na sexta -> segunda 28.
        assertEquals(at(28, 8, 20), clinic.plus(at(24, 17, 50), Duration.ofMinutes(30)));
    }

    @Test
    void tempoUtilEntreDoisMomentos() {
        assertEquals(Duration.ofMinutes(30), clinic.between(at(10, 17, 50), at(11, 8, 20)));
        assertEquals(Duration.ofHours(10), clinic.between(at(24, 0, 0), at(28, 8, 0)));
        assertEquals(Duration.ZERO, clinic.between(at(12, 9, 0), at(13, 20, 0)));
        assertEquals(Duration.ZERO, clinic.between(at(11, 9, 0), at(10, 9, 0)));
    }

    @Test
    void horasCorridas() {
        assertEquals(at(13, 0, 10), WorkCalendar.ALWAYS.plus(at(12, 23, 50), Duration.ofMinutes(20)));
        assertEquals(Duration.ofMinutes(20), WorkCalendar.ALWAYS.between(at(12, 23, 50), at(13, 0, 10)));
    }
}
