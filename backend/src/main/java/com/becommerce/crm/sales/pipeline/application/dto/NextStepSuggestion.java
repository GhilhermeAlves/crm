package com.becommerce.crm.sales.pipeline.application.dto;

/** Sugestão do Léo para o negócio. {@code usedGuide}: havia documentação do pipeline. */
public record NextStepSuggestion(String suggestion, boolean usedGuide, int messages) {
}
