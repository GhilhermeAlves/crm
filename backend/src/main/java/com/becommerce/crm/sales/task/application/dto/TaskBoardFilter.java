package com.becommerce.crm.sales.task.application.dto;

import com.becommerce.crm.sales.task.domain.TaskType;

import java.util.UUID;

/** {@code mineOf}: só as desta pessoa (dela, ou criadas por ela e sem responsável). Nulos não filtram. */
public record TaskBoardFilter(UUID mineOf, UUID assigneeId, TaskType type) {
}
