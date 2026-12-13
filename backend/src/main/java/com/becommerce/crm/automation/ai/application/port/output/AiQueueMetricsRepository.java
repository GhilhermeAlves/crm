package com.becommerce.crm.automation.ai.application.port.output;

import java.time.LocalDateTime;

/**
 * Métricas operacionais de fila usadas pelos insights de IA. Calculadas a partir
 * das conversas omnichannel do tenant.
 */
public interface AiQueueMetricsRepository {

    /**
     * @param waitingCount               conversas abertas esperando resposta do time.
     * @param oldestWaitingSince         início da espera mais antiga (nulo se ninguém espera).
     * @param medianFirstResponseMinutes mediana do tempo até a 1ª resposta (minutos) na janela.
     */
    record AiQueueMetrics(long waitingCount, LocalDateTime oldestWaitingSince,
                          Double medianFirstResponseMinutes) {
    }

    AiQueueMetrics load(java.util.UUID companyId, LocalDateTime since);
}
