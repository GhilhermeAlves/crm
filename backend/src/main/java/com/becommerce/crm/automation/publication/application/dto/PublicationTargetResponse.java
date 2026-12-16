package com.becommerce.crm.automation.publication.application.dto;

import com.becommerce.crm.automation.publication.domain.PublicationTargetStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record PublicationTargetResponse(
        UUID id,
        UUID channelId,
        String channelType,
        String channelProvider,
        String channelName,
        String externalAccountId,
        PublicationTargetStatus status,
        String externalPostId,
        String errorMessage,
        LocalDateTime publishedAt
) {}
