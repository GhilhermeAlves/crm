package com.becommerce.crm.automation.campaign.application.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Vincula o canal à campanha (etapa Canal/Mensagem do wizard). WhatsApp: canal do Omnichannel + modelo.
 * E-mail: agente redator + objetivo (sem canal do Omnichannel nem modelo).
 */
public record AttachChannelRequest(
        @Size(max = 20) String channelType,
        UUID providerChannelId,
        UUID templateId,
        UUID agentProfileId,
        @Size(max = 1000) String objective
) {
}
