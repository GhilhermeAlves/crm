package com.becommerce.crm.automation.ai.application.agent.knowledge;

import com.becommerce.crm.automation.ai.application.agent.context.KnowledgeContext;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Busca na base de conhecimento da empresa (full-text em português, V202) os
 * trechos mais relevantes para a mensagem atual: documentos globais e os do
 * agente. Cada trecho é cortado para caber no prompt.
 */
@Component
public class PostgresKnowledgeRetriever implements KnowledgeRetriever {

    /** Trechos de ~1.000 caracteres (V216): cabem mais deles do que os documentos inteiros de antes. */
    static final int MAX_SNIPPETS = 6;
    static final int SNIPPET_MAX_CHARS = 1500;
    static final int QUERY_MAX_CHARS = 500;

    private final KnowledgeRepository knowledge;

    public PostgresKnowledgeRetriever(KnowledgeRepository knowledge) {
        this.knowledge = knowledge;
    }

    @Override
    public KnowledgeContext retrieve(UUID companyId, UUID agentProfileId, String currentMessage) {
        if (companyId == null || currentMessage == null || currentMessage.isBlank()) {
            return KnowledgeContext.EMPTY;
        }
        String query = currentMessage.length() > QUERY_MAX_CHARS
                ? currentMessage.substring(0, QUERY_MAX_CHARS) : currentMessage;
        List<KnowledgeDocument> docs = knowledge.search(companyId, agentProfileId, query, MAX_SNIPPETS);
        return new KnowledgeContext(docs.stream()
                .map(d -> new KnowledgeContext.Snippet(d.title(), cut(d.content())))
                .toList());
    }

    static String cut(String content) {
        String c = content == null ? "" : content.strip();
        return c.length() > SNIPPET_MAX_CHARS ? c.substring(0, SNIPPET_MAX_CHARS) + "…" : c;
    }
}
