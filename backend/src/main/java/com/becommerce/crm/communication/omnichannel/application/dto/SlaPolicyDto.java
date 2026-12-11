package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.OmnichannelValidationException;
import com.becommerce.crm.communication.omnichannel.domain.SlaPolicy;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Política de prazos na API. {@code workDays}: 1 = segunda … 7 = domingo. */
public record SlaPolicyDto(UUID queueId, boolean enabled,
                           Integer firstAttentionMinutes, Integer firstCriticalMinutes,
                           Integer resolutionAttentionMinutes, Integer resolutionCriticalMinutes,
                           boolean businessHours,
                           @NotNull(message = "Informe o início do atendimento.")
                           @JsonFormat(pattern = "HH:mm") LocalTime workStart,
                           @NotNull(message = "Informe o fim do atendimento.")
                           @JsonFormat(pattern = "HH:mm") LocalTime workEnd,
                           @NotNull(message = "Informe os dias de atendimento.") List<@NotNull Integer> workDays,
                           boolean countWithAssistant) {

    private static final int MAX_MINUTES = 90 * 24 * 60;

    public static SlaPolicyDto of(SlaPolicy p) {
        return new SlaPolicyDto(p.queueId(), p.enabled(), p.firstAttentionMinutes(), p.firstCriticalMinutes(),
                p.resolutionAttentionMinutes(), p.resolutionCriticalMinutes(), p.businessHours(), p.workStart(),
                p.workEnd(), p.workDays().stream().map(DayOfWeek::getValue).sorted().toList(),
                p.countWithAssistant());
    }

    public SlaPolicy toPolicy() {
        boolean first = checkTarget("Tempo até responder", firstAttentionMinutes, firstCriticalMinutes);
        boolean resolution = checkTarget("Tempo de atendimento", resolutionAttentionMinutes,
                resolutionCriticalMinutes);
        if (enabled && !first && !resolution) {
            throw new OmnichannelValidationException("Informe ao menos um prazo.");
        }
        if (workDays.isEmpty() || workDays.stream().anyMatch(d -> d < 1 || d > 7)) {
            throw new OmnichannelValidationException("Escolha ao menos um dia de atendimento.");
        }
        if (!workStart.isBefore(workEnd)) {
            throw new OmnichannelValidationException("O fim do atendimento precisa ser depois do início.");
        }
        return new SlaPolicy(queueId, enabled, firstAttentionMinutes, firstCriticalMinutes,
                resolutionAttentionMinutes, resolutionCriticalMinutes, businessHours, workStart, workEnd,
                workDays.stream().map(DayOfWeek::of).collect(Collectors.toSet()), countWithAssistant);
    }

    /** {@code false} quando o alvo não é usado. */
    private static boolean checkTarget(String name, Integer attention, Integer critical) {
        if (attention == null && critical == null) {
            return false;
        }
        if (attention == null || critical == null || attention < 1 || attention >= critical
                || critical > MAX_MINUTES) {
            throw new OmnichannelValidationException(name
                    + ": informe os dois limites, com o de atenção menor que o crítico (até 90 dias).");
        }
        return true;
    }
}
