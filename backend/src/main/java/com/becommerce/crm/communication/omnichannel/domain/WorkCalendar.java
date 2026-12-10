package com.becommerce.crm.communication.omnichannel.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Conta tempo só dentro do horário de atendimento. As datas são sempre no horário de
 * Brasília, o fuso em que o sistema grava.
 */
public final class WorkCalendar {

    /** Horas corridas: todo dia, o dia todo. */
    public static final WorkCalendar ALWAYS = new WorkCalendar(null, null, null, null);

    /** Proteção contra calendário sem nenhum dia útil. */
    private static final int MAX_DAYS = 3 * 366;

    private final Set<DayOfWeek> days;
    private final LocalTime start;
    private final LocalTime end;
    private final Predicate<LocalDate> holiday;

    private WorkCalendar(Set<DayOfWeek> days, LocalTime start, LocalTime end, Predicate<LocalDate> holiday) {
        this.days = days;
        this.start = start;
        this.end = end;
        this.holiday = holiday;
    }

    public static WorkCalendar of(Set<DayOfWeek> days, LocalTime start, LocalTime end, Predicate<LocalDate> holiday) {
        if (days.isEmpty() || !start.isBefore(end)) {
            throw new IllegalArgumentException("Horário de atendimento inválido.");
        }
        return new WorkCalendar(Set.copyOf(days), start, end, holiday);
    }

    /** {@code from} mais {@code amount} de tempo útil. */
    public LocalDateTime plus(LocalDateTime from, Duration amount) {
        if (days == null) {
            return from.plus(amount);
        }
        Duration left = amount;
        LocalDate day = from.toLocalDate();
        for (int i = 0; i < MAX_DAYS; i++, day = day.plusDays(1)) {
            if (!isWorkDay(day)) {
                continue;
            }
            LocalDateTime open = later(day.atTime(start), from);
            Duration available = Duration.between(open, day.atTime(end));
            if (available.isNegative() || available.isZero()) {
                continue;
            }
            if (left.compareTo(available) <= 0) {
                return open.plus(left);
            }
            left = left.minus(available);
        }
        return day.atTime(end);
    }

    /** Tempo útil entre dois momentos; zero se {@code to} não vem depois. */
    public Duration between(LocalDateTime from, LocalDateTime to) {
        if (!from.isBefore(to)) {
            return Duration.ZERO;
        }
        if (days == null) {
            return Duration.between(from, to);
        }
        Duration total = Duration.ZERO;
        for (LocalDate day = from.toLocalDate(); !day.isAfter(to.toLocalDate()); day = day.plusDays(1)) {
            if (!isWorkDay(day)) {
                continue;
            }
            LocalDateTime open = later(day.atTime(start), from);
            LocalDateTime close = day.atTime(end).isBefore(to) ? day.atTime(end) : to;
            if (open.isBefore(close)) {
                total = total.plus(Duration.between(open, close));
            }
        }
        return total;
    }

    private boolean isWorkDay(LocalDate day) {
        return days.contains(day.getDayOfWeek()) && !holiday.test(day);
    }

    private static LocalDateTime later(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }
}
