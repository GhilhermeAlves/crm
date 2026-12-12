package com.becommerce.crm.sales.pipeline.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Documentação do pipeline para o Léo. {@code updatedAt} é nulo enquanto ninguém escreveu. */
public record PipelineAiGuide(
        @NotNull(message = "Informe o texto da documentação.")
        @Size(max = 20000, message = "A documentação deve ter no máximo 20.000 caracteres.")
        String content,
        LocalDateTime updatedAt) {
}
