package com.becommerce.crm.automation.publication.application.dto;

import com.becommerce.crm.automation.publication.domain.PublicationStatus;
import com.becommerce.crm.automation.publication.domain.PublicationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PublicationResponse(
        UUID id,
        UUID companyId,
        String title,
        String caption,
        PublicationType type,
        PublicationStatus status,
        LocalDateTime scheduledAt,
        String timezone,
        LocalDateTime publishedAt,
        String failureReason,
        List<PublicationMediaResponse> media,
        List<PublicationTargetResponse> targets,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
