package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.agent.knowledge.KnowledgeChunker;
import com.becommerce.crm.automation.ai.application.port.output.KnowledgeRepository;
import com.becommerce.crm.automation.ai.domain.KnowledgeDocument;
import com.becommerce.crm.automation.ai.domain.UnansweredQuestion;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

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

    private static final String SEARCH_SCOPE = "d.company_id = :c AND d.is_active AND d.processing_status = 'READY' "
            + "AND (d.agent_profile_id IS NULL OR d.agent_profile_id = :agent) ";
    private static final String SEARCH_COLUMNS = "d.id, d.company_id, d.agent_profile_id, d.source_type, "
            + "d.is_active, d.created_at, d.topic_id, d.source_url, d.processing_status, ";

    /** Trechos (V216) e, sem trechos ainda, o documento inteiro; o título do trecho leva o da seção. */
    private static final String SEARCH_SQL = "SELECT * FROM ("
            + "SELECT " + SEARCH_COLUMNS + "CASE WHEN ch.heading IS NULL OR ch.heading = d.title THEN d.title "
            + "ELSE left(d.title || ' › ' || ch.heading, 200) END AS title, ch.content, ch.position, "
            + "ts_rank(ch.search_vector, " + OR_QUERY + ") AS rank "
            + "FROM ai_knowledge_chunks ch JOIN ai_knowledge_documents d ON d.id = ch.document_id "
            + "WHERE ch.company_id = :c AND " + SEARCH_SCOPE
            + "AND ch.search_vector @@ " + OR_QUERY
            + " UNION ALL "
            + "SELECT " + SEARCH_COLUMNS + "d.title, d.content, 0 AS position, "
            + "ts_rank(d.search_vector, " + OR_QUERY + ") AS rank "
            + "FROM ai_knowledge_documents d WHERE " + SEARCH_SCOPE
            + "AND NOT EXISTS (SELECT 1 FROM ai_knowledge_chunks x WHERE x.document_id = d.id) "
            + "AND d.search_vector @@ " + OR_QUERY
            + ") found WHERE numnode(plainto_tsquery('portuguese', :q)) > 0 "
            + "ORDER BY rank DESC, created_at DESC, position LIMIT :limit";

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
    @Transactional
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
        KnowledgeDocument saved = findDocument(d.companyId(), d.id()).orElseThrow();
        writeChunks(saved);
        return saved;
    }

    @Override
    @Transactional
    public boolean rechunk(UUID companyId, UUID documentId) {
        return findDocument(companyId, documentId).map(d -> {
            writeChunks(d);
            return true;
        }).orElse(false);
    }

    /**
     * Refaz os trechos do documento (V216). Só documentos prontos têm trechos; um texto que não rende trecho
     * nenhum vira um trecho com o título, para o reprocessamento não voltar a ele.
     */
    void writeChunks(KnowledgeDocument d) {
        MapSqlParameterSource doc = new MapSqlParameterSource("c", d.companyId()).addValue("doc", d.id());
        jdbc.update("DELETE FROM ai_knowledge_chunks WHERE company_id = :c AND document_id = :doc", doc);
        if (!"READY".equals(d.processingStatus())) {
            return;
        }
        List<KnowledgeChunker.Chunk> chunks = KnowledgeChunker.split(d.content());
        if (chunks.isEmpty()) {
            chunks = List.of(new KnowledgeChunker.Chunk(0, null, d.title()));
        }
        MapSqlParameterSource[] rows = chunks.stream().map(ch -> new MapSqlParameterSource("c", d.companyId())
                .addValue("doc", d.id()).addValue("pos", ch.position())
                .addValue("heading", ch.heading()).addValue("content", ch.content()))
                .toArray(MapSqlParameterSource[]::new);
        jdbc.batchUpdate("INSERT INTO ai_knowledge_chunks (company_id, document_id, position, heading, content) "
                + "VALUES (:c, :doc, :pos, :heading, :content)", rows);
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

    /**
     * Busca nos trechos dos documentos (V216); o título do documento e o da seção voltam como título do
     * trecho. Documento ainda sem trechos (antes do reprocessamento) entra inteiro, como antes.
     */
    @Override
    public List<KnowledgeDocument> search(UUID companyId, UUID agentProfileId, String query, int limit) {
        String q = sanitize(query);
        if (q.isEmpty()) {
            return List.of();
        }
        return jdbc.query(SEARCH_SQL,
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
