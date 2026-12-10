package com.becommerce.crm.sales.scheduling.application.port.out;

import java.util.UUID;

public interface AgendaStatusRepository {

    /**
     * @param hasTypes há tipo de agendamento ativo
     * @param hasHosts há pessoa ativa da equipe atendendo um tipo ativo
     * @param hasHours uma dessas pessoas tem horário de atendimento
     * @param inUse    já existe compromisso ou bloqueio
     */
    record Status(boolean hasTypes, boolean hasHosts, boolean hasHours, boolean inUse) {
    }

    Status find(UUID companyId);
}
