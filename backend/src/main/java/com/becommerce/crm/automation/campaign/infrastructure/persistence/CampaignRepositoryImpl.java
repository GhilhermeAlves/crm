package com.becommerce.crm.automation.campaign.infrastructure.persistence;

import com.becommerce.crm.automation.campaign.application.port.output.CampaignRepository;
import com.becommerce.crm.automation.campaign.domain.AudienceType;
import com.becommerce.crm.automation.campaign.domain.Campaign;
import com.becommerce.crm.automation.campaign.domain.CampaignStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class CampaignRepositoryImpl implements CampaignRepository {

    private final CampaignJpaRepository jpaRepository;
    private final ObjectMapper objectMapper;

    public CampaignRepositoryImpl(CampaignJpaRepository jpaRepository, ObjectMapper objectMapper) {
        this.jpaRepository = jpaRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public Campaign save(Campaign campaign) {
        return toDomain(jpaRepository.save(toEntity(campaign)));
    }

    @Override
    public Optional<Campaign> findById(UUID id) {
        return jpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public PageResult<Campaign> findByCompanyWithFilters(UUID companyId, String status,
                                                         String audienceType, String name,
                                                         int page, int pageSize) {
        Page<CampaignJpaEntity> result = jpaRepository.findByCompanyWithFilters(
                companyId, status, audienceType, name, PageRequest.of(page, pageSize));
        List<Campaign> content = result.getContent().stream().map(this::toDomain).toList();
        return new PageResult<>(content, result.getTotalElements());
    }

    @Override
    public void delete(Campaign campaign) {
        jpaRepository.deleteById(campaign.getId());
    }

    @Override
    public boolean claimForExecution(UUID campaignId) {
        return jpaRepository.claimForExecution(campaignId) == 1;
    }

    @Override
    public boolean resetToScheduled(UUID campaignId) {
        return jpaRepository.resetToScheduled(campaignId) == 1;
    }

    @Override
    public boolean completeIfRunning(UUID campaignId) {
        return jpaRepository.completeIfRunning(campaignId) == 1;
    }

    private CampaignJpaEntity toEntity(Campaign c) {
        CampaignJpaEntity e = new CampaignJpaEntity();
        e.setId(c.getId());
        e.setCompanyId(c.getCompanyId());
        e.setName(c.getName());
        e.setDescription(c.getDescription());
        e.setStatus(c.getStatus().name());
        e.setAudienceType(c.getAudienceType().name());
        e.setAudienceCriteria(c.getAudienceCriteria());
        e.setEstimatedRecipients(c.getEstimatedRecipients());
        e.setScheduledAt(c.getScheduledAt());
        e.setTimezone(c.getTimezone());
        e.setStartedAt(c.getStartedAt());
        e.setCompletedAt(c.getCompletedAt());
        e.setCreatedBy(c.getCreatedBy());
        e.setCostCents(c.getCostCents());
        e.setCreatedAt(c.getCreatedAt());
        e.setUpdatedAt(c.getUpdatedAt());
        return e;
    }

    private Campaign toDomain(CampaignJpaEntity e) {
        return Campaign.reconstitute(e.getId(), e.getCompanyId(), e.getName(), e.getDescription(),
                CampaignStatus.valueOf(e.getStatus()),
                AudienceType.valueOf(e.getAudienceType()),
                e.getAudienceCriteria(), e.getEstimatedRecipients(),
                e.getScheduledAt(), e.getTimezone(), e.getStartedAt(), e.getCompletedAt(),
                e.getCreatedBy(), e.getCostCents(), e.getCreatedAt(), e.getUpdatedAt());
    }

    private JsonNode parseJson(String json) {
        if (json == null || json.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try { return objectMapper.readTree(json); }
        catch (JsonProcessingException e) { return objectMapper.createObjectNode(); }
    }

    private String stringifyJson(JsonNode node) {
        if (node == null) {
            return "{}";
        }
        return node.toString();
    }
}

