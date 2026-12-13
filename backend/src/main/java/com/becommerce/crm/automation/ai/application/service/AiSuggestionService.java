package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.AiSuggestionResponse;
import com.becommerce.crm.automation.ai.application.port.input.AiSuggestionUseCase;
import com.becommerce.crm.automation.ai.application.port.output.AiSuggestionProvider;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Sugestão de resposta com IA (Sprint 20). Orquestra a recuperação do histórico
 * da conversa (omnichannel) e a chamada ao {@link AiSuggestionProvider},
 * mantendo o isolamento por tenant (RLS) via {@link TenantContext}.
 */
@Service
public class AiSuggestionService implements AiSuggestionUseCase {

    /** Número máximo de mensagens recentes enviadas ao prompt. */
    private static final int HISTORY_LIMIT = 20;

    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelMessageRepository messageRepository;
    private final AiSuggestionProvider aiSuggestionProvider;

    public AiSuggestionService(OmnichannelConversationRepository conversationRepository,
                               OmnichannelMessageRepository messageRepository,
                               AiSuggestionProvider aiSuggestionProvider) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.aiSuggestionProvider = aiSuggestionProvider;
    }

    @Override
    @Transactional(readOnly = true)
    public AiSuggestionResponse suggest(UUID companyId, UUID conversationId, String extraInstructions) {
        try {
            TenantContext.setCompanyId(companyId);
            requireOwned(companyId, conversationId);

            List<AiSuggestionProvider.MessageLine> history = buildHistory(conversationId);

            String suggestion = aiSuggestionProvider.suggest(
                    new AiSuggestionProvider.SuggestRequest(companyId, conversationId, history,
                            extraInstructions == null || extraInstructions.isBlank() ? null : extraInstructions));

            return new AiSuggestionResponse(conversationId, suggestion, aiSuggestionProvider.providerName());
        } finally {
            TenantContext.clear();
        }
    }

    private Conversation requireOwned(UUID companyId, UUID conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
        if (!conversation.getCompanyId().equals(companyId)) {
            throw new OmnichannelNotFoundException(conversationId, "Conversa");
        }
        return conversation;
    }

    private List<AiSuggestionProvider.MessageLine> buildHistory(UUID conversationId) {
        // Mensagens mais recentes da conversa, em ordem cronológica (página 0 da
        // persistência), em quantidade suficiente para dar contexto à sugestão.
        var page = messageRepository.findByConversation(conversationId, 0, HISTORY_LIMIT * 2);
        return page.content().stream()
                .filter(m -> m.getDirection() == MessageDirection.INBOUND
                        || m.getDirection() == MessageDirection.OUTBOUND)
                .filter(m -> m.getBody() != null && !m.getBody().isBlank())
                .map(m -> new AiSuggestionProvider.MessageLine(
                        m.getDirection() == MessageDirection.INBOUND ? "customer" : "assistant",
                        m.getBody()))
                .toList();
    }
}