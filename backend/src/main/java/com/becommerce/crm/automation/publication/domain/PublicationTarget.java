package com.becommerce.crm.automation.publication.domain;

import java.time.LocalDateTime;
import java.util.UUID;

public class PublicationTarget {
    private UUID id;
    private UUID companyId;
    private UUID publicationId;
    private UUID channelId;
    private String channelType;
    private String channelProvider;
    private String channelName;
    private String externalAccountId;
    private PublicationTargetStatus status;
    private String externalPostId;
    private String errorMessage;
    private LocalDateTime publishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private PublicationTarget() {}

    public static PublicationTarget create(UUID companyId, UUID publicationId, UUID channelId, String channelType,
                                           String channelProvider, String channelName, String externalAccountId) {
        PublicationTarget t = new PublicationTarget();
        t.id = UUID.randomUUID();
        t.companyId = companyId;
        t.publicationId = publicationId;
        t.channelId = channelId;
        t.channelType = channelType;
        t.channelProvider = channelProvider;
        t.channelName = channelName;
        t.externalAccountId = externalAccountId;
        t.status = PublicationTargetStatus.PENDING;
        t.createdAt = LocalDateTime.now();
        t.updatedAt = t.createdAt;
        return t;
    }

    public static PublicationTarget reconstitute(UUID id, UUID companyId, UUID publicationId, UUID channelId,
                                                 String channelType, String channelProvider, String channelName,
                                                 String externalAccountId, PublicationTargetStatus status,
                                                 String externalPostId, String errorMessage,
                                                 LocalDateTime publishedAt, LocalDateTime createdAt,
                                                 LocalDateTime updatedAt) {
        PublicationTarget t = new PublicationTarget();
        t.id = id; t.companyId = companyId; t.publicationId = publicationId; t.channelId = channelId;
        t.channelType = channelType; t.channelProvider = channelProvider; t.channelName = channelName;
        t.externalAccountId = externalAccountId; t.status = status; t.externalPostId = externalPostId;
        t.errorMessage = errorMessage; t.publishedAt = publishedAt; t.createdAt = createdAt; t.updatedAt = updatedAt;
        return t;
    }

    public void markPublished(String externalPostId) {
        this.status = PublicationTargetStatus.PUBLISHED;
        this.externalPostId = externalPostId;
        this.errorMessage = null;
        this.publishedAt = LocalDateTime.now();
        this.updatedAt = this.publishedAt;
    }

    public void markFailed(String message) {
        this.status = PublicationTargetStatus.FAILED;
        this.errorMessage = message;
        this.updatedAt = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public UUID getCompanyId() { return companyId; }
    public UUID getPublicationId() { return publicationId; }
    public UUID getChannelId() { return channelId; }
    public String getChannelType() { return channelType; }
    public String getChannelProvider() { return channelProvider; }
    public String getChannelName() { return channelName; }
    public String getExternalAccountId() { return externalAccountId; }
    public PublicationTargetStatus getStatus() { return status; }
    public String getExternalPostId() { return externalPostId; }
    public String getErrorMessage() { return errorMessage; }
    public LocalDateTime getPublishedAt() { return publishedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
