package com.becommerce.crm.automation.publication.infrastructure.persistence;

import com.becommerce.crm.automation.publication.application.port.output.PublicationAssetRepository;
import com.becommerce.crm.automation.publication.domain.PublicationMedia;
import com.becommerce.crm.automation.publication.domain.PublicationMediaKind;
import com.becommerce.crm.automation.publication.domain.PublicationTarget;
import com.becommerce.crm.automation.publication.domain.PublicationTargetStatus;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PublicationAssetRepositoryImpl implements PublicationAssetRepository {
    private final PublicationMediaJpaRepository mediaJpa;
    private final PublicationTargetJpaRepository targetJpa;

    public PublicationAssetRepositoryImpl(PublicationMediaJpaRepository mediaJpa, PublicationTargetJpaRepository targetJpa) {
        this.mediaJpa = mediaJpa;
        this.targetJpa = targetJpa;
    }

    @Override
    public PublicationMedia saveMedia(PublicationMedia media) { return toMediaDomain(mediaJpa.save(toMediaEntity(media))); }

    @Override
    public Optional<PublicationMedia> findMediaById(UUID id) { return mediaJpa.findById(id).map(PublicationAssetRepositoryImpl::toMediaDomain); }

    @Override
    public List<PublicationMedia> findMediaByIds(UUID companyId, List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return mediaJpa.findByCompanyIdAndIdIn(companyId, ids).stream().map(PublicationAssetRepositoryImpl::toMediaDomain).toList();
    }

    @Override
    public List<PublicationMedia> listMediaByPublication(UUID publicationId) {
        return mediaJpa.findByPublicationIdOrderByPositionAsc(publicationId).stream().map(PublicationAssetRepositoryImpl::toMediaDomain).toList();
    }

    @Override
    public void replacePublicationMedia(UUID companyId, UUID publicationId, List<PublicationMedia> media) {
        mediaJpa.deleteByPublicationId(publicationId);
        int i = 0;
        for (PublicationMedia m : media) {
            m.attach(publicationId, i++);
            mediaJpa.save(toMediaEntity(m));
        }
    }

    @Override
    public void replaceTargets(UUID companyId, UUID publicationId, List<PublicationTarget> targets) {
        targetJpa.deleteByPublicationId(publicationId);
        for (PublicationTarget t : targets) targetJpa.save(toTargetEntity(t));
    }

    @Override
    public List<PublicationTarget> listTargets(UUID publicationId) {
        return targetJpa.findByPublicationIdOrderByCreatedAtAsc(publicationId).stream().map(PublicationAssetRepositoryImpl::toTargetDomain).toList();
    }

    @Override
    public void saveTarget(PublicationTarget target) { targetJpa.save(toTargetEntity(target)); }

    private static PublicationMediaJpaEntity toMediaEntity(PublicationMedia m) {
        PublicationMediaJpaEntity e = new PublicationMediaJpaEntity();
        e.setId(m.getId()); e.setCompanyId(m.getCompanyId()); e.setPublicationId(m.getPublicationId());
        e.setStorageObjectId(m.getStorageObjectId()); e.setMediaKind(m.getKind().name()); e.setMimeType(m.getMimeType());
        e.setFileName(m.getFileName()); e.setSizeBytes(m.getSizeBytes()); e.setWidth(m.getWidth()); e.setHeight(m.getHeight());
        e.setDurationSeconds(m.getDurationSeconds()); e.setPosition(m.getPosition()); e.setCreatedAt(m.getCreatedAt());
        return e;
    }

    private static PublicationMedia toMediaDomain(PublicationMediaJpaEntity e) {
        return PublicationMedia.reconstitute(e.getId(), e.getCompanyId(), e.getPublicationId(), e.getStorageObjectId(),
                PublicationMediaKind.valueOf(e.getMediaKind()), e.getMimeType(), e.getFileName(), e.getSizeBytes(),
                e.getWidth(), e.getHeight(), e.getDurationSeconds(), e.getPosition(), e.getCreatedAt());
    }

    private static PublicationTargetJpaEntity toTargetEntity(PublicationTarget t) {
        PublicationTargetJpaEntity e = new PublicationTargetJpaEntity();
        e.setId(t.getId()); e.setCompanyId(t.getCompanyId()); e.setPublicationId(t.getPublicationId()); e.setChannelId(t.getChannelId());
        e.setChannelType(t.getChannelType()); e.setChannelProvider(t.getChannelProvider()); e.setChannelName(t.getChannelName());
        e.setExternalAccountId(t.getExternalAccountId()); e.setStatus(t.getStatus().name()); e.setExternalPostId(t.getExternalPostId());
        e.setErrorMessage(t.getErrorMessage()); e.setPublishedAt(t.getPublishedAt()); e.setCreatedAt(t.getCreatedAt()); e.setUpdatedAt(t.getUpdatedAt());
        return e;
    }

    private static PublicationTarget toTargetDomain(PublicationTargetJpaEntity e) {
        return PublicationTarget.reconstitute(e.getId(), e.getCompanyId(), e.getPublicationId(), e.getChannelId(), e.getChannelType(),
                e.getChannelProvider(), e.getChannelName(), e.getExternalAccountId(), PublicationTargetStatus.valueOf(e.getStatus()),
                e.getExternalPostId(), e.getErrorMessage(), e.getPublishedAt(), e.getCreatedAt(), e.getUpdatedAt());
    }
}
