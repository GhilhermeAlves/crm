package com.becommerce.crm.automation.publication.application.port.output;

import com.becommerce.crm.automation.publication.domain.PublicationMedia;
import com.becommerce.crm.automation.publication.domain.PublicationTarget;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PublicationAssetRepository {
    PublicationMedia saveMedia(PublicationMedia media);
    Optional<PublicationMedia> findMediaById(UUID id);
    List<PublicationMedia> findMediaByIds(UUID companyId, List<UUID> ids);
    List<PublicationMedia> listMediaByPublication(UUID publicationId);
    void replacePublicationMedia(UUID companyId, UUID publicationId, List<PublicationMedia> media);

    void replaceTargets(UUID companyId, UUID publicationId, List<PublicationTarget> targets);
    List<PublicationTarget> listTargets(UUID publicationId);
    void saveTarget(PublicationTarget target);
}
