package com.becommerce.crm.communication.omnichannel.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;
import java.util.UUID;

/**
 * Prazos de um setor ou, com {@code queueId} nulo, o padrão da empresa. Cada alvo tem os
 * dois limites ou nenhum. {@code countWithAssistant}: o prazo corre também enquanto a
 * conversa está com o assistente.
 */
public record SlaPolicy(UUID queueId, boolean enabled,
                        Integer firstAttentionMinutes, Integer firstCriticalMinutes,
                        Integer resolutionAttentionMinutes, Integer resolutionCriticalMinutes,
                        boolean businessHours, LocalTime workStart, LocalTime workEnd, Set<DayOfWeek> workDays,
                        boolean countWithAssistant) {
}
