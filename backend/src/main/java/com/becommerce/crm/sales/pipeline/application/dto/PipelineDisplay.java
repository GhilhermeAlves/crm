package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Como o pipeline aparece. {@code kind}: SALES tem valor, ganho e perda; MANAGEMENT não mostra valor.
 * Nomes nulos usam o padrão ("negócio", "Ganho", "Perdido").
 */
public record PipelineDisplay(
        @Size(max = 60, message = "O grupo deve ter no máximo 60 caracteres.")
        String groupName,
        @NotNull(message = "Informe o tipo do pipeline.")
        @Pattern(regexp = "SALES|MANAGEMENT", message = "Tipo de pipeline inválido.")
        String kind,
        @Size(max = 30, message = "O nome do item deve ter no máximo 30 caracteres.")
        String itemLabel,
        @Size(max = 30, message = "O plural do item deve ter no máximo 30 caracteres.")
        String itemPlural,
        boolean showWon,
        @Size(max = 40, message = "O nome da coluna de ganho deve ter no máximo 40 caracteres.")
        String wonName,
        @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Cor inválida.")
        String wonColor,
        boolean showLost,
        @Size(max = 40, message = "O nome da coluna de perda deve ter no máximo 40 caracteres.")
        String lostName,
        @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Cor inválida.")
        String lostColor) {

    public static final PipelineDisplay DEFAULT =
            new PipelineDisplay(null, "SALES", null, null, true, null, null, true, null, null);

    /** Textos sem espaços nas pontas; vazio vira nulo (padrão). */
    public PipelineDisplay clean() {
        return new PipelineDisplay(blank(groupName), kind, blank(itemLabel), blank(itemPlural), showWon,
                blank(wonName), wonColor, showLost, blank(lostName), lostColor);
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
