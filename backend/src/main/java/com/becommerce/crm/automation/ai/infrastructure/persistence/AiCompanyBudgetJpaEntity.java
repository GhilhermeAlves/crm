package com.becommerce.crm.automation.ai.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_company_budget")
public class AiCompanyBudgetJpaEntity {

    @Id
    @Column(name = "company_id")
    private UUID companyId;

    @Column(name = "available_balance_brl", precision = 12, scale = 2)
    private BigDecimal availableBalanceBrl;

    @Column(name = "monthly_allowance_brl", precision = 12, scale = 2)
    private BigDecimal monthlyAllowanceBrl;

    @Column(name = "pipeline_limit_brl", precision = 12, scale = 2)
    private BigDecimal pipelineLimitBrl;

    @Column(name = "hard_block_enabled", nullable = false)
    private boolean hardBlockEnabled;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public UUID getCompanyId() { return companyId; }
    public void setCompanyId(UUID companyId) { this.companyId = companyId; }
    public BigDecimal getAvailableBalanceBrl() { return availableBalanceBrl; }
    public void setAvailableBalanceBrl(BigDecimal availableBalanceBrl) { this.availableBalanceBrl = availableBalanceBrl; }
    public BigDecimal getMonthlyAllowanceBrl() { return monthlyAllowanceBrl; }
    public void setMonthlyAllowanceBrl(BigDecimal monthlyAllowanceBrl) { this.monthlyAllowanceBrl = monthlyAllowanceBrl; }
    public BigDecimal getPipelineLimitBrl() { return pipelineLimitBrl; }
    public void setPipelineLimitBrl(BigDecimal pipelineLimitBrl) { this.pipelineLimitBrl = pipelineLimitBrl; }
    public boolean isHardBlockEnabled() { return hardBlockEnabled; }
    public void setHardBlockEnabled(boolean hardBlockEnabled) { this.hardBlockEnabled = hardBlockEnabled; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
