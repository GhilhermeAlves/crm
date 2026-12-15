package com.becommerce.crm.automation.publication.application.dto;

import com.becommerce.crm.automation.publication.domain.PublicationMediaKind;

import java.util.UUID;

public record PublicationMediaResponse(
        UUID id,
        UUID storageObjectId,
        PublicationMediaKind kind,
        String mimeType,
        String fileName,
        long sizeBytes,
        Integer width,
        Integer height,
        Integer durationSeconds,
        int position,
        String url
) {}
