package com.becommerce.crm.automation.publication.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface PublicationJpaRepository extends JpaRepository<PublicationJpaEntity, UUID> {

    @Query(value = "SELECT * FROM publications p WHERE p.company_id = :companyId " +
            "AND (CAST(:status AS text) IS NULL OR p.status = CAST(:status AS text)) " +
            "AND (CAST(:fromTs AS timestamp) IS NULL OR COALESCE(p.scheduled_at, p.created_at) >= CAST(:fromTs AS timestamp)) " +
            "AND (CAST(:toTs AS timestamp) IS NULL OR COALESCE(p.scheduled_at, p.created_at) <= CAST(:toTs AS timestamp)) " +
            "AND (CAST(:q AS text) IS NULL OR lower(coalesce(p.title,'')) LIKE lower(concat('%',CAST(:q AS text),'%')) " +
            "OR lower(coalesce(p.caption,'')) LIKE lower(concat('%',CAST(:q AS text),'%'))) " +
            "ORDER BY COALESCE(p.scheduled_at, p.created_at) DESC", nativeQuery = true)
    List<PublicationJpaEntity> search(@Param("companyId") UUID companyId,
                                      @Param("status") String status,
                                      @Param("fromTs") LocalDateTime fromTs,
                                      @Param("toTs") LocalDateTime toTs,
                                      @Param("q") String q);

    @Query(value = "SELECT COUNT(*) FROM publications p WHERE p.company_id = :companyId AND p.status = :status", nativeQuery = true)
    long countByStatus(@Param("companyId") UUID companyId, @Param("status") String status);

    @Query(value = "SELECT COUNT(*) FROM publications p WHERE p.company_id = :companyId AND p.status = 'SCHEDULED' " +
            "AND (CAST(:fromTs AS timestamp) IS NULL OR p.scheduled_at >= CAST(:fromTs AS timestamp)) " +
            "AND (CAST(:toTs AS timestamp) IS NULL OR p.scheduled_at <= CAST(:toTs AS timestamp))", nativeQuery = true)
    long countScheduledInRange(@Param("companyId") UUID companyId,
                               @Param("fromTs") LocalDateTime fromTs,
                               @Param("toTs") LocalDateTime toTs);
}
