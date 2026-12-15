package com.becommerce.crm.automation.publication.application.service;

import com.becommerce.crm.automation.publication.application.dto.PublicationMediaResponse;
import com.becommerce.crm.automation.publication.application.dto.PublicationResponse;
import com.becommerce.crm.automation.publication.application.dto.PublicationTargetResponse;
import com.becommerce.crm.automation.publication.application.dto.UpsertPublicationRequest;
import com.becommerce.crm.automation.publication.application.port.input.PublicationUseCase;
import com.becommerce.crm.automation.publication.application.port.output.PublicationAssetRepository;
import com.becommerce.crm.automation.publication.application.port.output.PublicationRepository;
import com.becommerce.crm.automation.publication.application.port.output.SocialPublisherPort;
import com.becommerce.crm.automation.publication.domain.*;
import com.becommerce.crm.automation.publication.domain.exception.PublicationNotFoundException;
import com.becommerce.crm.automation.publication.domain.exception.PublicationValidationException;
import com.becommerce.crm.communication.omnichannel.infrastructure.persistence.OmnichannelChannelJpaEntity;
import com.becommerce.crm.communication.omnichannel.infrastructure.persistence.OmnichannelChannelJpaRepository;
import com.becommerce.crm.masterdata.storage.application.port.output.StorageRepository;
import com.becommerce.crm.masterdata.storage.domain.StorageObject;
import com.becommerce.crm.masterdata.company.application.service.CompanyQuotaService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.Locale;

@Service
public class PublicationService implements PublicationUseCase {

    private final PublicationRepository publicationRepository;
    private final PublicationAssetRepository assetRepository;
    private final StorageRepository storageRepository;
    private final CompanyQuotaService quotaService;
    private final OmnichannelChannelJpaRepository channelJpaRepository;
    private final List<SocialPublisherPort> publishers;

    public PublicationService(PublicationRepository publicationRepository,
                              PublicationAssetRepository assetRepository,
                              StorageRepository storageRepository,
                              CompanyQuotaService quotaService,
                              OmnichannelChannelJpaRepository channelJpaRepository,
                              ObjectProvider<SocialPublisherPort> publishers) {
        this.publicationRepository = publicationRepository;
        this.assetRepository = assetRepository;
        this.storageRepository = storageRepository;
        this.quotaService = quotaService;
        this.channelJpaRepository = channelJpaRepository;
        this.publishers = publishers.orderedStream().toList();
    }

    @Override
    @Transactional
    public PublicationResponse create(UUID companyId, UpsertPublicationRequest request, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Publication publication = Publication.create(companyId, request.title(), request.caption(), requireType(request.type()),
                    request.timezone(), actorUserId);
            publication = publicationRepository.save(publication);
            applyRelations(companyId, publication, request);
            publication = finalizeState(companyId, publication, request);
            if (Boolean.TRUE.equals(request.publishNow())) {
                return publishNow(companyId, publication.getId(), actorUserId);
            }
            return getById(companyId, publication.getId());
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional
    public PublicationResponse update(UUID companyId, UUID publicationId, UpsertPublicationRequest request, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Publication publication = requireOwned(companyId, publicationId);
            publication.updateDraft(request.title(), request.caption(), requireType(request.type()));
            publication = publicationRepository.save(publication);
            applyRelations(companyId, publication, request);
            publication = finalizeState(companyId, publication, request);
            if (Boolean.TRUE.equals(request.publishNow())) {
                return publishNow(companyId, publication.getId(), actorUserId);
            }
            return getById(companyId, publication.getId());
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional(readOnly = true)
    public PublicationResponse getById(UUID companyId, UUID publicationId) {
        try {
            TenantContext.setCompanyId(companyId);
            Publication p = requireOwned(companyId, publicationId);
            return toResponse(companyId, p, assetRepository.listMediaByPublication(p.getId()), assetRepository.listTargets(p.getId()));
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PublicationResponse> list(UUID companyId, PublicationStatus status, String from, String to, String q) {
        try {
            TenantContext.setCompanyId(companyId);
            return publicationRepository.list(companyId, status, from, to, q).stream()
                    .map(p -> toResponse(companyId, p, assetRepository.listMediaByPublication(p.getId()), assetRepository.listTargets(p.getId())))
                    .toList();
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional
    public void delete(UUID companyId, UUID publicationId) {
        try {
            TenantContext.setCompanyId(companyId);
            Publication p = requireOwned(companyId, publicationId);
            if (p.getStatus() == PublicationStatus.PUBLISHED) {
                throw new PublicationValidationException("Publicação já publicada não pode ser excluída.");
            }
            publicationRepository.delete(publicationId);
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional
    public PublicationMediaResponse uploadMedia(UUID companyId, UUID publicationIdOrNull, byte[] bytes, String fileName, String contentType,
                                                 Integer width, Integer height, Integer durationSeconds, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            if (bytes == null || bytes.length == 0) throw new PublicationValidationException("Arquivo inválido.");
            String mime = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
            PublicationMediaKind kind;
            if (mime.equals("image/jpeg") || mime.equals("image/png")) {
                kind = PublicationMediaKind.IMAGE;
                if (bytes.length > PublicationRules.IMAGE_MAX) throw new PublicationValidationException("Imagem deve ter no máximo 8 MB.");
            } else if (mime.equals("video/mp4") || mime.equals("video/quicktime")) {
                kind = PublicationMediaKind.VIDEO;
                if (bytes.length > PublicationRules.VIDEO_MAX) throw new PublicationValidationException("Vídeo deve ter no máximo 16 MB.");
            } else {
                throw new PublicationValidationException("Formato não suportado. Use JPEG/PNG ou MP4/MOV.");
            }
            quotaService.assertCanAddSpace(companyId, bytes.length);
            String safeName = (fileName == null || fileName.isBlank()) ? "midia" : fileName.replaceAll("[^\\p{Alnum}. _-]", "_");
            StorageObject stored = storageRepository.save(StorageObject.create(companyId, UUID.randomUUID().toString(), safeName, mime, bytes, actorUserId));
            PublicationMedia media = PublicationMedia.create(companyId, stored.getId(), kind, mime, safeName, bytes.length, width, height, durationSeconds, 0);
            PublicationMedia saved = assetRepository.saveMedia(media);
            if (publicationIdOrNull != null) {
                requireOwned(companyId, publicationIdOrNull);
                List<PublicationMedia> existing = new ArrayList<>(assetRepository.listMediaByPublication(publicationIdOrNull));
                existing.add(saved);
                assetRepository.replacePublicationMedia(companyId, publicationIdOrNull, existing);
            }
            return toMediaResponse(companyId, saved);
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional
    public PublicationResponse publishNow(UUID companyId, UUID publicationId, UUID actorUserId) {
        try {
            TenantContext.setCompanyId(companyId);
            Publication p = requireOwned(companyId, publicationId);
            if (p.getStatus() == PublicationStatus.PUBLISHED) {
                throw new PublicationValidationException("Esta publicação já foi publicada.");
            }
            requirePublisher();
            List<PublicationMedia> media = assetRepository.listMediaByPublication(publicationId);
            List<PublicationTarget> targets = assetRepository.listTargets(publicationId);
            if (targets.isEmpty()) throw new PublicationValidationException("Selecione ao menos um canal.");
            PublicationRules.validate(p, media);

            boolean anyFail = false;
            boolean anyOk = false;
            for (PublicationTarget t : targets) {
                SocialPublisherPort publisher = publishers.stream().filter(pub -> pub.supports(t.getChannelType(), t.getChannelProvider())).findFirst().orElse(null);
                if (publisher == null) {
                    t.markFailed("Nenhum adapter de publicação disponível para o canal.");
                    assetRepository.saveTarget(t);
                    anyFail = true;
                    continue;
                }
                try {
                    SocialPublisherPort.PublishResult result = publisher.publish(new SocialPublisherPort.PublishCommand(p, t, media));
                    if (result.success()) { t.markPublished(result.externalPostId()); anyOk = true; }
                    else { t.markFailed(result.message()); anyFail = true; }
                } catch (Exception e) {
                    t.markFailed(e.getMessage() == null ? "Falha ao publicar." : e.getMessage());
                    anyFail = true;
                }
                assetRepository.saveTarget(t);
            }
            if (anyOk && !anyFail) {
                p.markPublished();
            } else if (anyOk) {
                p = Publication.reconstitute(p.getId(), p.getCompanyId(), p.getTitle(), p.getCaption(), p.getType(), PublicationStatus.PUBLISHED,
                        p.getScheduledAt(), p.getTimezone(), LocalDateTime.now(), "Publicação parcial: um ou mais canais falharam.",
                        p.getCreatedBy(), p.getCreatedAt(), LocalDateTime.now());
            } else {
                p.markFailed("Falha ao publicar em todos os canais.");
            }
            publicationRepository.save(p);
            return getById(companyId, publicationId);
        } finally { TenantContext.clear(); }
    }

    @Override
    @Transactional(readOnly = true)
    public PublicationCountsResponse counts(UUID companyId, String from, String to) {
        try {
            TenantContext.setCompanyId(companyId);
            return new PublicationCountsResponse(
                    publicationRepository.countScheduledInRange(companyId, from, to),
                    publicationRepository.countByStatus(companyId, PublicationStatus.PUBLISHED),
                    publicationRepository.countByStatus(companyId, PublicationStatus.FAILED),
                    publicationRepository.countByStatus(companyId, PublicationStatus.DRAFT));
        } finally { TenantContext.clear(); }
    }

    private Publication finalizeState(UUID companyId, Publication publication, UpsertPublicationRequest request) {
        List<PublicationMedia> media = assetRepository.listMediaByPublication(publication.getId());
        List<PublicationTarget> targets = assetRepository.listTargets(publication.getId());
        boolean publishNow = Boolean.TRUE.equals(request.publishNow());
        if (publishNow || request.scheduledAt() != null) {
            requirePublisher();
        }
        if (publishNow) {
            PublicationRules.validate(publication, media);
            if (targets.isEmpty()) throw new PublicationValidationException("Selecione ao menos um canal.");
            publication.markDraft();
            return publicationRepository.save(publication);
        }
        if (request.scheduledAt() != null) {
            if (request.scheduledAt().isBefore(LocalDateTime.now())) {
                throw new PublicationValidationException("A data de agendamento deve ser futura.");
            }
            PublicationRules.validate(publication, media);
            if (targets.isEmpty()) throw new PublicationValidationException("Selecione ao menos um canal.");
            publication.markScheduled(request.scheduledAt());
            return publicationRepository.save(publication);
        }
        publication.markDraft();
        return publicationRepository.save(publication);
    }

    private void applyRelations(UUID companyId, Publication publication, UpsertPublicationRequest request) {
        List<UUID> mediaIds = request.mediaIds() == null ? List.of() : request.mediaIds();
        List<PublicationMedia> media = assetRepository.findMediaByIds(companyId, mediaIds);
        if (media.size() != new HashSet<>(mediaIds).size()) {
            throw new PublicationValidationException("Uma ou mais mídias são inválidas.");
        }
        Map<UUID, PublicationMedia> byId = new HashMap<>();
        for (PublicationMedia m : media) byId.put(m.getId(), m);
        List<PublicationMedia> ordered = new ArrayList<>();
        for (UUID id : mediaIds) {
            PublicationMedia m = byId.get(id);
            if (m != null) ordered.add(m);
        }
        assetRepository.replacePublicationMedia(companyId, publication.getId(), ordered);

        List<UUID> channelIds = request.channelIds() == null ? List.of() : request.channelIds();
        if (channelIds.isEmpty() && (Boolean.TRUE.equals(request.publishNow()) || request.scheduledAt() != null)) {
            throw new PublicationValidationException("Selecione ao menos um canal.");
        }
        List<PublicationTarget> targets = new ArrayList<>();
        for (UUID channelId : channelIds) {
            OmnichannelChannelJpaEntity channel = channelJpaRepository.findById(channelId)
                    .filter(c -> c.getCompanyId().equals(companyId))
                    .orElseThrow(() -> new PublicationValidationException("Canal inválido."));
            if (!"ACTIVE".equals(channel.getStatus())) throw new PublicationValidationException("Canal inativo: " + channel.getName());
            String type = channel.getType() == null ? "" : channel.getType();
            if (!"INSTAGRAM".equals(type) && !"FACEBOOK".equals(type)) {
                throw new PublicationValidationException("Canal não suportado para publicação: " + channel.getName());
            }
            targets.add(PublicationTarget.create(companyId, publication.getId(), channel.getId(), type,
                    channel.getProvider(), channel.getName(), channel.getExternalId()));
        }
        assetRepository.replaceTargets(companyId, publication.getId(), targets);
    }

    private Publication requireOwned(UUID companyId, UUID id) {
        Publication p = publicationRepository.findById(id).orElseThrow(() -> new PublicationNotFoundException(id));
        if (!p.getCompanyId().equals(companyId)) throw new PublicationNotFoundException(id);
        return p;
    }

    /** Sem integração real com a Meta, só rascunho: nunca marcar como publicado o que não foi ao ar. */
    private void requirePublisher() {
        if (publishers.isEmpty()) {
            throw new PublicationValidationException("A publicação automática no Instagram e no Facebook ainda não "
                    + "está disponível. Salve como rascunho.");
        }
    }

    private static PublicationType requireType(PublicationType type) {
        if (type == null) throw new PublicationValidationException("Tipo da publicação é obrigatório.");
        return type;
    }

    private PublicationResponse toResponse(UUID companyId, Publication p, List<PublicationMedia> media, List<PublicationTarget> targets) {
        return new PublicationResponse(p.getId(), p.getCompanyId(), p.getTitle(), p.getCaption(), p.getType(), p.getStatus(),
                p.getScheduledAt(), p.getTimezone(), p.getPublishedAt(), p.getFailureReason(),
                media.stream().map(m -> toMediaResponse(companyId, m)).toList(),
                targets.stream().map(this::toTargetResponse).toList(),
                p.getCreatedAt(), p.getUpdatedAt());
    }

    private PublicationMediaResponse toMediaResponse(UUID companyId, PublicationMedia m) {
        String url = "/api/v1/companies/" + companyId + "/storage/" + m.getStorageObjectId() + "?inline=true";
        return new PublicationMediaResponse(m.getId(), m.getStorageObjectId(), m.getKind(), m.getMimeType(), m.getFileName(),
                m.getSizeBytes(), m.getWidth(), m.getHeight(), m.getDurationSeconds(), m.getPosition(), url);
    }

    private PublicationTargetResponse toTargetResponse(PublicationTarget t) {
        return new PublicationTargetResponse(t.getId(), t.getChannelId(), t.getChannelType(), t.getChannelProvider(), t.getChannelName(),
                t.getExternalAccountId(), t.getStatus(), t.getExternalPostId(), t.getErrorMessage(), t.getPublishedAt());
    }
}

