package com.becommerce.crm.masterdata.contact.profile.application.dto;

import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;

import java.time.LocalDateTime;

public record ConsentEventResponse(MessagingConsent consent, String actorName, LocalDateTime createdAt) {
}
