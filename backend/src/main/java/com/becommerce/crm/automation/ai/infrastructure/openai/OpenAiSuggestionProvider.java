package com.becommerce.crm.automation.ai.infrastructure.openai;

import com.becommerce.crm.automation.ai.application.port.output.AiSuggestionProvider;
import com.becommerce.crm.automation.ai.application.service.AiBudgetGuardService;
import com.becommerce.crm.automation.ai.application.service.AiUsageRecorder;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Adapter de produção do OpenAI (Chat Completions) para sugestão de resposta
 * (Sprint 20, Módulo de IA). Ativo quando {@code app.ai.provider=openai} (default).
 *
 * <p>A API key vem de config/cofre ({@code app.ai.api-key}); nunca é logada nem
 * persistida. Usa {@link WebClient} (spring-boot-starter-webflux já presente).
 */
@Service
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "openai")
public class OpenAiSuggestionProvider implements AiSuggestionProvider {

    private static final String SYSTEM_PROMPT = "Você é um assistente de atendimento de um CRM. "
            + "Com base no histórico da conversa, gere UMA resposta curta e profissional em português "
            + "que o agente deve enviar ao cliente. Responda apenas com o texto da mensagem, sem aspas, "
            + "sem prefixos e sem quebras de linha.";

    private final WebClient webClient;
    private final String apiKey;
    private final String model;
    private final int maxAttempts;
    private final Duration retryInitialBackoff;
    private final Duration retryMaxBackoff;
    private final AiUsageRecorder usageRecorder;
    private final AiBudgetGuardService budgetGuard;

    public OpenAiSuggestionProvider(
            WebClient.Builder webClientBuilder,
            @Value("${app.ai.openai.base-url:https://api.openai.com}") String baseUrl,
            @Value("${app.ai.api-key:}") String apiKey,
            @Value("${app.ai.model:gpt-4o-mini}") String model,
            @Value("${app.ai.retry.max-attempts:3}") int maxAttempts,
            @Value("${app.ai.retry.initial-backoff:250ms}") Duration retryInitialBackoff,
            @Value("${app.ai.retry.max-backoff:2s}") Duration retryMaxBackoff,
            AiUsageRecorder usageRecorder,
            AiBudgetGuardService budgetGuard) {
        this.webClient = webClientBuilder.baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.model = model;
        this.maxAttempts = maxAttempts;
        this.retryInitialBackoff = retryInitialBackoff;
        this.retryMaxBackoff = retryMaxBackoff;
        this.usageRecorder = usageRecorder;
        this.budgetGuard = budgetGuard;
    }

    @Override
    public String suggest(SuggestRequest request) {
        budgetGuard.assertCanSpend(request.companyId(), AiUsageSource.ASSISTANT, "assistant.reply_suggestion");
        if (apiKey == null || apiKey.isBlank()) {
            throw new AiProviderException("Chave de API do OpenAI não configurada (app.ai.api-key).");
        }

        String systemPrompt = SYSTEM_PROMPT;
        if (request.extraInstructions() != null && !request.extraInstructions().isBlank()) {
            systemPrompt = systemPrompt + "\n\nRegras adicionais da empresa (siga sempre):\n"
                    + request.extraInstructions().strip();
        }

        List<Map<String, String>> messages = new java.util.ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        for (MessageLine line : request.history()) {
            messages.add(Map.of("role", mapRole(line.role()), "content", line.content()));
        }

        try {
            Map<?, ?> body = OpenAiRetry.execute(maxAttempts, retryInitialBackoff, retryMaxBackoff,
                    () -> webClient.post()
                            .uri("/v1/chat/completions")
                            .header("Authorization", "Bearer " + apiKey)
                            .contentType(MediaType.APPLICATION_JSON)
                            .bodyValue(Map.of(
                                    "model", model,
                                    "messages", messages,
                                    "max_tokens", 300,
                                    "temperature", 0.7))
                            .retrieve()
                            .bodyToMono(Map.class)
                            .block(),
                    OpenAiRetry::isRetryable);

            recordUsage(request, body);
            return extractSuggestion(body);
        } catch (AiProviderException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AiProviderException("Falha ao gerar sugestão no OpenAI: " + e.getMessage(), e);
        }
    }

    @Override
    public String providerName() {
        return "OPENAI";
    }

    private void recordUsage(SuggestRequest request, Map<?, ?> body) {
        OpenAiUsage.TokenUsage usage = OpenAiUsage.from(body);
        usageRecorder.record(request.companyId(), null, AiUsageSource.ASSISTANT,
                "assistant.reply_suggestion", model,
                usage != null ? usage.inputTokens() : null,
                usage != null ? usage.outputTokens() : null,
                request.conversationId() != null ? request.conversationId().toString() : null);
    }

    private String extractSuggestion(Map<?, ?> body) {
        if (body == null) {
            throw new AiProviderException("Resposta do OpenAI vazia.");
        }
        Object choices = body.get("choices");
        if (choices instanceof List<?> list && !list.isEmpty()) {
            Object first = list.get(0);
            if (first instanceof Map<?, ?> choice) {
                Object message = choice.get("message");
                if (message instanceof Map<?, ?> msg) {
                    Object content = msg.get("content");
                    if (content != null) {
                        String text = content.toString().trim();
                        if (!text.isBlank()) {
                            return text;
                        }
                    }
                }
            }
        }
        throw new AiProviderException("Resposta do OpenAI sem conteúdo.");
    }

    private String mapRole(String role) {
        return "customer".equals(role) ? "user" : "assistant";
    }
}