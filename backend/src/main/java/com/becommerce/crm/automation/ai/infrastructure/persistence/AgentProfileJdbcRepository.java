package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AgentProfileRepository;
import com.becommerce.crm.automation.ai.domain.AgentProfile;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Perfis de agente via JDBC (colunas JSONB de regras). Sempre filtra por empresa, além do RLS. */
@Repository
public class AgentProfileJdbcRepository implements AgentProfileRepository {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() { };

    private static final String COLUMNS = """
            id, company_id, name, description, persona, objective, tone, instructions, avatar_category,
            avatar_id, category, rules_conversation::text AS rules_conversation,
            rules_system::text AS rules_system, rules_voice::text AS rules_voice, voice_enabled,
            next_agent_profile_id, template_code, is_active, is_default, created_at, updated_at""";

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public AgentProfileJdbcRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public List<AgentProfile> findAll(UUID companyId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM agent_profiles WHERE company_id = :c "
                + "ORDER BY is_default DESC, created_at", new MapSqlParameterSource("c", companyId), rowMapper());
    }

    @Override
    public Optional<AgentProfile> findById(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM agent_profiles WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id), rowMapper()).stream().findFirst();
    }

    @Override
    public Optional<AgentProfile> findDefault(UUID companyId) {
        return jdbc.query("SELECT " + COLUMNS + " FROM agent_profiles WHERE company_id = :c AND is_default",
                new MapSqlParameterSource("c", companyId), rowMapper()).stream().findFirst();
    }

    @Override
    public AgentProfile save(AgentProfile p) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("id", p.id())
                .addValue("c", p.companyId())
                .addValue("name", p.name())
                .addValue("description", p.description())
                .addValue("persona", p.persona())
                .addValue("objective", p.objective())
                .addValue("tone", p.tone())
                .addValue("instructions", p.instructions())
                .addValue("avatarCategory", p.avatarCategory())
                .addValue("avatarId", p.avatarId())
                .addValue("category", p.category())
                .addValue("rc", json(p.rulesConversation()))
                .addValue("rs", json(p.rulesSystem()))
                .addValue("rv", json(p.rulesVoice()))
                .addValue("voice", p.voiceEnabled())
                .addValue("next", p.nextAgentProfileId())
                .addValue("template", p.templateCode())
                .addValue("active", p.active())
                .addValue("def", p.isDefault());
        if (p.isDefault()) {
            jdbc.update("UPDATE agent_profiles SET is_default = FALSE WHERE company_id = :c AND id <> :id "
                    + "AND is_default", params);
        }
        jdbc.update("""
                INSERT INTO agent_profiles (id, company_id, name, description, persona, objective, tone,
                    instructions, avatar_category, avatar_id, category, rules_conversation, rules_system,
                    rules_voice, voice_enabled, next_agent_profile_id, template_code, is_active, is_default, status)
                VALUES (:id, :c, :name, :description, :persona, :objective, :tone, :instructions,
                    :avatarCategory, :avatarId, :category, CAST(:rc AS jsonb), CAST(:rs AS jsonb),
                    CAST(:rv AS jsonb), :voice, :next, :template, :active, :def,
                    CASE WHEN :active THEN 'LIGADO' ELSE 'RASCUNHO' END)
                ON CONFLICT (id) DO UPDATE SET
                    name = EXCLUDED.name, description = EXCLUDED.description, persona = EXCLUDED.persona,
                    objective = EXCLUDED.objective, tone = EXCLUDED.tone, instructions = EXCLUDED.instructions,
                    avatar_category = EXCLUDED.avatar_category, avatar_id = EXCLUDED.avatar_id,
                    category = EXCLUDED.category, rules_conversation = EXCLUDED.rules_conversation,
                    rules_system = EXCLUDED.rules_system, rules_voice = EXCLUDED.rules_voice,
                    voice_enabled = EXCLUDED.voice_enabled, next_agent_profile_id = EXCLUDED.next_agent_profile_id,
                    template_code = EXCLUDED.template_code, is_active = EXCLUDED.is_active,
                    is_default = EXCLUDED.is_default, updated_at = now(),
                    status = CASE
                        WHEN EXCLUDED.is_active AND NOT agent_profiles.is_active THEN 'LIGADO'
                        WHEN NOT EXCLUDED.is_active AND agent_profiles.is_active THEN 'PAUSADO'
                        ELSE agent_profiles.status END
                WHERE agent_profiles.company_id = EXCLUDED.company_id
                """, params);
        return findById(p.companyId(), p.id()).orElseThrow();
    }

    @Override
    public boolean usedByEmailCampaign(UUID companyId, UUID id) {
        // Só campanhas que ainda vão enviar: as encerradas ficam com o agente nulo (FK SET NULL).
        return !jdbc.queryForList("""
                SELECT 1 FROM campaign_channels ch JOIN campaigns c ON c.id = ch.campaign_id
                 WHERE ch.company_id = :c AND ch.agent_profile_id = :id
                   AND c.status IN ('DRAFT', 'SCHEDULED', 'RUNNING')
                 LIMIT 1""",
                new MapSqlParameterSource("c", companyId).addValue("id", id)).isEmpty();
    }

    @Override
    public void delete(UUID companyId, UUID id) {
        jdbc.update("DELETE FROM agent_profiles WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id));
    }

    @Override
    public List<ChannelLink> findChannels(UUID companyId) {
        return jdbc.query("""
                SELECT id, name, external_id, status, type, agent_profile_id
                FROM omnichannel_channels WHERE company_id = :c ORDER BY name
                """, new MapSqlParameterSource("c", companyId), (rs, i) -> new ChannelLink(
                rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("external_id"),
                rs.getString("status"), rs.getString("type"), rs.getObject("agent_profile_id", UUID.class)));
    }

    @Override
    public void linkChannel(UUID companyId, UUID channelId, UUID agentProfileId) {
        jdbc.update("UPDATE omnichannel_channels SET agent_profile_id = :p WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", channelId).addValue("p", agentProfileId));
    }

    @Override
    public Optional<UUID> findChannelProfileId(UUID companyId, UUID channelId) {
        return jdbc.query("SELECT agent_profile_id FROM omnichannel_channels WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", channelId),
                (rs, i) -> rs.getObject(1, UUID.class)).stream().filter(java.util.Objects::nonNull).findFirst();
    }

    @Override
    public Optional<UUID> findConversationProfileId(UUID companyId, UUID conversationId) {
        return jdbc.query("SELECT agent_profile_id FROM omnichannel_conversations WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", conversationId),
                (rs, i) -> rs.getObject(1, UUID.class)).stream().filter(java.util.Objects::nonNull).findFirst();
    }

    @Override
    public void setConversationProfile(UUID companyId, UUID conversationId, UUID agentProfileId) {
        jdbc.update("UPDATE omnichannel_conversations SET agent_profile_id = :p WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", conversationId)
                        .addValue("p", agentProfileId));
    }

    @Override
    public long countAiConversations(UUID companyId, int days) {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(DISTINCT conversation_id) FROM omnichannel_messages
                WHERE company_id = :c AND sent_by = 'AI' AND created_at >= now() - make_interval(days => :d)
                """, new MapSqlParameterSource("c", companyId).addValue("d", days), Long.class);
        return count == null ? 0L : count;
    }

    private RowMapper<AgentProfile> rowMapper() {
        return (rs, i) -> new AgentProfile(
                rs.getObject("id", UUID.class),
                rs.getObject("company_id", UUID.class),
                rs.getString("name"),
                rs.getString("description"),
                rs.getString("persona"),
                rs.getString("objective"),
                rs.getString("tone"),
                rs.getString("instructions"),
                rs.getString("avatar_category"),
                rs.getString("avatar_id"),
                rs.getString("category"),
                list(rs.getString("rules_conversation")),
                list(rs.getString("rules_system")),
                list(rs.getString("rules_voice")),
                rs.getBoolean("voice_enabled"),
                rs.getObject("next_agent_profile_id", UUID.class),
                rs.getString("template_code"),
                rs.getBoolean("is_active"),
                rs.getBoolean("is_default"),
                instant(rs, "created_at"),
                instant(rs, "updated_at"));
    }

    private List<String> list(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, STRING_LIST);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private String json(List<String> values) {
        try {
            return mapper.writeValueAsString(values == null ? List.of() : values);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar regras do agente", e);
        }
    }

    static Instant instant(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toInstant();
    }
}
