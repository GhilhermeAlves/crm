package com.becommerce.crm.sales.task.application.dto;

import java.util.List;

/** Contadores e itens calculados no mesmo instante, para baterem entre si. */
public record TaskBoardResponse(Counts counts, List<TaskBoardItem> items) {

    public record Counts(long overdue, long today, long upcoming) {
    }
}
