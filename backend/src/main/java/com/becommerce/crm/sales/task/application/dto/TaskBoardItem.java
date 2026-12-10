package com.becommerce.crm.sales.task.application.dto;

import com.becommerce.crm.sales.task.domain.TaskPriority;
import com.becommerce.crm.sales.task.domain.TaskStatus;
import com.becommerce.crm.sales.task.domain.TaskType;

import java.time.LocalDateTime;
import java.util.UUID;

/** Linha da lista de atividades, já com os nomes do cliente e do responsável. */
public record TaskBoardItem(UUID id, String title, String description, TaskType type, TaskPriority priority,
                            TaskStatus status, LocalDateTime dueAt, LocalDateTime completedAt, UUID contactId,
                            String contactName, UUID assigneeId, String assigneeName, UUID conversationId,
                            UUID opportunityId) {
}
