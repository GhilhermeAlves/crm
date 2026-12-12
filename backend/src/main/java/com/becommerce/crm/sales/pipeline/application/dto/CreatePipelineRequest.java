package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Sem etapas, o funil nasce com as etapas padrão; com elas (modelo pronto), nasce com essas. */
public record CreatePipelineRequest(
        @NotBlank(message = "Nome do pipeline é obrigatório.")
        @Size(max = 100, message = "Nome do pipeline deve ter no máximo 100 caracteres.")
        String name,
        @Size(max = 500, message = "Descrição deve ter no máximo 500 caracteres.")
        String description,
        @Valid List<StageTemplate> stages,
        @Valid PipelineDisplay display
) {
    public CreatePipelineRequest(String name, String description) {
        this(name, description, null, null);
    }

    public CreatePipelineRequest(String name, String description, List<StageTemplate> stages) {
        this(name, description, stages, null);
    }

    public record StageTemplate(
            @NotBlank(message = "Nome da etapa é obrigatório.")
            @Size(max = 100, message = "Nome da etapa deve ter no máximo 100 caracteres.")
            String name,
            @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Cor inválida.")
            String color,
            @Min(value = 0, message = "Probabilidade mínima é 0.")
            @Max(value = 100, message = "Probabilidade máxima é 100.")
            int probability
    ) {}
}
