package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/**
 * Configuração do funil, gravada por inteiro. As etapas vêm na ordem do quadro.
 * {@code staleDays}: dias para o selo de parado; nulo na etapa usa o do funil e zero desliga.
 */
public record PipelineSettings(
        @NotBlank(message = "Informe o nome do funil.")
        @Size(max = 100, message = "O nome do funil deve ter no máximo 100 caracteres.")
        String name,
        @Min(value = 0, message = "Dias para parado deve ser de 0 a 365.")
        @Max(value = 365, message = "Dias para parado deve ser de 0 a 365.")
        Integer staleDays,
        @NotNull(message = "Informe as etapas do funil.")
        @Valid
        List<@NotNull(message = "Etapa inválida.") @Valid StageSettings> stages) {

    /** Sem {@code id}, a etapa é criada. */
    public record StageSettings(
            UUID id,
            @NotBlank(message = "Informe o nome da etapa.")
            @Size(max = 100, message = "O nome da etapa deve ter no máximo 100 caracteres.")
            String name,
            @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Cor inválida.")
            String color,
            @NotNull(message = "Informe a chance de fechar da etapa.")
            @Min(value = 0, message = "A chance de fechar deve ser de 0 a 100.")
            @Max(value = 100, message = "A chance de fechar deve ser de 0 a 100.")
            Integer probability,
            @Min(value = 0, message = "Dias para parado deve ser de 0 a 365.")
            @Max(value = 365, message = "Dias para parado deve ser de 0 a 365.")
            Integer staleDays) {
    }
}
