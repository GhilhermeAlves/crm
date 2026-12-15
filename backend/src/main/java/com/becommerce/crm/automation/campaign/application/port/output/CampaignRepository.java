package com.becommerce.crm.automation.campaign.application.port.output;

import com.becommerce.crm.automation.campaign.domain.Campaign;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CampaignRepository {

    Campaign save(Campaign campaign);

    Optional<Campaign> findById(UUID id);

    PageResult<Campaign> findByCompanyWithFilters(UUID companyId, String status,
                                                   String audienceType, String name,
                                                   int page, int pageSize);

    void delete(Campaign campaign);

    boolean claimForExecution(UUID campaignId);

    boolean resetToScheduled(UUID campaignId);

    boolean completeIfRunning(UUID campaignId);

    record PageResult<T>(List<T> content, long totalElements) { }
}
