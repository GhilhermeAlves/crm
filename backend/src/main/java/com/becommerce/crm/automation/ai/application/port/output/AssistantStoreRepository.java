package com.becommerce.crm.automation.ai.application.port.output;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** O que o Assistente da conta guarda: descartes, avaliações, leitura de conversas antigas e base própria. */
public interface AssistantStoreRepository {

    enum DismissKind { SNOOZE, MUTE, DISMISS }

    enum QuestionFilter { ALL, UNANSWERED, DISLIKED }

    record AskedQuestion(UUID id, UUID conversationId, String question, LocalDateTime askedAt,
                         boolean unanswered, String feedback) {
    }

    record Consent(UUID id, String userName, int conversationsRead, BigDecimal costBrl, String status,
                   LocalDateTime createdAt) {
    }

    record Suggestion(UUID id, String question, String answer, LocalDateTime createdAt) {
    }

    record KnowledgeEntry(String question, String answer) {
    }

    /** Conversa escolhida para a amostra, com os nomes a esconder. */
    record SampleConversation(UUID id, List<String> names, List<SampleMessage> messages) {
    }

    record SampleMessage(boolean fromCustomer, String body) {
    }

    /** Itens que a pessoa escondeu e que continuam escondidos. */
    Set<String> hiddenKeys(UUID companyId, UUID userId, LocalDateTime now);

    void dismiss(UUID companyId, UUID userId, String key, DismissKind kind, LocalDateTime until);

    /** Avalia uma resposta de conversa da própria pessoa; falso se ela não existe. */
    boolean feedback(UUID companyId, UUID userId, UUID messageId, String value);

    List<AskedQuestion> questions(UUID companyId, UUID userId, QuestionFilter filter, int limit);

    List<SampleConversation> sample(UUID companyId, LocalDateTime since, int conversations, int messages);

    UUID startConsent(UUID companyId, UUID userId, String userName, String legalBasis, String termsVersion,
                      int sampleDays, BigDecimal estimatedCost);

    void finishConsent(UUID companyId, UUID consentId, String status, int conversationsRead, BigDecimal cost);

    List<Consent> consents(UUID companyId, int limit);

    void addSuggestion(UUID companyId, UUID consentId, String question, String answer);

    List<Suggestion> pendingSuggestions(UUID companyId);

    /** Decide uma sugestão pendente; vazio se ela não existe ou já foi decidida. */
    Optional<Suggestion> decide(UUID companyId, UUID suggestionId, UUID userId, boolean approved);

    void addKnowledge(UUID companyId, UUID userId, UUID suggestionId, String question, String answer);

    List<KnowledgeEntry> searchKnowledge(UUID companyId, String words, int limit);
}
