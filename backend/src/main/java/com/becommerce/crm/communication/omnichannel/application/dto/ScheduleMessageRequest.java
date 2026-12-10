package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.SendSchedule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** {@code at}: horário de Brasília, sem fuso. */
public record ScheduleMessageRequest(
        @NotBlank(message = "Escreva a mensagem.") @Size(max = 4096, message = "A mensagem é muito longa.") String body,
        @NotNull(message = "Informe quando enviar.") LocalDateTime at,
        @NotNull(message = "Informe a repetição.") SendSchedule.Recurrence recurrence,
        @NotNull(message = "Informe a regra de feriado.") SendSchedule.HolidayRule holidayRule) {
}
