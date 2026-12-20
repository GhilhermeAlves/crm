package com.becommerce.crm.automation.campaign.application.port.input;

import com.becommerce.crm.automation.campaign.application.dto.AttachChannelRequest;
import com.becommerce.crm.automation.campaign.application.dto.CampaignMetricsResponse;
import com.becommerce.crm.automation.campaign.application.dto.CampaignResponse;
import com.becommerce.crm.automation.campaign.application.dto.CreateCampaignRequest;
import com.becommerce.crm.automation.campaign.application.dto.ExecutionResponse;
import com.becommerce.crm.automation.campaign.application.dto.ScheduleCampaignRequest;
import com.becommerce.crm.automation.campaign.application.dto.UpdateCampaignRequest;
import com.becommerce.crm.shared.application.dto.PageResponse;

import java.util.UUID;

public interface CampaignUseCase {

    CampaignResponse create(UUID companyId, CreateCampaignRequest request, UUID createdBy);

    CampaignResponse getById(UUID companyId, UUID campaignId);

    CampaignResponse update(UUID companyId, UUID campaignId, UpdateCampaignRequest request);

    void delete(UUID companyId, UUID campaignId);

    PageResponse<CampaignResponse> list(UUID companyId, String status, String audienceType,
                                        String name, int page, int pageSize);

    CampaignResponse attachChannel(UUID companyId, UUID campaignId, AttachChannelRequest request, UUID actorUserId);

    CampaignResponse schedule(UUID companyId, UUID campaignId, ScheduleCampaignRequest request, UUID actorUserId);

    ExecutionResponse executeNow(UUID companyId, UUID campaignId, UUID actorUserId);

    CampaignResponse pause(UUID companyId, UUID campaignId, UUID actorUserId);

    CampaignResponse resume(UUID companyId, UUID campaignId, UUID actorUserId);

    CampaignResponse cancel(UUID companyId, UUID campaignId, UUID actorUserId);

    ExecutionResponse getExecution(UUID companyId, UUID campaignId);

    CampaignMetricsResponse getMetrics(UUID companyId);

    /** Até 3 amostras de e-mail escritas pela IA; marca a campanha como pré-visualizada. */
    java.util.List<com.becommerce.crm.automation.ai.application.email.AiEmailService.Sample> emailPreview(
            UUID companyId, UUID campaignId);
}
