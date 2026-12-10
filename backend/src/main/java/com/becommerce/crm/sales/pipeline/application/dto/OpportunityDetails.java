package com.becommerce.crm.sales.pipeline.application.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Ficha da oportunidade. {@code conversationId} é a conversa mais recente do contato e só vem para
 * quem pode ver o Atendimento.
 */
public record OpportunityDetails(OpportunityResponse opportunity, Summary summary, List<TrailStage> stages,
                                 List<OpportunityItem> items, UUID conversationId) {

    public record Summary(Long number, String pipelineName, String contactName, String assigneeName,
                          LocalDateTime stageEnteredAt) {
    }

    /** {@code enteredAt}: última vez que a oportunidade entrou na etapa; nulo se nunca passou por ela. */
    public record TrailStage(UUID id, String name, String color, int probability, LocalDateTime enteredAt) {
    }
}
