package com.becommerce.crm.automation.ai.domain;

/** Dado inválido em agentes, templates ou base de conhecimento. Vira HTTP 400. */
public class AiAgentValidationException extends RuntimeException {

    public AiAgentValidationException(String message) {
        super(message);
    }
}
