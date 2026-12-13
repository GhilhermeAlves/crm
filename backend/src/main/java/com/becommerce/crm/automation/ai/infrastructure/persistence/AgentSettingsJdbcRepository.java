package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AgentSettingsRepository;
import com.becommerce.crm.automation.ai.domain.AgentSettings;
import com.becommerce.crm.automation.ai.domain.AgentSettings.AgentIntent;
import com.becommerce.crm.automation.ai.domain.AgentSettings.BehaviorFlags;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Colunas V203 de agent_profiles e métricas por agente, via JDBC. */
@Repository
public class AgentSettingsJdbcRepository implements AgentSettingsRepository {

    private static final TypeReference<List<String>> STRINGS = new TypeReference<>() { };
    private static final TypeReference<List<AgentIntent>> INTENTS = new TypeReference<>() { };

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public AgentSettingsJdbcRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.mapper = mapper;
    }

    @Override
    public Optional<AgentSettings> find(UUID companyId, UUID id) {
        return jdbc.query("""
                SELECT status, avatar_url, model_name, temperature, greeting_message, tone_of_voice, response_length,
                       language_mode, memory_window, behavior_flags::text AS behavior_flags, business_hours_mode,
                       out_of_hours_action, typing_wait_seconds, forbidden_topics::text AS forbidden_topics,
                       max_fallback_attempts, last_tested_at, shadow_mode_enabled, voice_name, answer_calls,
                       call_voice, call_pace, intents::text AS intents,
                       connected_app_categories::text AS connected_app_categories
                FROM agent_profiles WHERE company_id = :c AND id = :id
                """, new MapSqlParameterSource("c", companyId).addValue("id", id), (rs, i) -> map(rs))
                .stream().findFirst();
    }

    @Override
    public void save(UUID companyId, UUID id, AgentSettings s) {
        jdbc.update("""
                UPDATE agent_profiles SET status = :status, is_active = :active, avatar_url = :avatarUrl,
                    model_name = :model, temperature = :temperature, greeting_message = :greeting,
                    tone_of_voice = :tone, response_length = :length, language_mode = :language,
                    memory_window = :memory, behavior_flags = CAST(:flags AS jsonb),
                    business_hours_mode = :hours, out_of_hours_action = :outOfHours,
                    typing_wait_seconds = :typing, forbidden_topics = CAST(:forbidden AS jsonb),
                    max_fallback_attempts = :attempts, shadow_mode_enabled = :shadow, voice_name = :voice,
                    answer_calls = :answerCalls, call_voice = :callVoice, call_pace = :callPace,
                    intents = CAST(:intents AS jsonb), connected_app_categories = CAST(:apps AS jsonb),
                    updated_at = now()
                WHERE company_id = :c AND id = :id
                """, new MapSqlParameterSource("c", companyId).addValue("id", id)
                .addValue("status", s.status())
                .addValue("active", AgentSettings.isActiveStatus(s.status()))
                .addValue("avatarUrl", s.avatarUrl())
                .addValue("model", s.modelName())
                .addValue("temperature", s.temperature())
                .addValue("greeting", s.greetingMessage())
                .addValue("tone", s.toneOfVoice())
                .addValue("length", s.responseLength())
                .addValue("language", s.languageMode())
                .addValue("memory", s.memoryWindow())
                .addValue("flags", flagsJson(s.behaviorFlags()))
                .addValue("hours", s.businessHoursMode())
                .addValue("outOfHours", s.outOfHoursAction())
                .addValue("typing", s.typingWaitSeconds())
                .addValue("forbidden", json(s.forbiddenTopics()))
                .addValue("attempts", s.maxFallbackAttempts())
                .addValue("shadow", s.shadowModeEnabled())
                .addValue("voice", s.voiceName())
                .addValue("answerCalls", s.answerCalls())
                .addValue("callVoice", s.callVoice())
                .addValue("callPace", s.callPace())
                .addValue("intents", json(s.intents()))
                .addValue("apps", json(s.connectedAppCategories())));
    }

    @Override
    public void updateStatus(UUID companyId, UUID id, String status) {
        jdbc.update("UPDATE agent_profiles SET status = :s, is_active = :a, updated_at = now() "
                + "WHERE company_id = :c AND id = :id", new MapSqlParameterSource("c", companyId)
                .addValue("id", id).addValue("s", status).addValue("a", AgentSettings.isActiveStatus(status)));
    }

    @Override
    public void markTested(UUID companyId, UUID id) {
        jdbc.update("UPDATE agent_profiles SET last_tested_at = now() WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id));
    }

    @Override
    public void unlinkChannels(UUID companyId, UUID id) {
        jdbc.update("UPDATE omnichannel_channels SET agent_profile_id = NULL "
                + "WHERE company_id = :c AND agent_profile_id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id));
    }

    @Override
    public Map<UUID, Metrics> metrics(UUID companyId, int days) {
        Map<UUID, Metrics> out = new HashMap<>();
        // Agente da conversa: o do handoff, senão o do número, senão o padrão da empresa.
        jdbc.query("""
                WITH convs AS (
                    SELECT COALESCE(c.agent_profile_id, ch.agent_profile_id,
                                    (SELECT p.id FROM agent_profiles p WHERE p.company_id = :c AND p.is_default)) AS agent,
                           c.status,
                           EXISTS (SELECT 1 FROM omnichannel_messages m WHERE m.conversation_id = c.id
                                   AND m.sent_by = 'HUMAN') AS human
                    FROM omnichannel_conversations c
                    JOIN omnichannel_channels ch ON ch.id = c.channel_id
                    WHERE c.company_id = :c
                      AND EXISTS (SELECT 1 FROM omnichannel_messages m WHERE m.conversation_id = c.id
                                  AND m.sent_by = 'AI' AND m.created_at >= now() - make_interval(days => :d)))
                SELECT agent, COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE status = 'CLOSED' AND NOT human) AS resolved
                FROM convs WHERE agent IS NOT NULL GROUP BY agent
                """, new MapSqlParameterSource("c", companyId).addValue("d", days), rs -> {
                    out.put(rs.getObject("agent", UUID.class),
                            new Metrics(rs.getLong("total"), rs.getLong("resolved")));
                });
        return out;
    }

    @Override
    public Optional<BusinessHours> businessHours(UUID companyId) {
        return jdbc.query("""
                SELECT work_start, work_end, work_days FROM omnichannel_sla_policies
                WHERE company_id = :c AND queue_id IS NULL AND enabled AND business_hours
                LIMIT 1
                """, new MapSqlParameterSource("c", companyId), (rs, i) -> new BusinessHours(
                rs.getTime("work_start").toLocalTime(), rs.getTime("work_end").toLocalTime(),
                days(rs.getString("work_days")))).stream().findFirst();
    }

    static Set<DayOfWeek> days(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(csv.split(",")).map(String::strip).filter(s -> !s.isEmpty())
                .map(s -> DayOfWeek.of(Integer.parseInt(s))).collect(Collectors.toSet());
    }

    private AgentSettings map(ResultSet rs) throws SQLException {
        return new AgentSettings(
                rs.getString("status"),
                rs.getString("avatar_url"),
                rs.getString("model_name"),
                rs.getBigDecimal("temperature"),
                rs.getString("greeting_message"),
                rs.getString("tone_of_voice"),
                rs.getString("response_length"),
                rs.getString("language_mode"),
                rs.getInt("memory_window"),
                flags(rs.getString("behavior_flags")),
                rs.getString("business_hours_mode"),
                rs.getString("out_of_hours_action"),
                (Integer) rs.getObject("typing_wait_seconds"),
                read(rs.getString("forbidden_topics"), STRINGS),
                (Integer) rs.getObject("max_fallback_attempts"),
                AgentProfileJdbcRepository.instant(rs, "last_tested_at"),
                rs.getBoolean("shadow_mode_enabled"),
                rs.getString("voice_name"),
                rs.getBoolean("answer_calls"),
                rs.getString("call_voice"),
                rs.getString("call_pace"),
                read(rs.getString("intents"), INTENTS),
                read(rs.getString("connected_app_categories"), STRINGS));
    }

    private BehaviorFlags flags(String json) {
        try {
            JsonNode n = json == null ? null : mapper.readTree(json);
            if (n == null) {
                return BehaviorFlags.DEFAULT;
            }
            BehaviorFlags d = BehaviorFlags.DEFAULT;
            return new BehaviorFlags(n.path("use_emojis").asBoolean(d.useEmojis()),
                    n.path("handoff_on_unknown").asBoolean(d.handoffOnUnknown()),
                    n.path("can_schedule").asBoolean(d.canSchedule()),
                    n.path("debounce_messages").asBoolean(d.debounceMessages()),
                    n.path("understand_audio").asBoolean(d.understandAudio()),
                    n.path("reply_with_audio").asBoolean(d.replyWithAudio()));
        } catch (JsonProcessingException e) {
            return BehaviorFlags.DEFAULT;
        }
    }

    private String flagsJson(BehaviorFlags f) {
        ObjectNode n = mapper.createObjectNode();
        n.put("use_emojis", f.useEmojis());
        n.put("handoff_on_unknown", f.handoffOnUnknown());
        n.put("can_schedule", f.canSchedule());
        n.put("debounce_messages", f.debounceMessages());
        n.put("understand_audio", f.understandAudio());
        n.put("reply_with_audio", f.replyWithAudio());
        return n.toString();
    }

    private <T> List<T> read(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            return List.of();
        }
    }

    private String json(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Falha ao serializar configuração do agente", e);
        }
    }
}
