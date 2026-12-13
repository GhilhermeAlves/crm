package com.becommerce.crm.automation.ai.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Cálculo puro do custo de uma chamada de IA em reais.
 *
 * <p>Preço do catálogo é em dólar por 1 milhão de tokens. Tokens ausentes valem
 * zero; quando não há preço conhecido para o modelo, o custo é desconhecido
 * ({@code null}) — a chamada ainda assim é registrada no ledger.</p>
 */
public final class AiCostCalculator {

    private static final BigDecimal ONE_MILLION = new BigDecimal("1000000");
    private static final int USD_SCALE = 10;
    private static final int BRL_SCALE = 6;

    private AiCostCalculator() {
    }

    public static BigDecimal costBrl(AiModelPricing pricing, Integer inputTokens, Integer outputTokens) {
        if (pricing == null
                || pricing.inputPricePer1mUsd() == null
                || pricing.outputPricePer1mUsd() == null
                || pricing.usdToBrlRate() == null) {
            return null;
        }
        if (inputTokens == null && outputTokens == null) {
            return null;
        }
        BigDecimal input = BigDecimal.valueOf(inputTokens == null ? 0 : inputTokens);
        BigDecimal output = BigDecimal.valueOf(outputTokens == null ? 0 : outputTokens);
        BigDecimal usd = input.multiply(pricing.inputPricePer1mUsd())
                .add(output.multiply(pricing.outputPricePer1mUsd()))
                .divide(ONE_MILLION, USD_SCALE, RoundingMode.HALF_UP);
        return usd.multiply(pricing.usdToBrlRate())
                .setScale(BRL_SCALE, RoundingMode.HALF_UP);
    }
}
