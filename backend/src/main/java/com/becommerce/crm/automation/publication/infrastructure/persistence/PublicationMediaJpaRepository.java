package com.becommerce.crm.automation.publication.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PublicationMediaJpaRepository extends JpaRepository<PublicationMediaJpaEntity, UUID> {
    List<PublicationMediaJpaEntity> findByPublicationIdOrderByPositionAsc(UUID publicationId);
    List<PublicationMediaJpaEntity> findByCompanyIdAndIdIn(UUID companyId, List<UUID> ids);
    /** DELETE imediato: as mesmas linhas (id ou canal) podem ser gravadas de novo na mesma transação. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PublicationMediaJpaEntity x WHERE x.publicationId = :publicationId")
    void deleteByPublicationId(@Param("publicationId") UUID publicationId);
}
