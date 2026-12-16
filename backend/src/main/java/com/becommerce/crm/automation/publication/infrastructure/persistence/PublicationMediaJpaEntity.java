package com.becommerce.crm.automation.publication.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "publication_media")
public class PublicationMediaJpaEntity {
    @Id
    private UUID id;
    @Column(name = "company_id", nullable = false)
    private UUID companyId;
    @Column(name = "publication_id")
    private UUID publicationId;
    @Column(name = "storage_object_id")
    private UUID storageObjectId;
    @Column(name = "media_kind", nullable = false)
    private String mediaKind;
    @Column(name = "mime_type", nullable = false)
    private String mimeType;
    @Column(name = "file_name", nullable = false)
    private String fileName;
    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;
    private Integer width;
    private Integer height;
    @Column(name = "duration_seconds")
    private Integer durationSeconds;
    private int position;
    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public UUID getId() { return id; } public void setId(UUID id) { this.id = id; }
    public UUID getCompanyId() { return companyId; } public void setCompanyId(UUID companyId) { this.companyId = companyId; }
    public UUID getPublicationId() { return publicationId; } public void setPublicationId(UUID publicationId) { this.publicationId = publicationId; }
    public UUID getStorageObjectId() { return storageObjectId; } public void setStorageObjectId(UUID storageObjectId) { this.storageObjectId = storageObjectId; }
    public String getMediaKind() { return mediaKind; } public void setMediaKind(String mediaKind) { this.mediaKind = mediaKind; }
    public String getMimeType() { return mimeType; } public void setMimeType(String mimeType) { this.mimeType = mimeType; }
    public String getFileName() { return fileName; } public void setFileName(String fileName) { this.fileName = fileName; }
    public long getSizeBytes() { return sizeBytes; } public void setSizeBytes(long sizeBytes) { this.sizeBytes = sizeBytes; }
    public Integer getWidth() { return width; } public void setWidth(Integer width) { this.width = width; }
    public Integer getHeight() { return height; } public void setHeight(Integer height) { this.height = height; }
    public Integer getDurationSeconds() { return durationSeconds; } public void setDurationSeconds(Integer durationSeconds) { this.durationSeconds = durationSeconds; }
    public int getPosition() { return position; } public void setPosition(int position) { this.position = position; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
