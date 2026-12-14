package com.becommerce.crm.automation.workflow.application.dto;

import com.becommerce.crm.automation.workflow.domain.ActionType;
import com.becommerce.crm.automation.workflow.domain.ConditionOperator;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record WorkflowResponse(
        UUID id,
        UUID companyId,
        String name,
        String description,
        String trigger,
        boolean active,
        List<ConditionResponse> conditions,
        List<ActionResponse> actions,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Integer stalledAfterHours
) {
    public WorkflowResponse(UUID id, UUID companyId, String name, String description, String trigger,
                            boolean active, List<ConditionResponse> conditions, List<ActionResponse> actions,
                            LocalDateTime createdAt, LocalDateTime updatedAt) {
        this(id, companyId, name, description, trigger, active, conditions, actions, createdAt, updatedAt, null);
    }

    public record ConditionResponse(
            UUID id,
            String field,
            ConditionOperator operator,
            String value,
            int sortOrder
    ) {
    }

    public record ActionResponse(
            UUID id,
            ActionType actionType,
            int sortOrder,
            String config
    ) {
    }
}
