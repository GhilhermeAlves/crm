package com.becommerce.crm.automation.ai.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** Pedido de snooze de um insight (horas a partir de agora). */
public record AiInsightSnoozeRequest(
        @Min(1) @Max(168) Integer hours) {

    public int hoursOrDefault() {
        return hours != null ? hours : 4;
    }
}
