package com.becommerce.crm.automation.ai.domain;

/** Recurso de IA desabilitado pela governança da empresa (ex.: nota no fechamento). */
public class AiFeatureDisabledException extends RuntimeException {

    public AiFeatureDisabledException(String message) {
        super(message);
    }
}
