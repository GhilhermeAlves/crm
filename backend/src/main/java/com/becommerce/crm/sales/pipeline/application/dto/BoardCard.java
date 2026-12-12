package com.becommerce.crm.sales.pipeline.application.dto;

import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Cartão do quadro. {@code stale} = passou do prazo da etapa. */
public record BoardCard(UUID id, Long number, String title, BigDecimal value, OpportunityStatus status,
                        UUID stageId, UUID contactId, String contactName, UUID assignedTo, String assigneeName,
                        LocalDateTime expectedCloseDate, LocalDateTime stageEnteredAt, LocalDateTime closedAt,
                        LocalDateTime createdAt, boolean stale, String reason,
                        LocalDateTime lastInboundAt, LocalDateTime lastOutboundAt, String avatarUrl) {
}
