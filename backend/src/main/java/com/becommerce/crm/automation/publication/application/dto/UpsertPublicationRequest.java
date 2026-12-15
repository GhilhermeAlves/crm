package com.becommerce.crm.automation.publication.application.dto;

import com.becommerce.crm.automation.publication.domain.PublicationType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record UpsertPublicationRequest(
        String title,
        String caption,
        PublicationType type,
        List<UUID> mediaIds,
        List<UUID> channelIds,
        LocalDateTime scheduledAt,
        String timezone,
        Boolean publishNow
) {}
