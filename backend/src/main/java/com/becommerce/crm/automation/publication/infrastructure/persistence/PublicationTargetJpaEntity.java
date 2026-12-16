package com.becommerce.crm.automation.publication.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "publication_targets")
public class PublicationTargetJpaEntity {
    @Id
    private UUID id;
    @Column(name = "company_id") private UUID companyId;
    @Column(name = "publication_id") private UUID publicationId;
    @Column(name = "channel_id") private UUID channelId;
    @Column(name = "channel_type") private String channelType;
    @Column(name = "channel_provider") private String channelProvider;
    @Column(name = "channel_name") private String channelName;
    @Column(name = "external_account_id") private String externalAccountId;
    private String status;
    @Column(name = "external_post_id") private String externalPostId;
    @Column(name = "error_message") private String errorMessage;
    @Column(name = "published_at") private LocalDateTime publishedAt;
    @Column(name = "created_at") private LocalDateTime createdAt;
    @Column(name = "updated_at") private LocalDateTime updatedAt;

    public UUID getId() { return id; } public void setId(UUID id) { this.id = id; }
    public UUID getCompanyId() { return companyId; } public void setCompanyId(UUID companyId) { this.companyId = companyId; }
    public UUID getPublicationId() { return publicationId; } public void setPublicationId(UUID publicationId) { this.publicationId = publicationId; }
    public UUID getChannelId() { return channelId; } public void setChannelId(UUID channelId) { this.channelId = channelId; }
    public String getChannelType() { return channelType; } public void setChannelType(String channelType) { this.channelType = channelType; }
    public String getChannelProvider() { return channelProvider; } public void setChannelProvider(String channelProvider) { this.channelProvider = channelProvider; }
    public String getChannelName() { return channelName; } public void setChannelName(String channelName) { this.channelName = channelName; }
    public String getExternalAccountId() { return externalAccountId; } public void setExternalAccountId(String externalAccountId) { this.externalAccountId = externalAccountId; }
    public String getStatus() { return status; } public void setStatus(String status) { this.status = status; }
    public String getExternalPostId() { return externalPostId; } public void setExternalPostId(String externalPostId) { this.externalPostId = externalPostId; }
    public String getErrorMessage() { return errorMessage; } public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getPublishedAt() { return publishedAt; } public void setPublishedAt(LocalDateTime publishedAt) { this.publishedAt = publishedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; } public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
