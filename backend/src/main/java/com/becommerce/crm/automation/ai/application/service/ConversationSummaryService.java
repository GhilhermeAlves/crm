package com.becommerce.crm.automation.ai.application.service;

import com.becommerce.crm.automation.ai.application.dto.ConversationSummaryResponse;
import com.becommerce.crm.automation.ai.application.port.output.AiProvider;
import com.becommerce.crm.automation.ai.domain.AiProviderException;
import com.becommerce.crm.automation.ai.domain.AiUsageSource;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelConversationRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.OmnichannelMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.Conversation;
import com.becommerce.crm.communication.omnichannel.domain.Message;
import com.becommerce.crm.communication.omnichannel.domain.MessageDirection;
import com.becommerce.crm.communication.omnichannel.domain.OmnichannelNotFoundException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Resumo da conversa para quem vai atender: o que o cliente quer, o que já foi
 * combinado e o que falta. Nada é gravado; cada pedido gera um resumo novo.
 */
@Service
public class ConversationSummaryService {

    /** Mensagens recentes enviadas ao modelo. */
    static final int HISTORY_LIMIT = 60;
    /** Corta mensagens longas (textos colados, transcrições) para caber no pedido. */
    static final int MESSAGE_MAX_CHARS = 600;

    static final String SYSTEM_PROMPT = """
            Você resume conversas de atendimento de uma empresa com um cliente, em português do Brasil.
            Escreva para o atendente que vai continuar a conversa. Use no máximo 5 tópicos curtos, \
            começando cada um com "- ", cobrindo: o que o cliente quer; o que já foi respondido ou combinado \
            (datas, valores, procedimentos); o que ainda está pendente e o próximo passo. \
            Use apenas o que está na conversa; não invente dados. Não cumprimente nem explique o resumo.""";

    private final OmnichannelConversationRepository conversationRepository;
    private final OmnichannelMessageRepository messageRepository;
    private final AiChatFailover ai;

    public ConversationSummaryService(OmnichannelConversationRepository conversationRepository,
                                      OmnichannelMessageRepository messageRepository,
                                      AiChatFailover ai) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.ai = ai;
    }

    @Transactional(readOnly = true)
    public ConversationSummaryResponse summarize(UUID companyId, UUID userId, UUID conversationId) {
        List<String> lines;
        try {
            TenantContext.setCompanyId(companyId);
            requireOwned(companyId, conversationId);
            lines = messageRepository.findRecentByConversation(conversationId, HISTORY_LIMIT).stream()
                    .filter(m -> m.getBody() != null && !m.getBody().isBlank())
                    .map(ConversationSummaryService::line)
                    .toList();
        } finally {
            TenantContext.clear();
        }
        if (lines.isEmpty()) {
            return new ConversationSummaryResponse(conversationId, null, 0);
        }
        AiProvider.ChatResult result = ai.chat(new AiProvider.ChatRequest(companyId, userId, List.of(
                new AiProvider.ChatMessage("system", SYSTEM_PROMPT),
                new AiProvider.ChatMessage("user", String.join("\n", lines))),
                List.of(), new AiProvider.GenerationParams(null, 0.2, 400, null))
                .withUsage(AiUsageSource.COPILOT, "copilot.conversation_summary", conversationId.toString()));
        String summary = result.content() == null ? "" : result.content().trim();
        if (summary.isEmpty()) {
            throw new AiProviderException("A IA não devolveu o resumo. Tente de novo.");
        }
        return new ConversationSummaryResponse(conversationId, summary, lines.size());
    }

    /** "Cliente: quero marcar" / "Atendimento: claro, qual dia?". */
    static String line(Message m) {
        String who = m.getDirection() == MessageDirection.INBOUND ? "Cliente" : "Atendimento";
        String body = m.getBody().strip();
        if (body.length() > MESSAGE_MAX_CHARS) {
            body = body.substring(0, MESSAGE_MAX_CHARS) + "…";
        }
        return who + ": " + body;
    }

    private void requireOwned(UUID companyId, UUID conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new OmnichannelNotFoundException(conversationId, "Conversa"));
        if (!conversation.getCompanyId().equals(companyId)) {
            throw new OmnichannelNotFoundException(conversationId, "Conversa");
        }
    }
}
