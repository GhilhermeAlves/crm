package com.becommerce.crm.automation.ai.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_conversation_ratings")
public class AiConversationRatingJpaEntity {

    @Id
    private UUID id;

    @Column(name = "company_id", nullable = false)
    private UUID companyId;

    @Column(name = "conversation_id", nullable = false)
    private UUID conversationId;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "rating_clarity", nullable = false)
    private short ratingClarity;

    @Column(name = "rating_assertiveness", nullable = false)
    private short ratingAssertiveness;

    @Column(name = "rating_objectivity", nullable = false)
    private short ratingObjectivity;

    @Column(name = "rating_helpfulness", nullable = false)
    private short ratingHelpfulness;

    @Column(name = "comment", length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getCompanyId() { return companyId; }
    public void setCompanyId(UUID companyId) { this.companyId = companyId; }
    public UUID getConversationId() { return conversationId; }
    public void setConversationId(UUID conversationId) { this.conversationId = conversationId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public short getRatingClarity() { return ratingClarity; }
    public void setRatingClarity(short ratingClarity) { this.ratingClarity = ratingClarity; }
    public short getRatingAssertiveness() { return ratingAssertiveness; }
    public void setRatingAssertiveness(short ratingAssertiveness) { this.ratingAssertiveness = ratingAssertiveness; }
    public short getRatingObjectivity() { return ratingObjectivity; }
    public void setRatingObjectivity(short ratingObjectivity) { this.ratingObjectivity = ratingObjectivity; }
    public short getRatingHelpfulness() { return ratingHelpfulness; }
    public void setRatingHelpfulness(short ratingHelpfulness) { this.ratingHelpfulness = ratingHelpfulness; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
