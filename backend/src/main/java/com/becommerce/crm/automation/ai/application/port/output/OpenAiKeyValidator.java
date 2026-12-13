package com.becommerce.crm.automation.ai.application.port.output;

/** Testa uma chave da OpenAI antes de salvar (chamada leve, sem custo de tokens). */
public interface OpenAiKeyValidator {

    /** @return nulo se a chave funciona; senão a mensagem para o usuário. */
    String validate(String apiKey);
}
