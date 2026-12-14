package com.becommerce.crm.automation.ai.infrastructure.openai;

import com.becommerce.crm.automation.ai.application.port.output.OpenAiKeyValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;

/** Testa a chave com GET /v1/models: não gasta tokens e confirma que a chave vale. */
@Component
public class OpenAiHttpKeyValidator implements OpenAiKeyValidator {

    private static final Logger log = LoggerFactory.getLogger(OpenAiHttpKeyValidator.class);

    private final WebClient webClient;

    public OpenAiHttpKeyValidator(WebClient.Builder builder,
                                  @Value("${app.ai.openai.base-url:https://api.openai.com}") String baseUrl) {
        this.webClient = builder.baseUrl(baseUrl).build();
    }

    @Override
    public String validate(String apiKey) {
        try {
            webClient.get().uri("/v1/models")
                    .header("Authorization", "Bearer " + apiKey)
                    .retrieve()
                    .toBodilessEntity()
                    .timeout(Duration.ofSeconds(15))
                    .block();
            return null;
        } catch (WebClientResponseException e) {
            int status = e.getStatusCode().value();
            if (status == 401) {
                return "A OpenAI recusou a chave. Confira se ela foi copiada inteira e está ativa.";
            }
            if (status == 429) {
                return "A conta da OpenAI está sem créditos ou no limite. Adicione saldo em platform.openai.com.";
            }
            return "A OpenAI respondeu com erro " + status + " ao testar a chave.";
        } catch (RuntimeException e) {
            log.warn("Falha ao testar chave da OpenAI: {}", e.getClass().getSimpleName());
            return "Não foi possível falar com a OpenAI agora. Tente de novo em instantes.";
        }
    }
}
