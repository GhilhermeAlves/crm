package com.becommerce.crm.sales.playbook.domain;

/** O que o manual guarda. Perguntas e passos são de uma etapa; o resto vale para o funil inteiro. */
public enum PlaybookItemKind {
    QUESTION, STEP, OBJECTION, CASE, OFFER;

    public boolean belongsToStage() {
        return this == QUESTION || this == STEP;
    }
}
