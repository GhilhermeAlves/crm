package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.infrastructure.persistence.OmnichannelConversationJpaEntity;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Consultas de métricas de fila sobre as conversas omnichannel. Somente leitura.
 * Reutiliza a entidade de conversa para não duplicar o mapeamento do schema.
 */
public interface AiQueueMetricsJpaRepository
        extends Repository<OmnichannelConversationJpaEntity, UUID> {

    @Query(value = """
            SELECT COUNT(*)
            FROM omnichannel_conversations
            WHERE company_id = :companyId
              AND status = 'OPEN'
              AND waiting_since IS NOT NULL
              AND is_group = FALSE
            """, nativeQuery = true)
    long countWaiting(@Param("companyId") UUID companyId);

    @Query(value = """
            SELECT MIN(waiting_since)
            FROM omnichannel_conversations
            WHERE company_id = :companyId
              AND status = 'OPEN'
              AND waiting_since IS NOT NULL
              AND is_group = FALSE
            """, nativeQuery = true)
    LocalDateTime oldestWaitingSince(@Param("companyId") UUID companyId);

    @Query(value = """
            SELECT percentile_cont(0.5) WITHIN GROUP (
                       ORDER BY EXTRACT(EPOCH FROM (first_response_at - created_at)) / 60.0)
            FROM omnichannel_conversations
            WHERE company_id = :companyId
              AND first_response_at IS NOT NULL
              AND created_at >= :since
              AND is_group = FALSE
            """, nativeQuery = true)
    Double medianFirstResponseMinutes(@Param("companyId") UUID companyId,
                                      @Param("since") LocalDateTime since);
}
