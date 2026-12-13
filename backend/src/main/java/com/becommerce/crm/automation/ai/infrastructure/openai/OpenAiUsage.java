package com.becommerce.crm.automation.ai.infrastructure.openai;

import java.util.Map;

/**
 * Extrai tokens de usage das respostas da OpenAI.
 *
 * <p>Chat Completions usa {@code prompt_tokens}/{@code completion_tokens};
 * transcrição usa {@code input_tokens}/{@code output_tokens}. Aceita ambos para
 * registrar qualquer modalidade no mesmo ledger.</p>
 */
final class OpenAiUsage {

    record TokenUsage(Integer inputTokens, Integer outputTokens) {
    }

    private OpenAiUsage() {
    }

    static TokenUsage from(Map<?, ?> body) {
        if (body == null || !(body.get("usage") instanceof Map<?, ?> usage)) {
            return null;
        }
        Integer input = intValue(usage.get("prompt_tokens"));
        if (input == null) {
            input = intValue(usage.get("input_tokens"));
        }
        Integer output = intValue(usage.get("completion_tokens"));
        if (output == null) {
            output = intValue(usage.get("output_tokens"));
        }
        if (input == null && output == null) {
            return null;
        }
        return new TokenUsage(input, output);
    }

    private static Integer intValue(Object raw) {
        return raw instanceof Number number ? number.intValue() : null;
    }
}
