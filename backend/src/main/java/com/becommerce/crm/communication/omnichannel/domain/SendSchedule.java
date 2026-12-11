package com.becommerce.crm.communication.omnichannel.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Quando uma mensagem programada sai. Cada ocorrência é contada a partir do início, e não
 * da anterior: "todo mês, dia 31" sai em 28 de fevereiro e volta a 31 de março.
 */
public record SendSchedule(LocalDateTime startAt, Recurrence recurrence, HolidayRule holidayRule) {

    public enum Recurrence { ONCE, DAILY, WEEKLY, MONTHLY }

    /** O que fazer quando cai em feriado. */
    public enum HolidayRule { SEND, NEXT_WORKDAY, SKIP }

    public record Run(int occurrence, LocalDateTime at) {
    }

    /** Proteção: mais de 10 anos de ocorrências diárias. */
    private static final int MAX_STEPS = 4000;

    /** Primeira saída, da ocorrência {@code from} em diante, que fica depois de {@code after}. */
    public Optional<Run> next(int from, LocalDateTime after, Predicate<LocalDate> holiday) {
        if (recurrence == Recurrence.ONCE && from > 0) {
            return Optional.empty();
        }
        for (int n = from; n < from + MAX_STEPS; n++) {
            LocalDateTime at = adjust(nominal(n), holiday);
            if (at != null && at.isAfter(after)) {
                return Optional.of(new Run(n, at));
            }
            if (recurrence == Recurrence.ONCE) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private LocalDateTime nominal(int n) {
        return switch (recurrence) {
            case ONCE -> startAt;
            case DAILY -> startAt.plusDays(n);
            case WEEKLY -> startAt.plusWeeks(n);
            case MONTHLY -> startAt.plusMonths(n);
        };
    }

    /** {@code null} = não sai. */
    private LocalDateTime adjust(LocalDateTime at, Predicate<LocalDate> holiday) {
        if (holidayRule == HolidayRule.SEND || !holiday.test(at.toLocalDate())) {
            return at;
        }
        if (holidayRule == HolidayRule.SKIP) {
            return null;
        }
        LocalDateTime day = at.plusDays(1);
        while (holiday.test(day.toLocalDate()) || day.getDayOfWeek() == DayOfWeek.SATURDAY
                || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        return day;
    }
}
