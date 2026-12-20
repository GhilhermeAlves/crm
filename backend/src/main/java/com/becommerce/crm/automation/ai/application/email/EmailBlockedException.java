package com.becommerce.crm.automation.ai.application.email;

/** O envio não pode acontecer (sem e-mail, descadastro, consentimento ou SMTP). */
public class EmailBlockedException extends RuntimeException {
    public EmailBlockedException(String reason) {
        super(reason);
    }
}
