package com.becommerce.crm.automation.ai.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ai_model_pricing")
public class AiModelPricingJpaEntity {

    @Id
    @Column(name = "model", length = 80)
    private String model;

    @Column(name = "input_price_per_1m_usd", precision = 12, scale = 6)
    private BigDecimal inputPricePer1mUsd;

    @Column(name = "output_price_per_1m_usd", precision = 12, scale = 6)
    private BigDecimal outputPricePer1mUsd;

    @Column(name = "usd_to_brl_rate", precision = 12, scale = 6)
    private BigDecimal usdToBrlRate;

    @Column(name = "updated_at")
    private Instant updatedAt;

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public BigDecimal getInputPricePer1mUsd() { return inputPricePer1mUsd; }
    public void setInputPricePer1mUsd(BigDecimal inputPricePer1mUsd) { this.inputPricePer1mUsd = inputPricePer1mUsd; }
    public BigDecimal getOutputPricePer1mUsd() { return outputPricePer1mUsd; }
    public void setOutputPricePer1mUsd(BigDecimal outputPricePer1mUsd) { this.outputPricePer1mUsd = outputPricePer1mUsd; }
    public BigDecimal getUsdToBrlRate() { return usdToBrlRate; }
    public void setUsdToBrlRate(BigDecimal usdToBrlRate) { this.usdToBrlRate = usdToBrlRate; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
