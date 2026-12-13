package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.AiModelPricing;

import java.util.Optional;

/** Catálogo global de preços por modelo (tabela {@code ai_model_pricing}). */
public interface AiModelPricingRepository {

    Optional<AiModelPricing> find(String model);
}
