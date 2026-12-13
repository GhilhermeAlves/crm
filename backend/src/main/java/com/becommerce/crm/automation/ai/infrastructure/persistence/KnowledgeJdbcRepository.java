package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.becommerce.crm.automation.ai.domain.UnansweredQuestion;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Base de conhecimento (full-text em português) e perguntas sem resposta, via JDBC. */
@Repository
public class KnowledgeJdbcRepository implements KnowledgeRepository {

    private static final String DOC_COLUMNS =
            "id, company_id, agent_profile_id, title, content, source_type, is_active, created_at, topic_id, source_url, "
            + "processing_status";
    private static final String QUESTION_COLUMNS =
            "id, company_id, agent_profile_id, conversation_id, question_text, answer_text, status, created_at";

    /**
     * Consulta OR das palavras da mensagem: o plainto_tsquery normaliza (stemming,
     * stopwords) e junta com AND; trocamos por OR para achar trechos parciais.
     */
    private static final String OR_QUERY =
            "to_tsquery('portuguese', replace(plainto_tsquery('portuguese', :q)::text, '&', '|'))";

    private final NamedParameterJdbcTemplate jdbc;

    public KnowledgeJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<KnowledgeDocument> findDocuments(UUID companyId) {
        return jdbc.query("SELECT " + DOC_COLUMNS + " FROM ai_knowledge_documents WHERE company_id = :c "
                + "ORDER BY created_at DESC", new MapSqlParameterSource("c", companyId), DOC_MAPPER);
    }

    @Override
    public Optional<KnowledgeDocument> findDocument(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + DOC_COLUMNS + " FROM ai_knowledge_documents WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id), DOC_MAPPER).stream().findFirst();
    }

    @Override
    public KnowledgeDocument saveDocument(KnowledgeDocument d) {
        jdbc.update("""
                INSERT INTO ai_knowledge_documents (id, company_id, agent_profile_id, title, content, source_type,
                    is_active, topic_id, source_url, processing_status)
                VALUES (:id, :c, :agent, :title, :content, :source, :active, :topic, :url, :processing)
                ON CONFLICT (id) DO UPDATE SET agent_profile_id = EXCLUDED.agent_profile_id,
                    topic_id = EXCLUDED.topic_id, source_url = EXCLUDED.source_url,
                    processing_status = EXCLUDED.processing_status,
                    title = EXCLUDED.title, content = EXCLUDED.content, source_type = EXCLUDED.source_type,
                    is_active = EXCLUDED.is_active, updated_at = now()
                WHERE ai_knowledge_documents.company_id = EXCLUDED.company_id
                """, new MapSqlParameterSource()
                .addValue("id", d.id()).addValue("c", d.companyId()).addValue("agent", d.agentProfileId())
                .addValue("title", d.title()).addValue("content", d.content())
                .addValue("source", d.sourceType()).addValue("active", d.active())
                .addValue("topic", d.topicId()).addValue("url", d.sourceUrl())
                .addValue("processing", d.processingStatus() == null ? "READY" : d.processingStatus()));
        return findDocument(d.companyId(), d.id()).orElseThrow();
    }

    @Override
    public void deleteDocument(UUID companyId, UUID id) {
        jdbc.update("DELETE FROM ai_knowledge_documents WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id));
    }

    @Override
    public long countActiveDocuments(UUID companyId) {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM ai_knowledge_documents WHERE company_id = :c AND is_active",
                new MapSqlParameterSource("c", companyId), Long.class);
        return n == null ? 0L : n;
    }

    @Override
    public List<KnowledgeDocument> search(UUID companyId, UUID agentProfileId, String query, int limit) {
        String q = sanitize(query);
        if (q.isEmpty()) {
            return List.of();
        }
        return jdbc.query("SELECT " + DOC_COLUMNS + ", ts_rank(search_vector, " + OR_QUERY + ") AS rank "
                + "FROM ai_knowledge_documents "
                + "WHERE company_id = :c AND is_active AND processing_status = 'READY' "
                + "AND (agent_profile_id IS NULL OR agent_profile_id = :agent) "
                + "AND numnode(plainto_tsquery('portuguese', :q)) > 0 "
                + "AND search_vector @@ " + OR_QUERY + " "
                + "ORDER BY rank DESC, created_at DESC LIMIT :limit",
                new MapSqlParameterSource("c", companyId).addValue("agent", agentProfileId)
                        .addValue("q", q).addValue("limit", limit), DOC_MAPPER);
    }

    /**
     * Deixa só letras, números e espaços: o texto vira palavras soltas para o
     * plainto_tsquery, sem nenhum caractere que mude a sintaxe do tsquery depois
     * da troca de AND por OR. Mensagem só com pontuação vira vazia.
     */
    static String sanitize(String query) {
        if (query == null) {
            return "";
        }
        return query.replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    @Override
    public List<UnansweredQuestion> findQuestions(UUID companyId, String status) {
        MapSqlParameterSource params = new MapSqlParameterSource("c", companyId).addValue("s", status);
        return jdbc.query("SELECT " + QUESTION_COLUMNS + " FROM ai_unanswered_questions WHERE company_id = :c "
                + "AND (CAST(:s AS VARCHAR) IS NULL OR status = :s) ORDER BY created_at DESC LIMIT 200",
                params, QUESTION_MAPPER);
    }

    @Override
    public Optional<UnansweredQuestion> findQuestion(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + QUESTION_COLUMNS + " FROM ai_unanswered_questions "
                        + "WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id), QUESTION_MAPPER).stream().findFirst();
    }

    @Override
    public UnansweredQuestion saveQuestion(UnansweredQuestion q) {
        jdbc.update("""
                INSERT INTO ai_unanswered_questions (id, company_id, agent_profile_id, conversation_id,
                    question_text, answer_text, status)
                VALUES (:id, :c, :agent, :conv, :question, :answer, :status)
                ON CONFLICT (id) DO UPDATE SET answer_text = EXCLUDED.answer_text, status = EXCLUDED.status,
                    resolved_at = CASE WHEN EXCLUDED.status = 'OPEN' THEN NULL ELSE now() END
                WHERE ai_unanswered_questions.company_id = EXCLUDED.company_id
                """, new MapSqlParameterSource()
                .addValue("id", q.id()).addValue("c", q.companyId()).addValue("agent", q.agentProfileId())
                .addValue("conv", q.conversationId()).addValue("question", q.questionText())
                .addValue("answer", q.answerText()).addValue("status", q.status()));
        return findQuestion(q.companyId(), q.id()).orElseThrow();
    }

    @Override
    public List<Topic> topics(UUID companyId, UUID agentProfileId) {
        return jdbc.query("""
                SELECT id, agent_profile_id, name, created_at FROM ai_knowledge_topics
                WHERE company_id = :c AND (agent_profile_id IS NULL OR agent_profile_id = :a) ORDER BY name
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId), (rs, i) ->
                new Topic(rs.getObject("id", UUID.class), rs.getObject("agent_profile_id", UUID.class),
                        rs.getString("name"), AgentProfileJdbcRepository.instant(rs, "created_at")));
    }

    @Override
    public Topic addTopic(UUID companyId, UUID agentProfileId, String name) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO ai_knowledge_topics (id, company_id, agent_profile_id, name) "
                + "VALUES (:id, :c, :a, :n)", new MapSqlParameterSource("id", id).addValue("c", companyId)
                .addValue("a", agentProfileId).addValue("n", name));
        return new Topic(id, agentProfileId, name, java.time.Instant.now());
    }

    @Override
    public void deleteTopic(UUID companyId, UUID id) {
        jdbc.update("DELETE FROM ai_knowledge_topics WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id));
    }

    @Override
    public List<UnansweredQuestion> recentQuestions(UUID companyId, UUID agentProfileId, int days) {
        return jdbc.query("SELECT " + QUESTION_COLUMNS + " FROM ai_unanswered_questions WHERE company_id = :c "
                + "AND status = 'OPEN' AND agent_profile_id = :a "
                + "AND created_at >= now() - make_interval(days => :d) ORDER BY created_at DESC",
                new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId).addValue("d", days),
                QUESTION_MAPPER);
    }

    @Override
    public boolean existsOpenQuestion(UUID companyId, UUID conversationId, String questionText) {
        Boolean exists = jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM ai_unanswered_questions WHERE company_id = :c AND status = 'OPEN'
                    AND conversation_id IS NOT DISTINCT FROM :conv AND question_text = :q)
                """, new MapSqlParameterSource("c", companyId).addValue("conv", conversationId)
                .addValue("q", questionText), Boolean.class);
        return Boolean.TRUE.equals(exists);
    }

    private static final RowMapper<KnowledgeDocument> DOC_MAPPER = (rs, i) -> new KnowledgeDocument(
            rs.getObject("id", UUID.class),
            rs.getObject("company_id", UUID.class),
            rs.getObject("agent_profile_id", UUID.class),
            rs.getString("title"),
            rs.getString("content"),
            rs.getString("source_type"),
            rs.getBoolean("is_active"),
            AgentProfileJdbcRepository.instant(rs, "created_at"),
            rs.getObject("topic_id", UUID.class),
            rs.getString("source_url"),
            rs.getString("processing_status"));

    private static final RowMapper<UnansweredQuestion> QUESTION_MAPPER = (rs, i) -> new UnansweredQuestion(
            rs.getObject("id", UUID.class),
            rs.getObject("company_id", UUID.class),
            rs.getObject("agent_profile_id", UUID.class),
            rs.getObject("conversation_id", UUID.class),
            rs.getString("question_text"),
            rs.getString("answer_text"),
            rs.getString("status"),
            AgentProfileJdbcRepository.instant(rs, "created_at"));
}
