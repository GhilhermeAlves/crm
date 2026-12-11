package com.becommerce.crm.sales.task.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * Visão do time. {@code waitingCustomers} e {@code stalledDeals} são nulos para quem não pode
 * ver conversas ou oportunidades.
 */
public record TaskSummaryResponse(List<Member> members, Long waitingCustomers, Long stalledDeals) {

    /** {@code userId} nulo = atividades sem responsável. */
    public record Member(UUID userId, String name, long overdue, long today, long upcoming) {
    }
}
