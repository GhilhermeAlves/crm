package com.becommerce.crm.automation.ai.application.email;

/** A IA não devolveu um e-mail utilizável (ou faltou dado para escrever). */
public class EmailDraftException extends RuntimeException {
    public EmailDraftException(String message) {
        super(message);
    }
}
