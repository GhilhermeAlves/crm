package com.becommerce.crm.automation.publication.domain;

import java.time.LocalDateTime;
import java.util.UUID;

public class Publication {
    private UUID id;
    private UUID companyId;
    private String title;
    private String caption;
    private PublicationType type;
    private PublicationStatus status;
    private LocalDateTime scheduledAt;
    private String timezone;
    private LocalDateTime publishedAt;
    private String failureReason;
    private UUID createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private Publication() {}

    public static Publication create(UUID companyId, String title, String caption, PublicationType type,
                                     String timezone, UUID createdBy) {
        Publication p = new Publication();
        p.id = UUID.randomUUID();
        p.companyId = companyId;
        p.title = normalize(title);
        p.caption = caption;
        p.type = type;
        p.status = PublicationStatus.DRAFT;
        p.timezone = (timezone == null || timezone.isBlank()) ? "America/Sao_Paulo" : timezone;
        p.createdBy = createdBy;
        p.createdAt = LocalDateTime.now();
        p.updatedAt = p.createdAt;
        return p;
    }

    public static Publication reconstitute(UUID id, UUID companyId, String title, String caption, PublicationType type,
                                           PublicationStatus status, LocalDateTime scheduledAt, String timezone,
                                           LocalDateTime publishedAt, String failureReason, UUID createdBy,
                                           LocalDateTime createdAt, LocalDateTime updatedAt) {
        Publication p = new Publication();
        p.id = id;
        p.companyId = companyId;
        p.title = title;
        p.caption = caption;
        p.type = type;
        p.status = status;
        p.scheduledAt = scheduledAt;
        p.timezone = timezone;
        p.publishedAt = publishedAt;
        p.failureReason = failureReason;
        p.createdBy = createdBy;
        p.createdAt = createdAt;
        p.updatedAt = updatedAt;
        return p;
    }

    public void updateDraft(String title, String caption, PublicationType type) {
        ensureEditable();
        this.title = normalize(title);
        this.caption = caption;
        this.type = type;
        touch();
    }

    public void markScheduled(LocalDateTime scheduledAt) {
        ensureEditable();
        this.status = PublicationStatus.SCHEDULED;
        this.scheduledAt = scheduledAt;
        this.failureReason = null;
        touch();
    }

    public void markDraft() {
        ensureEditable();
        this.status = PublicationStatus.DRAFT;
        this.scheduledAt = null;
        this.failureReason = null;
        touch();
    }

    public void markPublished() {
        this.status = PublicationStatus.PUBLISHED;
        this.publishedAt = LocalDateTime.now();
        this.failureReason = null;
        touch();
    }

    public void markFailed(String reason) {
        this.status = PublicationStatus.FAILED;
        this.failureReason = reason;
        touch();
    }

    public boolean isEditable() {
        return status == PublicationStatus.DRAFT || status == PublicationStatus.SCHEDULED || status == PublicationStatus.FAILED;
    }

    private void ensureEditable() {
        if (!isEditable()) {
            throw new IllegalStateException("Publicação não pode ser editada no status " + status);
        }
    }

    private void touch() { this.updatedAt = LocalDateTime.now(); }
    private static String normalize(String v) { return v == null || v.isBlank() ? null : v.trim(); }

    public UUID getId() { return id; }
    public UUID getCompanyId() { return companyId; }
    public String getTitle() { return title; }
    public String getCaption() { return caption; }
    public PublicationType getType() { return type; }
    public PublicationStatus getStatus() { return status; }
    public LocalDateTime getScheduledAt() { return scheduledAt; }
    public String getTimezone() { return timezone; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public String getFailureReason() { return failureReason; }
    public UUID getCreatedBy() { return createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
