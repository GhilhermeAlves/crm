package com.becommerce.crm.automation.ai.application.port.output;

import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.becommerce.crm.automation.ai.domain.UnansweredQuestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Base de conhecimento e fila de perguntas sem resposta (V202). */
public interface KnowledgeRepository {

    List<KnowledgeDocument> findDocuments(UUID companyId);

    Optional<KnowledgeDocument> findDocument(UUID companyId, UUID id);

    /** Grava o documento e refaz os trechos dele (V216). */
    KnowledgeDocument saveDocument(KnowledgeDocument document);

    /** Refaz os trechos de um documento já gravado; falso quando ele não existe (ou é de outra especialidade). */
    boolean rechunk(UUID companyId, UUID documentId);

    void deleteDocument(UUID companyId, UUID id);

    long countActiveDocuments(UUID companyId);

    /**
     * Busca full-text (português) nos trechos dos documentos ativos globais e do agente.
     * Devolve os mais relevantes primeiro; cada item traz o texto de um trecho.
     */
    List<KnowledgeDocument> search(UUID companyId, UUID agentProfileId, String query, int limit);

    List<UnansweredQuestion> findQuestions(UUID companyId, String status);

    Optional<UnansweredQuestion> findQuestion(UUID companyId, UUID id);

    UnansweredQuestion saveQuestion(UnansweredQuestion question);

    List<Topic> topics(UUID companyId, UUID agentProfileId);

    Topic addTopic(UUID companyId, UUID agentProfileId, String name);

    void deleteTopic(UUID companyId, UUID id);

    /** Perguntas abertas do agente nos últimos {@code days} dias. */
    List<UnansweredQuestion> recentQuestions(UUID companyId, UUID agentProfileId, int days);

    record Topic(UUID id, UUID agentProfileId, String name, java.time.Instant createdAt) {
    }

    /** Evita repetir a mesma pergunta aberta na mesma conversa. */
    boolean existsOpenQuestion(UUID companyId, UUID conversationId, String questionText);
}
