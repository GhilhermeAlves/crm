package com.becommerce.crm.automation.ai.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface AiUsageLedgerJpaRepository extends JpaRepository<AiUsageLedgerJpaEntity, UUID> {

    @Query(value = """
            SELECT COALESCE(SUM(cost_brl), 0)
            FROM ai_usage_ledger
            WHERE company_id = :companyId
              AND created_at >= :fromInclusive
              AND created_at < :toExclusive
            """, nativeQuery = true)
    BigDecimal sumCostBrl(@Param("companyId") UUID companyId,
                          @Param("fromInclusive") Instant fromInclusive,
                          @Param("toExclusive") Instant toExclusive);

    @Query(value = """
            SELECT COALESCE(SUM(cost_brl), 0)
            FROM ai_usage_ledger
            WHERE company_id = :companyId
              AND user_id = :userId
              AND created_at >= :fromInclusive
              AND created_at < :toExclusive
            """, nativeQuery = true)
    BigDecimal sumCostBrlByUser(@Param("companyId") UUID companyId,
                                @Param("userId") UUID userId,
                                @Param("fromInclusive") Instant fromInclusive,
                                @Param("toExclusive") Instant toExclusive);

    @Query(value = """
            SELECT COALESCE(SUM(cost_brl), 0)
            FROM ai_usage_ledger
            WHERE company_id = :companyId
              AND source = :source
              AND created_at >= :fromInclusive
              AND created_at < :toExclusive
            """, nativeQuery = true)
    BigDecimal sumCostBrlBySource(@Param("companyId") UUID companyId,
                                  @Param("source") String source,
                                  @Param("fromInclusive") Instant fromInclusive,
                                  @Param("toExclusive") Instant toExclusive);

    @Query(value = """
            SELECT COALESCE(SUM(cost_brl), 0)
            FROM ai_usage_ledger
            WHERE company_id = :companyId
              AND feature LIKE CONCAT(:featurePrefix, '%')
              AND created_at >= :fromInclusive
              AND created_at < :toExclusive
            """, nativeQuery = true)
    BigDecimal sumCostBrlByFeaturePrefix(@Param("companyId") UUID companyId,
                                         @Param("featurePrefix") String featurePrefix,
                                         @Param("fromInclusive") Instant fromInclusive,
                                         @Param("toExclusive") Instant toExclusive);

    /** Sem soma quando nenhuma chamada tem preço conhecido: nulo, não zero. */
    @Query(value = """
            SELECT SUM(cost_brl)
            FROM ai_usage_ledger
            WHERE company_id = :companyId
              AND ref_id = :refId
              AND created_at >= :fromInclusive
            """, nativeQuery = true)
    BigDecimal sumCostBrlByRef(@Param("companyId") UUID companyId,
                               @Param("refId") String refId,
                               @Param("fromInclusive") Instant fromInclusive);
}
