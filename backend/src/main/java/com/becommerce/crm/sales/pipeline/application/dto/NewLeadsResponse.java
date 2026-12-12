package com.becommerce.crm.sales.pipeline.application.dto;

import com.becommerce.crm.sales.lead.domain.LeadSource;
import com.becommerce.crm.sales.lead.domain.LeadStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Leads que ainda não viraram oportunidade. */
public record NewLeadsResponse(long total, List<NewLead> leads) {

    public record NewLead(UUID id, UUID contactId, String contactName, String phone, LeadStatus status,
                          LeadSource source, String channelName, String assigneeName, String notes,
                          LocalDateTime createdAt, String avatarUrl, String lastMessage,
                          LocalDateTime lastMessageAt) {
    }
}
