package com.becommerce.crm.shared.event;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Fato da agenda, do orçamento ou do financeiro que pode mover o negócio aberto do contato no
 * funil (regras em pipeline_automation). {@code key} identifica o fato para que ele aja uma vez só
 * (ex.: salvar "Faltou" duas vezes não move de novo).
 */
public record FunnelSignal(UUID companyId, Kind kind, UUID contactId, UUID opportunityId, String key,
                           BigDecimal amount) {

    public enum Kind { APPOINTMENT_CREATED, ATTENDED, NO_SHOW, BUDGET_APPROVED, PAYMENT_SETTLED }

    public static FunnelSignal of(UUID companyId, Kind kind, UUID contactId, UUID opportunityId, String key) {
        return new FunnelSignal(companyId, kind, contactId, opportunityId, key, null);
    }
}
