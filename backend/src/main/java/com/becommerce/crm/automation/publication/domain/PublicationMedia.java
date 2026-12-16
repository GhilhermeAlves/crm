package com.becommerce.crm.automation.publication.domain;

import java.time.LocalDateTime;
import java.util.UUID;

public class PublicationMedia {
    private UUID id;
    private UUID companyId;
    private UUID publicationId;
    private UUID storageObjectId;
    private PublicationMediaKind kind;
    private String mimeType;
    private String fileName;
    private long sizeBytes;
    private Integer width;
    private Integer height;
    private Integer durationSeconds;
    private int position;
    private LocalDateTime createdAt;

    private PublicationMedia() {}

    public static PublicationMedia create(UUID companyId, UUID storageObjectId, PublicationMediaKind kind,
                                          String mimeType, String fileName, long sizeBytes,
                                          Integer width, Integer height, Integer durationSeconds, int position) {
        PublicationMedia m = new PublicationMedia();
        m.id = UUID.randomUUID();
        m.companyId = companyId;
        m.storageObjectId = storageObjectId;
        m.kind = kind;
        m.mimeType = mimeType;
        m.fileName = fileName;
        m.sizeBytes = sizeBytes;
        m.width = width;
        m.height = height;
        m.durationSeconds = durationSeconds;
        m.position = position;
        m.createdAt = LocalDateTime.now();
        return m;
    }

    public static PublicationMedia reconstitute(UUID id, UUID companyId, UUID publicationId, UUID storageObjectId,
                                                PublicationMediaKind kind, String mimeType, String fileName,
                                                long sizeBytes, Integer width, Integer height, Integer durationSeconds,
                                                int position, LocalDateTime createdAt) {
        PublicationMedia m = new PublicationMedia();
        m.id = id; m.companyId = companyId; m.publicationId = publicationId; m.storageObjectId = storageObjectId;
        m.kind = kind; m.mimeType = mimeType; m.fileName = fileName; m.sizeBytes = sizeBytes;
        m.width = width; m.height = height; m.durationSeconds = durationSeconds; m.position = position; m.createdAt = createdAt;
        return m;
    }

    public void attach(UUID publicationId, int position) {
        this.publicationId = publicationId;
        this.position = position;
    }

    public UUID getId() { return id; }
    public UUID getCompanyId() { return companyId; }
    public UUID getPublicationId() { return publicationId; }
    public UUID getStorageObjectId() { return storageObjectId; }
    public PublicationMediaKind getKind() { return kind; }
    public String getMimeType() { return mimeType; }
    public String getFileName() { return fileName; }
    public long getSizeBytes() { return sizeBytes; }
    public Integer getWidth() { return width; }
    public Integer getHeight() { return height; }
    public Integer getDurationSeconds() { return durationSeconds; }
    public int getPosition() { return position; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
