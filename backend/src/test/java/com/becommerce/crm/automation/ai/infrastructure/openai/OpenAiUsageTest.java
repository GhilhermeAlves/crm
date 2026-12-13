package com.becommerce.crm.automation.ai.infrastructure.openai;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class OpenAiUsageTest {

    @Test
    void parsesPromptAndCompletionTokensFromChatCompletions() {
        Map<String, Object> body = Map.of("usage", Map.of(
                "prompt_tokens", 120,
                "completion_tokens", 30));

        OpenAiUsage.TokenUsage usage = OpenAiUsage.from(body);

        assertEquals(120, usage.inputTokens());
        assertEquals(30, usage.outputTokens());
    }

    @Test
    void parsesInputAndOutputTokensFromTranscription() {
        Map<String, Object> body = Map.of("usage", Map.of(
                "input_tokens", 50,
                "output_tokens", 10));

        OpenAiUsage.TokenUsage usage = OpenAiUsage.from(body);

        assertEquals(50, usage.inputTokens());
        assertEquals(10, usage.outputTokens());
    }

    @Test
    void returnsNullWhenUsageIsMissing() {
        assertNull(OpenAiUsage.from(Map.of("choices", "x")));
        assertNull(OpenAiUsage.from(null));
    }

    @Test
    void returnsNullWhenUsageHasNoTokens() {
        assertNull(OpenAiUsage.from(Map.of("usage", Map.of())));
    }
}
