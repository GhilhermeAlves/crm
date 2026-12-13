package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;

/**
 * Preço de referência de um modelo (catálogo global, sem tenant).
 *
 * <p>Os preços da OpenAI são em dólar por 1 milhão de tokens; a conversão
 * para reais usa a taxa {@code usdToBrlRate} vigente no catálogo.</p>
 */
public record AiModelPricing(
        String model,
        BigDecimal inputPricePer1mUsd,
        BigDecimal outputPricePer1mUsd,
        BigDecimal usdToBrlRate) {
}
