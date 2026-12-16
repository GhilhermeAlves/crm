package com.becommerce.crm.automation.publication.application.port.output;

import com.becommerce.crm.automation.publication.domain.Publication;
import com.becommerce.crm.automation.publication.domain.PublicationStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicationRepository {
    Publication save(Publication publication);
    Optional<Publication> findById(UUID id);
    List<Publication> list(UUID companyId, PublicationStatus status, String from, String to, String q);
    void delete(UUID id);
    long countByStatus(UUID companyId, PublicationStatus status);
    long countScheduledInRange(UUID companyId, String from, String to);
}
