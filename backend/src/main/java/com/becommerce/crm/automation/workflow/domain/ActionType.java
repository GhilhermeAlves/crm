package com.becommerce.crm.automation.workflow.domain;

/**
 * Tipos de ação executáveis (Item 4). Apenas ações de baixo risco e controladas
 * pelo backend. A lista é extensível (Item 15) sem alteração estrutural, pois a
 * configuração de cada ação é um payload JSON (config).
 */
public enum ActionType {
    CREATE_TASK,
    CREATE_ACTIVITY,
    /** Notificação in-app para um usuário (config: userId, title, body) — Sprint 18. */
    SEND_NOTIFICATION,
    /** Executa uma campanha existente (config: campaignId) via CampaignUseCase — Sprint 18. */
    EXECUTE_CAMPAIGN,
    /** Envia WhatsApp ao contato pelo canal ativo (config: message, com {{contato.nome}} etc.). */
    SEND_WHATSAPP_MESSAGE,
    /** E-mail escrito por um agente de IA, com follow-up até um limite (config: agentProfileId, objective, maxSends, everyHours, previewedAt). */
    SEND_AI_EMAIL
}
