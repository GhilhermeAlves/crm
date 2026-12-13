package com.becommerce.crm.automation.ai.domain;

/** Insight de IA inexistente ou de outra empresa. */
public class AiInsightNotFoundException extends RuntimeException {

    public AiInsightNotFoundException(String message) {
        super(message);
    }
}
