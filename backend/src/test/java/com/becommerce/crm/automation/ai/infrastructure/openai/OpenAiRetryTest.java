package com.becommerce.crm.automation.ai.infrastructure.openai;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiRetryTest {

    @Test
    void retriesUntilSuccess() {
        AtomicInteger attempts = new AtomicInteger();
        Supplier<String> action = () -> {
            if (attempts.incrementAndGet() < 3) {
                throw response(503);
            }
            return "ok";
        };

        String result = OpenAiRetry.execute(3, Duration.ZERO, Duration.ZERO, action, OpenAiRetryTest::retryable);

        assertEquals("ok", result);
        assertEquals(3, attempts.get());
    }

    @Test
    void givesUpAfterMaxAttempts() {
        AtomicInteger attempts = new AtomicInteger();
        Supplier<String> action = () -> {
            attempts.incrementAndGet();
            throw response(500);
        };

        assertThrows(WebClientResponseException.class, () ->
                OpenAiRetry.execute(3, Duration.ZERO, Duration.ZERO, action, OpenAiRetryTest::retryable));
        assertEquals(3, attempts.get());
    }

    @Test
    void doesNotRetryClientErrors() {
        AtomicInteger attempts = new AtomicInteger();
        Supplier<String> action = () -> {
            attempts.incrementAndGet();
            throw response(400);
        };

        assertThrows(WebClientResponseException.class, () ->
                OpenAiRetry.execute(3, Duration.ZERO, Duration.ZERO, action, OpenAiRetryTest::retryable));
        assertEquals(1, attempts.get());
    }

    @Test
    void doesNotRetryNonHttpErrors() {
        AtomicInteger attempts = new AtomicInteger();
        Supplier<String> action = () -> {
            attempts.incrementAndGet();
            throw new IllegalStateException("boom");
        };

        assertThrows(IllegalStateException.class, () ->
                OpenAiRetry.execute(3, Duration.ZERO, Duration.ZERO, action, OpenAiRetryTest::retryable));
        assertEquals(1, attempts.get());
    }

    @Test
    void rateLimitAndServerErrorsAreRetryable() {
        assertTrue(OpenAiRetry.isRetryable(response(429)));
        assertTrue(OpenAiRetry.isRetryable(response(500)));
        assertTrue(OpenAiRetry.isRetryable(response(503)));
    }

    @Test
    void otherErrorsAreNotRetryable() {
        assertEquals(false, OpenAiRetry.isRetryable(response(400)));
        assertEquals(false, OpenAiRetry.isRetryable(response(401)));
        assertEquals(false, OpenAiRetry.isRetryable(new IllegalStateException("boom")));
    }

    private static boolean retryable(RuntimeException e) {
        return OpenAiRetry.isRetryable(e);
    }

    private static WebClientResponseException response(int status) {
        return WebClientResponseException.create(status,
                "Status " + status, new HttpHeaders(), new byte[0], StandardCharsets.UTF_8);
    }
}
