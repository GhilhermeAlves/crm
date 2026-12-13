package com.becommerce.crm.automation.ai.application.port.output;

import java.util.List;
import java.util.UUID;

/**
 * Abstração de provider de IA para sugestão de resposta (Sprint 20).
 * O domínio de CRM não conhece classes da OpenAI/LangChain; o adapter concreto
 * (OpenAI, etc.) implementa esta porta.
 */
public interface AiSuggestionProvider {

    /** Linha do histórico de conversa para o prompt. */
    record MessageLine(String role, String content) {
    }

    /**
     * Requisição de sugestão. {@code extraInstructions} são as instruções extras
     * de governança da empresa (copiloto), aplicadas ao prompt quando presentes.
     */
    record SuggestRequest(UUID companyId, UUID conversationId, List<MessageLine> history,
                          String extraInstructions) {

        public SuggestRequest(UUID companyId, UUID conversationId, List<MessageLine> history) {
            this(companyId, conversationId, history, null);
        }
    }

    /**
     * Gera uma sugestão de resposta para a conversa, dado o histórico.
     * Lança {@link com.becommerce.crm.automation.ai.domain.AiProviderException} em falha.
     */
    String suggest(SuggestRequest request);

    /** Nome do provider (para logs/observabilidade, sem expor secrets). */
    String providerName();
}
