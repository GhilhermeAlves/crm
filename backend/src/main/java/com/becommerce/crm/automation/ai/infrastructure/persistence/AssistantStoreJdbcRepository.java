package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

@Repository
public class AssistantStoreJdbcRepository implements AssistantStoreRepository {

    private static final String KNOWLEDGE_TEXT = "to_tsvector('portuguese', k.question || ' ' || k.answer)";
    /** Qualquer palavra da pergunta serve: o plainto_tsquery junta com E, aqui vira OU. */
    private static final String ANY_WORD =
            "to_tsquery('portuguese', replace(CAST(plainto_tsquery('portuguese', :q) AS TEXT), '&', '|'))";

    private final NamedParameterJdbcTemplate jdbc;

    public AssistantStoreJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Set<String> hiddenKeys(UUID companyId, UUID userId, LocalDateTime now) {
        return new HashSet<>(jdbc.queryForList("""
                SELECT DISTINCT d.item_key FROM assistant_dismissals d
                 WHERE d.company_id = :companyId AND d.user_id = :userId
                   AND (d.hidden_until IS NULL OR d.hidden_until > :now)
                """, owner(companyId, userId).addValue("now", now), String.class));
    }

    @Override
    public void dismiss(UUID companyId, UUID userId, String key, DismissKind kind, LocalDateTime until) {
        MapSqlParameterSource params = owner(companyId, userId).addValue("key", key).addValue("kind", kind.name())
                .addValue("until", until);
        jdbc.update("DELETE FROM assistant_dismissals WHERE company_id = :companyId AND user_id = :userId"
                + " AND item_key = :key", params);
        jdbc.update("INSERT INTO assistant_dismissals (company_id, user_id, item_key, kind, hidden_until)"
                + " VALUES (:companyId, :userId, :key, :kind, CAST(:until AS TIMESTAMP))", params);
    }

    @Override
    public boolean feedback(UUID companyId, UUID userId, UUID messageId, String value) {
        return jdbc.update("""
                UPDATE ai_messages m
                   SET feedback = CAST(:value AS VARCHAR),
                       feedback_at = CASE WHEN CAST(:value AS VARCHAR) IS NULL THEN NULL ELSE LOCALTIMESTAMP END
                 WHERE m.id = :id AND m.company_id = :companyId AND m.role = 'assistant'
                   AND EXISTS (SELECT 1 FROM ai_conversations c
                                WHERE c.id = m.conversation_id AND c.user_id = :userId)
                """, owner(companyId, userId).addValue("id", messageId).addValue("value", value)) > 0;
    }

    @Override
    public List<AskedQuestion> questions(UUID companyId, UUID userId, QuestionFilter filter, int limit) {
        String only = switch (filter) {
            case ALL -> "";
            case UNANSWERED -> " AND a.unanswered";
            case DISLIKED -> " AND a.feedback = 'DISLIKE'";
        };
        return jdbc.query("""
                SELECT q.id, q.conversation_id, q.content, q.created_at,
                       COALESCE(a.unanswered, FALSE) AS unanswered, a.feedback
                  FROM ai_messages q
                  JOIN ai_conversations c ON c.id = q.conversation_id
                  LEFT JOIN LATERAL (SELECT r.unanswered, r.feedback FROM ai_messages r
                                      WHERE r.conversation_id = q.conversation_id AND r.role = 'assistant'
                                        AND r.created_at >= q.created_at
                                      ORDER BY r.created_at LIMIT 1) a ON TRUE
                 WHERE q.company_id = :companyId AND c.user_id = :userId AND q.role = 'user'
                """ + only + " ORDER BY q.created_at DESC LIMIT :limit",
                owner(companyId, userId).addValue("limit", limit),
                (rs, i) -> new AskedQuestion(rs.getObject("id", UUID.class),
                        rs.getObject("conversation_id", UUID.class), rs.getString("content"),
                        rs.getObject("created_at", LocalDateTime.class), rs.getBoolean("unanswered"),
                        rs.getString("feedback")));
    }

    private record Candidate(UUID id, List<String> names) {
    }

    @Override
    public List<SampleConversation> sample(UUID companyId, LocalDateTime since, int conversations, int messages) {
        MapSqlParameterSource params = company(companyId).addValue("since", since)
                .addValue("conversations", conversations).addValue("messages", messages);
        List<Candidate> chosen = jdbc.query("""
                SELECT c.id, ct.first_name, ct.last_name,
                       (SELECT STRING_AGG(DISTINCT m.sender_name, '|') FROM omnichannel_messages m
                         WHERE m.conversation_id = c.id AND m.sender_name IS NOT NULL) AS senders
                  FROM omnichannel_conversations c
                  LEFT JOIN contacts ct ON ct.id = c.contact_id
                 WHERE c.company_id = :companyId AND NOT c.is_group AND c.last_message_at >= :since
                   AND NOT EXISTS (SELECT 1 FROM omnichannel_ignored_contacts ig
                                    WHERE ig.company_id = c.company_id
                                      AND ig.phone = regexp_replace(c.external_phone, '\\D', '', 'g'))
                   AND (SELECT COUNT(*) FROM omnichannel_messages m WHERE m.conversation_id = c.id
                           AND m.type = 'TEXT' AND m.origin IN ('CONTACT', 'AGENT', 'AI')) >= 4
                 ORDER BY c.last_message_at DESC LIMIT :conversations
                """, params, (rs, i) -> new Candidate(rs.getObject("id", UUID.class),
                names(rs.getString("first_name"), rs.getString("last_name"), rs.getString("senders"))));
        List<SampleConversation> result = new ArrayList<>();
        for (Candidate candidate : chosen) {
            List<SampleMessage> lines = new ArrayList<>(jdbc.query("""
                    SELECT m.direction, m.body FROM omnichannel_messages m
                     WHERE m.conversation_id = :id AND m.type = 'TEXT' AND m.body IS NOT NULL
                       AND m.origin IN ('CONTACT', 'AGENT', 'AI') AND m.created_at >= :since
                     ORDER BY m.created_at DESC LIMIT :messages
                    """, params.addValue("id", candidate.id()),
                    (rs, i) -> new SampleMessage("INBOUND".equals(rs.getString("direction")), rs.getString("body"))));
            Collections.reverse(lines);
            result.add(new SampleConversation(candidate.id(), candidate.names(), lines));
        }
        return result;
    }

    @Override
    public UUID startConsent(UUID companyId, UUID userId, String userName, String legalBasis, String termsVersion,
                             int sampleDays, BigDecimal estimatedCost) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO assistant_history_consents (id, company_id, user_id, user_name, legal_basis,
                    terms_version, sample_days, estimated_cost_brl)
                VALUES (:id, :companyId, :userId, :userName, :legalBasis, :terms, :days, CAST(:estimated AS NUMERIC))
                """, owner(companyId, userId).addValue("id", id).addValue("userName", userName)
                .addValue("legalBasis", legalBasis).addValue("terms", termsVersion).addValue("days", sampleDays)
                .addValue("estimated", estimatedCost));
        return id;
    }

    @Override
    public void finishConsent(UUID companyId, UUID consentId, String status, int conversationsRead,
                              BigDecimal cost) {
        jdbc.update("""
                UPDATE assistant_history_consents
                   SET status = :status, conversations_read = :total, actual_cost_brl = CAST(:cost AS NUMERIC),
                       finished_at = LOCALTIMESTAMP
                 WHERE id = :id AND company_id = :companyId
                """, company(companyId).addValue("id", consentId).addValue("status", status)
                .addValue("total", conversationsRead).addValue("cost", cost));
    }

    @Override
    public List<Consent> consents(UUID companyId, int limit) {
        return jdbc.query("""
                SELECT h.id, h.user_name, h.conversations_read, h.actual_cost_brl, h.status, h.created_at
                  FROM assistant_history_consents h
                 WHERE h.company_id = :companyId ORDER BY h.created_at DESC LIMIT :limit
                """, company(companyId).addValue("limit", limit),
                (rs, i) -> new Consent(rs.getObject("id", UUID.class), rs.getString("user_name"),
                        rs.getInt("conversations_read"), rs.getBigDecimal("actual_cost_brl"),
                        rs.getString("status"), rs.getObject("created_at", LocalDateTime.class)));
    }

    @Override
    public void addSuggestion(UUID companyId, UUID consentId, String question, String answer) {
        jdbc.update("INSERT INTO assistant_history_suggestions (company_id, consent_id, question, answer)"
                + " VALUES (:companyId, :consentId, :question, :answer)", company(companyId)
                .addValue("consentId", consentId).addValue("question", question).addValue("answer", answer));
    }

    @Override
    public List<Suggestion> pendingSuggestions(UUID companyId) {
        return jdbc.query("""
                SELECT s.id, s.question, s.answer, s.created_at FROM assistant_history_suggestions s
                 WHERE s.company_id = :companyId AND s.status = 'PENDING' ORDER BY s.created_at, s.id LIMIT 100
                """, company(companyId), (rs, i) -> new Suggestion(rs.getObject("id", UUID.class),
                rs.getString("question"), rs.getString("answer"), rs.getObject("created_at", LocalDateTime.class)));
    }

    @Override
    public Optional<Suggestion> decide(UUID companyId, UUID suggestionId, UUID userId, boolean approved) {
        return jdbc.query("""
                UPDATE assistant_history_suggestions
                   SET status = :status, decided_by = :userId, decided_at = LOCALTIMESTAMP
                 WHERE id = :id AND company_id = :companyId AND status = 'PENDING'
                RETURNING id, question, answer, created_at
                """, owner(companyId, userId).addValue("id", suggestionId)
                .addValue("status", approved ? "APPROVED" : "REJECTED"),
                (rs, i) -> new Suggestion(rs.getObject("id", UUID.class), rs.getString("question"),
                        rs.getString("answer"), rs.getObject("created_at", LocalDateTime.class)))
                .stream().findFirst();
    }

    @Override
    public void addKnowledge(UUID companyId, UUID userId, UUID suggestionId, String question, String answer) {
        jdbc.update("INSERT INTO assistant_knowledge (company_id, suggestion_id, question, answer, created_by)"
                + " VALUES (:companyId, :suggestionId, :question, :answer, :userId)", owner(companyId, userId)
                .addValue("suggestionId", suggestionId).addValue("question", question).addValue("answer", answer));
    }

    @Override
    public List<KnowledgeEntry> searchKnowledge(UUID companyId, String words, int limit) {
        if (words == null || words.isBlank()) {
            return List.of();
        }
        return jdbc.query("SELECT k.question, k.answer FROM assistant_knowledge k WHERE k.company_id = :companyId"
                        + " AND numnode(plainto_tsquery('portuguese', :q)) > 0 AND " + KNOWLEDGE_TEXT + " @@ "
                        + ANY_WORD + " ORDER BY ts_rank(" + KNOWLEDGE_TEXT + ", " + ANY_WORD
                        + ") DESC, k.created_at DESC LIMIT :limit",
                company(companyId).addValue("q", words).addValue("limit", limit),
                (rs, i) -> new KnowledgeEntry(rs.getString("question"), rs.getString("answer")));
    }

    private static List<String> names(String first, String last, String senders) {
        return Stream.concat(Stream.of(first, last).filter(Objects::nonNull),
                senders == null ? Stream.empty() : Stream.of(senders.split("\\|"))).toList();
    }

    private static MapSqlParameterSource company(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }

    private static MapSqlParameterSource owner(UUID companyId, UUID userId) {
        return company(companyId).addValue("userId", userId);
    }
}
