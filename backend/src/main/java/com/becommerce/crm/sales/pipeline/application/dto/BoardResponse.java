package com.becommerce.crm.sales.pipeline.application.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Quadro do funil. Os totais contam a coluna inteira, mesmo quando nem todos os cartões vêm. */
public record BoardResponse(List<Column> columns) {

    /** {@code key}: id da etapa, {@code WON} ou {@code LOST}. */
    public record Column(String key, UUID stageId, String name, String color, Integer probability,
                         long total, BigDecimal value, long stale, List<BoardCard> cards) {
    }
}
