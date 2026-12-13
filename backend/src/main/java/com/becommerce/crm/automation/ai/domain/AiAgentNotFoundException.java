package com.becommerce.crm.automation.ai.domain;

/** Agente, documento ou pergunta inexistente (ou de outra empresa). Vira HTTP 404. */
public class AiAgentNotFoundException extends RuntimeException {

    public AiAgentNotFoundException(String message) {
        super(message);
    }
}
