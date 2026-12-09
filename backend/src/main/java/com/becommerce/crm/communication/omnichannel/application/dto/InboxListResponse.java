package com.becommerce.crm.communication.omnichannel.application.dto;

import java.util.List;
import java.util.Map;

/** Página de conversas do Inbox com a contagem de cada aba (mesmos filtros, sem a aba). */
public record InboxListResponse(
        List<ConversationResponse> content,
        int page,
        int pageSize,
        long totalElements,
        int totalPages,
        Map<InboxTab, Long> counts
) {
}
