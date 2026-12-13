package com.becommerce.crm.automation.ai.application.agent.knowledge;

import com.becommerce.crm.automation.ai.application.agent.context.KnowledgeContext;

import java.util.UUID;

/**
 * Conhecimento consultável do agente (textos e FAQs da base). A implementação
 * é {@link PostgresKnowledgeRetriever} (full-text em português, V202). Sempre
 * escopado por empresa; {@code agentConfigId} é o id do perfil de agente
 * (nulo = só documentos globais).
 */
public interface KnowledgeRetriever {

    KnowledgeContext retrieve(UUID companyId, UUID agentConfigId, String currentMessage);
}
