package com.becommerce.crm.automation.publication.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PublicationTargetJpaRepository extends JpaRepository<PublicationTargetJpaEntity, UUID> {
    List<PublicationTargetJpaEntity> findByPublicationIdOrderByCreatedAtAsc(UUID publicationId);
    void deleteByPublicationId(UUID publicationId);
}
