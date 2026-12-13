package com.becommerce.crm.automation.ai.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_governance_settings")
public class AiGovernanceSettingsJpaEntity {

    @Id
    @Column(name = "company_id")
    private UUID companyId;

    @Column(name = "rating_enabled", nullable = false)
    private boolean ratingEnabled;

    @Column(name = "copilot_extra_instructions")
    private String copilotExtraInstructions;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public UUID getCompanyId() { return companyId; }
    public void setCompanyId(UUID companyId) { this.companyId = companyId; }
    public boolean isRatingEnabled() { return ratingEnabled; }
    public void setRatingEnabled(boolean ratingEnabled) { this.ratingEnabled = ratingEnabled; }
    public String getCopilotExtraInstructions() { return copilotExtraInstructions; }
    public void setCopilotExtraInstructions(String copilotExtraInstructions) {
        this.copilotExtraInstructions = copilotExtraInstructions;
    }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
