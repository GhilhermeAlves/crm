package com.becommerce.crm.communication.omnichannel.domain;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Relógio de um protocolo. Guarda quanto tempo ficou parado e, a partir da abertura, diz
 * quando cada limite vence. Sempre recalculado do zero: mudar a política só muda a conta.
 */
public record SlaClock(LocalDateTime openedAt, LocalDateTime firstRespondedAt,
                       LocalDateTime pausedSince, long pausedSeconds, Deadlines deadlines,
                       int firstLevel, int resolutionLevel) {

    public static final int ON_TIME = 0;
    public static final int ATTENTION = 1;
    public static final int CRITICAL = 2;

    /** Nulos quando a política não tem aquele alvo. */
    public record Deadlines(LocalDateTime firstAttentionAt, LocalDateTime firstCriticalAt,
                            LocalDateTime resolutionAttentionAt, LocalDateTime resolutionCriticalAt) {

        public static final Deadlines NONE = new Deadlines(null, null, null, null);
    }

    /** Sem prazo: política desligada ou protocolo anterior a ela. */
    public SlaClock withoutDeadlines() {
        return new SlaClock(openedAt, firstRespondedAt, null, pausedSeconds, Deadlines.NONE, firstLevel,
                resolutionLevel);
    }

    /**
     * Para ou volta a contar e refaz os limites.
     *
     * @param resumedAt quando a contagem voltou, se {@code paused} for falso e ela estava parada
     */
    public SlaClock advance(SlaPolicy policy, WorkCalendar calendar, boolean paused, LocalDateTime resumedAt,
                            LocalDateTime now) {
        LocalDateTime since = pausedSince;
        long seconds = pausedSeconds;
        if (paused && since == null) {
            since = now.isBefore(openedAt) ? openedAt : now;
        } else if (!paused && since != null) {
            seconds += calendar.between(since, resumedAt).toSeconds();
            since = null;
        }
        Deadlines next = new Deadlines(
                due(calendar, policy.firstAttentionMinutes(), seconds),
                due(calendar, policy.firstCriticalMinutes(), seconds),
                due(calendar, policy.resolutionAttentionMinutes(), seconds),
                due(calendar, policy.resolutionCriticalMinutes(), seconds));
        // Parado, o nível fica como está. Nunca volta atrás: cada aviso sai uma vez.
        LocalDateTime answered = firstRespondedAt != null ? firstRespondedAt : now;
        int first = since != null && firstRespondedAt == null ? firstLevel
                : Math.max(firstLevel, level(next.firstAttentionAt(), next.firstCriticalAt(), answered));
        int resolution = since != null ? resolutionLevel
                : Math.max(resolutionLevel, level(next.resolutionAttentionAt(), next.resolutionCriticalAt(), now));
        return new SlaClock(openedAt, firstRespondedAt, since, seconds, next, first, resolution);
    }

    private LocalDateTime due(WorkCalendar calendar, Integer minutes, long extraSeconds) {
        return minutes == null ? null
                : calendar.plus(openedAt, Duration.ofMinutes(minutes).plusSeconds(extraSeconds));
    }

    private static int level(LocalDateTime attentionAt, LocalDateTime criticalAt, LocalDateTime at) {
        if (criticalAt != null && !at.isBefore(criticalAt)) {
            return CRITICAL;
        }
        return attentionAt != null && !at.isBefore(attentionAt) ? ATTENTION : ON_TIME;
    }
}
