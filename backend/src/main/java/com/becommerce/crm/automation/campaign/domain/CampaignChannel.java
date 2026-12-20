package com.becommerce.crm.automation.campaign.domain;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Canal da campanha (Sprint 17), tabela {@code campaign_channels} (V057).
 * Desacopla a campanha do provider: referencia um canal Omnichannel ativo
 * (V044) e congela a versão do template usada.
 */
public class CampaignChannel {

    private final UUID id;
    private final UUID companyId;
    private final UUID campaignId;
    private final String channelType;
    private final UUID providerChannelId;
    private final UUID templateId;
    private final int templateVersion;
    private final LocalDateTime createdAt;
    private final UUID agentProfileId;
    private final String objective;
    private final LocalDateTime previewedAt;

    private CampaignChannel(UUID id, UUID companyId, UUID campaignId, String channelType,
                            UUID providerChannelId, UUID templateId, int templateVersion,
                            LocalDateTime createdAt, UUID agentProfileId, String objective,
                            LocalDateTime previewedAt) {
        this.id = id;
        this.companyId = companyId;
        this.campaignId = campaignId;
        this.channelType = channelType;
        this.providerChannelId = providerChannelId;
        this.templateId = templateId;
        this.templateVersion = templateVersion;
        this.createdAt = createdAt;
        this.agentProfileId = agentProfileId;
        this.objective = objective;
        this.previewedAt = previewedAt;
    }

    public static CampaignChannel create(UUID companyId, UUID campaignId, String channelType,
                                         UUID providerChannelId, UUID templateId, int templateVersion) {
        if (providerChannelId == null) {
            throw new IllegalArgumentException("Canal do provider é obrigatório.");
        }
        if (templateId == null) {
            throw new IllegalArgumentException("Template é obrigatório.");
        }
        return new CampaignChannel(UUID.randomUUID(), companyId, campaignId,
                channelType != null ? channelType : "WHATSAPP",
                providerChannelId, templateId, Math.max(1, templateVersion), LocalDateTime.now(), null, null, null);
    }

    /** Canal de e-mail: a conta SMTP da empresa não é canal do omnichannel, então não há provider nem modelo. */
    public static CampaignChannel createEmail(UUID companyId, UUID campaignId, UUID agentProfileId,
                                              String objective) {
        if (agentProfileId == null) {
            throw new IllegalArgumentException("Escolha o agente que escreve os e-mails.");
        }
        if (objective == null || objective.isBlank()) {
            throw new IllegalArgumentException("Escreva o objetivo do e-mail.");
        }
        return new CampaignChannel(UUID.randomUUID(), companyId, campaignId, "EMAIL", null, null, 0,
                LocalDateTime.now(), agentProfileId, objective.strip(), null);
    }

    public static CampaignChannel reconstitute(UUID id, UUID companyId, UUID campaignId,
                                               String channelType, UUID providerChannelId,
                                               UUID templateId, int templateVersion,
                                               LocalDateTime createdAt) {
        return new CampaignChannel(id, companyId, campaignId, channelType, providerChannelId,
                templateId, templateVersion, createdAt, null, null, null);
    }

    public static CampaignChannel reconstitute(UUID id, UUID companyId, UUID campaignId,
                                               String channelType, UUID providerChannelId,
                                               UUID templateId, int templateVersion,
                                               LocalDateTime createdAt, UUID agentProfileId,
                                               String objective, LocalDateTime previewedAt) {
        return new CampaignChannel(id, companyId, campaignId, channelType, providerChannelId,
                templateId, templateVersion, createdAt, agentProfileId, objective, previewedAt);
    }

    public boolean isEmail() { return "EMAIL".equalsIgnoreCase(channelType); }

    public UUID getId() { return id; }
    public UUID getCompanyId() { return companyId; }
    public UUID getCampaignId() { return campaignId; }
    public String getChannelType() { return channelType; }
    public UUID getProviderChannelId() { return providerChannelId; }
    public UUID getTemplateId() { return templateId; }
    public int getTemplateVersion() { return templateVersion; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public UUID getAgentProfileId() { return agentProfileId; }
    public String getObjective() { return objective; }
    public LocalDateTime getPreviewedAt() { return previewedAt; }
}
