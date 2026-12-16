package com.becommerce.crm.automation.campaign.application.dto;

public record CampaignMetricsResponse(
        long campaigns,
        long sentMessages,
        Double deliveryRatePercent,
        long totalCostCents
) {
}
