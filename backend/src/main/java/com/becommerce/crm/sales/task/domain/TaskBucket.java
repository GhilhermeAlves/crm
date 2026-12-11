package com.becommerce.crm.sales.task.domain;

/**
 * Listas da tela de atividades. Uma atividade aberta está em exatamente uma das três primeiras:
 * atrasada (o horário passou), para hoje (ainda vence hoje) ou próxima (depois de hoje ou sem prazo).
 */
public enum TaskBucket {
    OVERDUE, TODAY, UPCOMING, DONE
}
