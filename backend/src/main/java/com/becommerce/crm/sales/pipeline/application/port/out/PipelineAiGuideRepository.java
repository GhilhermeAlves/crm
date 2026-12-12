package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.PipelineAiGuide;

import java.util.Optional;
import java.util.UUID;

public interface PipelineAiGuideRepository {

    Optional<PipelineAiGuide> find(UUID companyId, UUID pipelineId);

    void save(UUID companyId, UUID pipelineId, String content, UUID userId);
}
