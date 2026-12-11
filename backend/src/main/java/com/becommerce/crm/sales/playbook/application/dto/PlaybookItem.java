package com.becommerce.crm.sales.playbook.application.dto;

import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Item do manual; sem {@code id}, é novo. {@code title} é o que o cliente diz (objeção) ou o nome do
 * caso ou da oferta. {@code required} só vale para passos, e as datas, só para ofertas.
 */
public record PlaybookItem(
        UUID id,
        @NotNull(message = "Item do manual inválido.")
        PlaybookItemKind kind,
        UUID stageId,
        @Size(max = 200, message = "O título deve ter no máximo 200 caracteres.")
        String title,
        @NotBlank(message = "Há um item sem texto no manual.")
        @Size(max = 1000, message = "Cada texto do manual deve ter no máximo 1000 caracteres.")
        String body,
        boolean required,
        LocalDate startsOn,
        LocalDate endsOn) {

    @JsonIgnore
    @AssertTrue(message = "Pergunta e passo precisam de uma etapa; os outros itens, não.")
    public boolean isStageConsistent() {
        return kind == null || kind.belongsToStage() == (stageId != null);
    }

    @JsonIgnore
    @AssertTrue(message = "Informe o que o cliente diz em cada objeção.")
    public boolean isObjectionInformed() {
        return kind != PlaybookItemKind.OBJECTION || title != null && !title.isBlank();
    }

    @JsonIgnore
    @AssertTrue(message = "O fim da oferta não pode ser antes do início.")
    public boolean isPeriodValid() {
        return startsOn == null || endsOn == null || !endsOn.isBefore(startsOn);
    }
}
