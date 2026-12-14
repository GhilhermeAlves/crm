package com.becommerce.crm.sales.pipeline.application.dto;

import java.util.UUID;

/**
 * Movimentação automática do negócio aberto do contato (V208). Etapa nula = não move nesse evento.
 */
public record PipelineAutomation(
        boolean enabled,
        UUID appointmentStageId,
        UUID attendedStageId,
        UUID noShowStageId,
        boolean noShowMarkLost,
        UUID budgetApprovedStageId,
        boolean budgetUpdatesValue,
        boolean wonOnPayment) {

    public static final PipelineAutomation DEFAULT =
            new PipelineAutomation(false, null, null, null, false, null, true, false);
}
