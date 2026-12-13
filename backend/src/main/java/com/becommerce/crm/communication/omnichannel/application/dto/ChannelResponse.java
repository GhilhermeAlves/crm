package com.becommerce.crm.communication.omnichannel.application.dto;

import com.becommerce.crm.communication.omnichannel.domain.ChannelProvider;
import com.becommerce.crm.communication.omnichannel.domain.ChannelStatus;
import com.becommerce.crm.communication.omnichannel.domain.ChannelType;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Canal no formato de resposta da API. Nunca traz a credencial: só
 * {@code hasCredentials} e a referência legada {@code secretsRef}.
 */
public record ChannelResponse(
        UUID id,
        UUID companyId,
        ChannelType type,
        ChannelProvider provider,
        String name,
        ChannelStatus status,
        String externalId,
        String config,
        String secretsRef,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean ignoreGroups,
        boolean hasCredentials,
        boolean encryptedCredentials,
        UUID botFlowId
) {

    public ChannelResponse(UUID id, UUID companyId, ChannelType type, ChannelProvider provider, String name,
                           ChannelStatus status, String externalId, String config, String secretsRef,
                           LocalDateTime createdAt, LocalDateTime updatedAt, boolean ignoreGroups) {
        this(id, companyId, type, provider, name, status, externalId, config, secretsRef, createdAt, updatedAt,
                ignoreGroups, secretsRef != null && !secretsRef.isBlank(), false, null);
    }
}
