package com.becommerce.crm.communication.omnichannel.application.port.output;

import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageSearchResult;
import com.becommerce.crm.shared.application.dto.PageResponse;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Leitura do Inbox: conversas já com contato, canal, atendente e última
 * mensagem, filtradas por aba/busca, e as contagens das abas. Contatos
 * ignorados ficam de fora.
 */
public interface OmnichannelInboxQueryRepository {

    PageResponse<ConversationResponse> search(UUID companyId, UUID userId, InboxFilter filter,
                                              LocalDateTime now, int page, int pageSize);

    Map<InboxTab, Long> countByTab(UUID companyId, UUID userId, InboxFilter filter, LocalDateTime now);

    /** Mensagens da conversa que contêm {@code text}, da mais nova para a mais antiga. */
    List<MessageSearchResult> searchMessages(UUID companyId, UUID conversationId, String text, int limit);

    Optional<ConversationResponse> findById(UUID companyId, UUID conversationId, LocalDateTime now);
}
