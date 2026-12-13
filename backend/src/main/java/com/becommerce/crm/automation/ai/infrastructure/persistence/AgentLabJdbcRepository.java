package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AgentLabRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Versões, modo sombra e conjunto de teste dos agentes, via JDBC. */
@Repository
public class AgentLabJdbcRepository implements AgentLabRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public AgentLabJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Version> versions(UUID companyId, UUID agentProfileId) {
        return jdbc.query("""
                SELECT id, version_number, snapshot::text AS snapshot, created_by, created_at
                FROM agent_profile_versions WHERE company_id = :c AND agent_profile_id = :a
                ORDER BY version_number DESC LIMIT 100
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId), this::version);
    }

    @Override
    public Optional<Version> version(UUID companyId, UUID agentProfileId, UUID versionId) {
        return jdbc.query("""
                SELECT id, version_number, snapshot::text AS snapshot, created_by, created_at
                FROM agent_profile_versions WHERE company_id = :c AND agent_profile_id = :a AND id = :v
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId)
                .addValue("v", versionId), this::version).stream().findFirst();
    }

    @Override
    public Version addVersion(UUID companyId, UUID agentProfileId, String snapshotJson, UUID createdBy) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO agent_profile_versions (id, company_id, agent_profile_id, version_number, snapshot,
                    created_by)
                VALUES (:id, :c, :a,
                    (SELECT COALESCE(MAX(version_number), 0) + 1 FROM agent_profile_versions
                      WHERE agent_profile_id = :a),
                    CAST(:s AS jsonb), :u)
                """, new MapSqlParameterSource("id", id).addValue("c", companyId).addValue("a", agentProfileId)
                .addValue("s", snapshotJson).addValue("u", createdBy));
        return version(companyId, agentProfileId, id).orElseThrow();
    }

    @Override
    public void addShadowLog(UUID companyId, UUID agentProfileId, UUID conversationId, UUID inboundMessageId,
                             String suggestedReply) {
        jdbc.update("""
                INSERT INTO agent_shadow_logs (company_id, agent_profile_id, conversation_id, inbound_message_id,
                    suggested_reply)
                VALUES (:c, :a, :conv, :m, :r)
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId)
                .addValue("conv", conversationId).addValue("m", inboundMessageId).addValue("r", suggestedReply));
    }

    @Override
    public List<ShadowLog> shadowLogs(UUID companyId, UUID agentProfileId, int limit) {
        // A resposta da equipe é a primeira mensagem humana enviada depois da sugestão.
        return jdbc.query("""
                SELECT l.id, l.conversation_id, l.suggested_reply, l.created_at,
                       COALESCE(l.human_reply, (SELECT m.body FROM omnichannel_messages m
                           WHERE m.conversation_id = l.conversation_id AND m.direction = 'OUTBOUND'
                             AND m.sent_by = 'HUMAN' AND m.created_at >= l.created_at
                           ORDER BY m.created_at LIMIT 1)) AS human_reply
                FROM agent_shadow_logs l WHERE l.company_id = :c AND l.agent_profile_id = :a
                ORDER BY l.created_at DESC LIMIT :limit
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId).addValue("limit", limit),
                (rs, i) -> new ShadowLog(rs.getObject("id", UUID.class), rs.getObject("conversation_id", UUID.class),
                        rs.getString("suggested_reply"), rs.getString("human_reply"),
                        AgentProfileJdbcRepository.instant(rs, "created_at")));
    }

    @Override
    public List<SuiteConversation> suite(UUID companyId, UUID agentProfileId) {
        return jdbc.query("""
                SELECT c.id, NULLIF(TRIM(CONCAT_WS(' ', ct.first_name, ct.last_name)), '') AS name,
                       c.external_phone, c.last_message_at
                FROM agent_test_suite_conversations s
                JOIN omnichannel_conversations c ON c.id = s.conversation_id
                LEFT JOIN contacts ct ON ct.id = c.contact_id
                WHERE s.company_id = :c AND s.agent_profile_id = :a
                ORDER BY s.added_at
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId), (rs, i) ->
                new SuiteConversation(rs.getObject("id", UUID.class), rs.getString("name"),
                        rs.getString("external_phone"), AgentProfileJdbcRepository.instant(rs, "last_message_at")));
    }

    @Override
    public void addToSuite(UUID companyId, UUID agentProfileId, UUID conversationId) {
        jdbc.update("""
                INSERT INTO agent_test_suite_conversations (company_id, agent_profile_id, conversation_id)
                SELECT :c, :a, c.id FROM omnichannel_conversations c WHERE c.company_id = :c AND c.id = :conv
                ON CONFLICT DO NOTHING
                """, new MapSqlParameterSource("c", companyId).addValue("a", agentProfileId)
                .addValue("conv", conversationId));
    }

    @Override
    public void removeFromSuite(UUID companyId, UUID agentProfileId, UUID conversationId) {
        jdbc.update("DELETE FROM agent_test_suite_conversations WHERE company_id = :c AND agent_profile_id = :a "
                + "AND conversation_id = :conv", new MapSqlParameterSource("c", companyId)
                .addValue("a", agentProfileId).addValue("conv", conversationId));
    }

    @Override
    public List<SuiteConversation> candidates(UUID companyId, int limit) {
        return jdbc.query("""
                SELECT c.id, NULLIF(TRIM(CONCAT_WS(' ', ct.first_name, ct.last_name)), '') AS name,
                       c.external_phone, c.last_message_at
                FROM omnichannel_conversations c
                LEFT JOIN contacts ct ON ct.id = c.contact_id
                WHERE c.company_id = :c AND c.is_group = FALSE
                  AND EXISTS (SELECT 1 FROM omnichannel_messages m WHERE m.conversation_id = c.id AND m.sent_by = 'AI')
                ORDER BY c.last_message_at DESC NULLS LAST LIMIT :limit
                """, new MapSqlParameterSource("c", companyId).addValue("limit", limit), (rs, i) ->
                new SuiteConversation(rs.getObject("id", UUID.class), rs.getString("name"),
                        rs.getString("external_phone"), AgentProfileJdbcRepository.instant(rs, "last_message_at")));
    }

    @Override
    public List<TranscriptLine> transcript(UUID companyId, UUID conversationId, int limit) {
        List<TranscriptLine> lines = jdbc.query("""
                SELECT direction, body, created_at FROM omnichannel_messages
                WHERE company_id = :c AND conversation_id = :conv AND body IS NOT NULL AND body <> ''
                ORDER BY created_at DESC LIMIT :limit
                """, new MapSqlParameterSource("c", companyId).addValue("conv", conversationId)
                .addValue("limit", limit), (rs, i) -> new TranscriptLine("INBOUND".equals(rs.getString("direction")),
                rs.getString("body"), AgentProfileJdbcRepository.instant(rs, "created_at")));
        java.util.Collections.reverse(lines);
        return lines;
    }

    private Version version(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        return new Version(rs.getObject("id", UUID.class), rs.getInt("version_number"), rs.getString("snapshot"),
                rs.getObject("created_by", UUID.class), AgentProfileJdbcRepository.instant(rs, "created_at"));
    }
}
