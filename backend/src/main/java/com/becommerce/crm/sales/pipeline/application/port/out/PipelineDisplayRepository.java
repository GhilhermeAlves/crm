package com.becommerce.crm.sales.pipeline.application.port.out;

import com.becommerce.crm.sales.pipeline.application.dto.PipelineDisplay;

import java.util.Optional;
import java.util.UUID;

public interface PipelineDisplayRepository {

    Optional<PipelineDisplay> find(UUID companyId, UUID pipelineId);

    void save(UUID companyId, UUID pipelineId, PipelineDisplay display);
}
