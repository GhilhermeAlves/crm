package com.becommerce.crm.sales.pipeline.application.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/** Produto ou serviço da oportunidade, com o preço do dia em que entrou. */
public record OpportunityItem(UUID id, UUID catalogItemId, String name, BigDecimal quantity, BigDecimal unitPrice) {

    @JsonProperty
    public BigDecimal total() {
        return quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
    }
}
