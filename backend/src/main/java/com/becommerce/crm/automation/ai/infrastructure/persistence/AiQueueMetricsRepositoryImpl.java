package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiQueueMetricsRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Repository
public class AiQueueMetricsRepositoryImpl implements AiQueueMetricsRepository {

    private final AiQueueMetricsJpaRepository jpaRepository;

    public AiQueueMetricsRepositoryImpl(AiQueueMetricsJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AiQueueMetrics load(UUID companyId, LocalDateTime since) {
        return new AiQueueMetrics(
                jpaRepository.countWaiting(companyId),
                jpaRepository.oldestWaitingSince(companyId),
                jpaRepository.medianFirstResponseMinutes(companyId, since));
    }
}
