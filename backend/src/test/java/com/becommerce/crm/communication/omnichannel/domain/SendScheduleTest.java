package com.becommerce.crm.communication.omnichannel.domain;

import com.becommerce.crm.communication.omnichannel.domain.SendSchedule.HolidayRule;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule.Recurrence;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule.Run;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SendScheduleTest {

    private static final Predicate<LocalDate> NO_HOLIDAY = d -> false;
    /** Sexta-feira. */
    private static final LocalDate CHRISTMAS = LocalDate.of(2026, 12, 25);

    private static List<LocalDate> first(int count, LocalDateTime start, Recurrence recurrence, HolidayRule rule,
                                         Predicate<LocalDate> holiday) {
        SendSchedule schedule = new SendSchedule(start, recurrence, rule);
        List<LocalDate> dates = new ArrayList<>();
        int from = 0;
        LocalDateTime after = start.minusMinutes(1);
        while (dates.size() < count) {
            Run run = schedule.next(from, after, holiday).orElseThrow();
            assertEquals(start.toLocalTime(), run.at().toLocalTime());
            dates.add(run.at().toLocalDate());
            from = run.occurrence() + 1;
            after = run.at();
        }
        return dates;
    }

    @Test
    void todoMesDia31_usaOUltimoDia_eVoltaAo31() {
        assertEquals(List.of(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28),
                        LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30), LocalDate.of(2027, 5, 31)),
                first(6, LocalDateTime.of(2026, 12, 31, 9, 0), Recurrence.MONTHLY, HolidayRule.SEND, NO_HOLIDAY));
    }

    @Test
    void feriado_vaiParaOProximoDiaUtil_semRepetirODiaSeguinte() {
        // Sexta é feriado e vai para segunda. Sábado e domingo já passaram, e segunda sai uma vez só.
        assertEquals(List.of(CHRISTMAS.minusDays(1), LocalDate.of(2026, 12, 28), LocalDate.of(2026, 12, 29)),
                first(3, CHRISTMAS.minusDays(1).atTime(9, 0), Recurrence.DAILY, HolidayRule.NEXT_WORKDAY,
                        CHRISTMAS::equals));
        assertEquals(List.of(LocalDate.of(2026, 12, 28)),
                first(1, CHRISTMAS.atTime(9, 0), Recurrence.ONCE, HolidayRule.NEXT_WORKDAY, CHRISTMAS::equals));
    }

    @Test
    void feriado_naoEnviar_pulaAOcorrencia() {
        assertEquals(List.of(CHRISTMAS.minusWeeks(1), CHRISTMAS.plusWeeks(1)),
                first(2, CHRISTMAS.minusWeeks(1).atTime(9, 0), Recurrence.WEEKLY, HolidayRule.SKIP,
                        CHRISTMAS::equals));
        assertTrue(new SendSchedule(CHRISTMAS.atTime(9, 0), Recurrence.ONCE, HolidayRule.SKIP)
                .next(0, CHRISTMAS.minusDays(1).atTime(9, 0), CHRISTMAS::equals).isEmpty());
    }

    @Test
    void umaVez_naoTemProxima_eServidorParadoNaoAcumula() {
        LocalDateTime start = LocalDateTime.of(2026, 12, 10, 9, 0);
        assertTrue(new SendSchedule(start, Recurrence.ONCE, HolidayRule.SEND).next(1, start, NO_HOLIDAY).isEmpty());
        assertEquals(new Run(5, start.plusDays(5)), new SendSchedule(start, Recurrence.DAILY, HolidayRule.SEND)
                .next(1, start.plusDays(4).plusHours(1), NO_HOLIDAY).orElseThrow());
    }
}
