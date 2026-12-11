package com.becommerce.crm.sales.scheduling.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Respostas do assistente: quem atende, o que se marca e os horários de cada dia escolhido. */
public record AgendaSetupRequest(
        @NotEmpty(message = "Escolha quem atende.") @Size(max = 100) Set<@NotNull UUID> hostIds,
        @NotBlank(message = "Informe o que se marca.") @Size(max = 120) String typeName,
        @Min(5) @Max(480) int durationMinutes,
        @NotEmpty(message = "Escolha os dias de atendimento.")
        Set<@NotNull @Min(1) @Max(7) Integer> weekdays,
        @NotEmpty(message = "Informe os horários.") @Size(max = 4) List<@NotNull Period> periods
) {
    public record Period(LocalTime start, LocalTime end) {
    }
}
