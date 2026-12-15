package com.becommerce.crm.automation.publication.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PublicationMediaJpaRepository extends JpaRepository<PublicationMediaJpaEntity, UUID> {
    List<PublicationMediaJpaEntity> findByPublicationIdOrderByPositionAsc(UUID publicationId);
    List<PublicationMediaJpaEntity> findByCompanyIdAndIdIn(UUID companyId, List<UUID> ids);
    void deleteByPublicationId(UUID publicationId);
}
