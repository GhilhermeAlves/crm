package com.becommerce.crm.sales.pipeline.application.dto;

import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;

import java.time.LocalDateTime;
import java.util.UUID;

/** Uma mudança na oportunidade, com o texto de antes e o de depois. */
public record OpportunityEvent(UUID id, OpportunityEventType type, String from, String to, String note,
                               String actorName, LocalDateTime createdAt) {
}
