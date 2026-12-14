package com.becommerce.crm.automation.workflow.application.dto;

import com.becommerce.crm.automation.workflow.domain.TriggerEvent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateWorkflowRequest(
        @NotBlank(message = "Nome é obrigatório")
        @Size(max = 120, message = "Nome deve ter no máximo 120 caracteres")
        String name,
        String description,
        @NotNull(message = "O trigger é obrigatório")
        TriggerEvent trigger,
        @Valid List<WorkflowConditionRequest> conditions,
        @NotEmpty(message = "Pelo menos uma ação é obrigatória")
        @Valid List<WorkflowActionRequest> actions,
        /** Só no gatilho OPPORTUNITY_STALLED: horas parado na mesma etapa. */
        Integer stalledAfterHours
) {
    public CreateWorkflowRequest(String name, String description, TriggerEvent trigger,
            List<WorkflowConditionRequest> conditions, List<WorkflowActionRequest> actions) {
        this(name, description, trigger, conditions, actions, null);
    }
}
