package com.becommerce.crm.automation.publication.application.port.input;

import com.becommerce.crm.automation.publication.application.dto.PublicationMediaResponse;
import com.becommerce.crm.automation.publication.application.dto.PublicationResponse;
import com.becommerce.crm.automation.publication.application.dto.UpsertPublicationRequest;
import com.becommerce.crm.automation.publication.domain.PublicationStatus;

import java.util.List;
import java.util.UUID;

public interface PublicationUseCase {
    PublicationResponse create(UUID companyId, UpsertPublicationRequest request, UUID actorUserId);
    PublicationResponse update(UUID companyId, UUID publicationId, UpsertPublicationRequest request, UUID actorUserId);
    PublicationResponse getById(UUID companyId, UUID publicationId);
    List<PublicationResponse> list(UUID companyId, PublicationStatus status, String from, String to, String q);
    void delete(UUID companyId, UUID publicationId);
    PublicationMediaResponse uploadMedia(UUID companyId, UUID publicationIdOrNull, byte[] bytes, String fileName, String contentType,
                                          Integer width, Integer height, Integer durationSeconds, UUID actorUserId);
    PublicationResponse publishNow(UUID companyId, UUID publicationId, UUID actorUserId);
    PublicationCountsResponse counts(UUID companyId, String from, String to);

    record PublicationCountsResponse(long scheduled, long published, long failed, long drafts) {}
}
