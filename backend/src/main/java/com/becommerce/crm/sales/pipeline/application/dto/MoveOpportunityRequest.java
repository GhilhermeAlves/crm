package com.becommerce.crm.sales.pipeline.application.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Move uma etapa ({@code direction}) ou direto para {@code stageId}.
 *
 * @param fromStageId etapa em que a tela mostrava o cartão; se já mudou, a movimentação é recusada
 * @param afterId     cartão que fica logo acima; sem ele, vai para o topo da coluna
 */
public record MoveOpportunityRequest(
        MoveDirection direction,
        @Size(max = 500, message = "Observação deve ter no máximo 500 caracteres.")
        String note,
        UUID stageId,
        UUID fromStageId,
        UUID afterId
) {

    public MoveOpportunityRequest(MoveDirection direction, String note) {
        this(direction, note, null, null, null);
    }

    @JsonIgnore
    @AssertTrue(message = "Informe a direção (ADVANCE ou REGRESS) ou a etapa de destino.")
    public boolean isTargetInformed() {
        return direction != null ^ stageId != null;
    }
}
