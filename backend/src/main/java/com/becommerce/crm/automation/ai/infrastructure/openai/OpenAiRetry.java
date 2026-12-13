package com.becommerce.crm.automation.ai.infrastructure.openai;

import com.becommerce.crm.automation.ai.domain.AiProviderException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Retry com backoff exponencial para erros transitórios do OpenAI.
 *
 * <p>Somente HTTP 429 e 5xx são retentados; 4xx de config/request, timeout e
 * falhas de rede seguem direto para o failover (que já trata a recuperação).
 * O backoff dobra a cada tentativa até o teto configurado.</p>
 */
final class OpenAiRetry {

    private static final Logger log = LoggerFactory.getLogger(OpenAiRetry.class);

    private OpenAiRetry() {
    }

    static <T> T execute(int maxAttempts, Duration initialBackoff, Duration maxBackoff,
                         Supplier<T> action, Predicate<RuntimeException> retryable) {
        int attempts = Math.max(1, maxAttempts);
        Duration backoff = initialBackoff != null ? initialBackoff : Duration.ZERO;

        for (int attempt = 1; ; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException e) {
                if (attempt >= attempts || !retryable.test(e)) {
                    throw e;
                }
                log.warn("Chamada ao OpenAI falhou (tentativa {}/{}): {}. Retentando em {}ms.",
                        attempt, attempts, e.getClass().getSimpleName(), backoff.toMillis());
                sleep(backoff);
                backoff = nextBackoff(backoff, maxBackoff);
            }
        }
    }

    static boolean isRetryable(Throwable t) {
        for (Throwable cur = t; cur != null; cur = cur.getCause()) {
            if (cur instanceof WebClientResponseException response) {
                int status = response.getStatusCode().value();
                return status == 429 || status >= 500;
            }
        }
        return false;
    }

    private static Duration nextBackoff(Duration current, Duration max) {
        long doubled;
        try {
            doubled = Math.multiplyExact(current.toMillis(), 2L);
        } catch (ArithmeticException e) {
            doubled = Long.MAX_VALUE;
        }
        if (max != null) {
            doubled = Math.min(doubled, max.toMillis());
        }
        return Duration.ofMillis(Math.max(0L, doubled));
    }

    private static void sleep(Duration duration) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            return;
        }
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiProviderException("Chamada ao OpenAI interrompida.", e, true);
        }
    }
}
