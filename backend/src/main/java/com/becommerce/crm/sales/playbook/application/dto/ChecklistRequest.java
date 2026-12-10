package com.becommerce.crm.sales.playbook.application.dto;

import jakarta.validation.constraints.NotNull;

public record ChecklistRequest(@NotNull(message = "Informe se o passo foi cumprido.") Boolean done) {
}
