package com.becommerce.crm.automation.ai.application.port.output;

/** Testa uma chave da OpenAI antes de salvar (chamada leve, sem custo de tokens). */
public interface OpenAiKeyValidator {

    /** @return nulo se a chave funciona; senão a mensagem para o usuário. */
    String validate(String apiKey);

    /** Modelos que a chave acessa (GET /v1/models); vazio se não deu para consultar. */
    default java.util.Optional<java.util.Set<String>> availableModels(String apiKey) {
        return java.util.Optional.empty();
    }
}
