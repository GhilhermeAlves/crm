package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.EntryRule;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRuleResponse.ChannelOption;
import com.becommerce.crm.sales.pipeline.application.dto.NewLeadsResponse;
import com.becommerce.crm.sales.pipeline.application.dto.NewLeadsResponse.NewLead;
import com.becommerce.crm.sales.pipeline.application.port.out.LeadEntryRepository;
import com.becommerce.crm.communication.omnichannel.domain.IgnoredContact;
import com.becommerce.crm.sales.lead.domain.LeadSource;
import com.becommerce.crm.sales.lead.domain.LeadStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Repository
public class LeadEntryRepositoryImpl implements LeadEntryRepository {

    private static final String WAITING = "('NEW', 'CONTACTED', 'QUALIFIED')";

    private final NamedParameterJdbcTemplate jdbc;

    public LeadEntryRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<EntryRule> find(UUID companyId, UUID pipelineId) {
        return jdbc.query("""
                SELECT * FROM pipeline_entry_rules WHERE company_id = :companyId AND pipeline_id = :pipelineId
                """, params(companyId).addValue("pipelineId", pipelineId), (rs, n) -> rule(rs)).stream().findFirst();
    }

    @Override
    public void save(UUID companyId, UUID pipelineId, EntryRule rule) {
        String channels = rule.channelIds().stream().distinct().map(UUID::toString)
                .collect(Collectors.joining(",", "{", "}"));
        jdbc.update("""
                INSERT INTO pipeline_entry_rules (pipeline_id, company_id, enabled, target, channel_ids, only_new,
                                                  repeat_days, default_value, assigned_to)
                VALUES (:pipelineId, :companyId, :enabled, :target, CAST(:channels AS UUID[]), :onlyNew,
                        :repeatDays, :defaultValue, :assignedTo)
                ON CONFLICT (pipeline_id) DO UPDATE
                   SET enabled = EXCLUDED.enabled, target = EXCLUDED.target, channel_ids = EXCLUDED.channel_ids,
                       only_new = EXCLUDED.only_new, repeat_days = EXCLUDED.repeat_days,
                       default_value = EXCLUDED.default_value, assigned_to = EXCLUDED.assigned_to,
                       updated_at = CURRENT_TIMESTAMP
                """, params(companyId).addValue("pipelineId", pipelineId).addValue("enabled", rule.enabled())
                .addValue("target", rule.target().name()).addValue("channels", channels)
                .addValue("onlyNew", rule.onlyNew()).addValue("repeatDays", rule.repeatDays())
                .addValue("defaultValue", rule.defaultValue(), Types.NUMERIC)
                .addValue("assignedTo", rule.assignedTo(), Types.OTHER));
    }

    @Override
    public List<ChannelOption> channels(UUID companyId) {
        return jdbc.query("""
                SELECT id, name FROM omnichannel_channels WHERE company_id = :companyId ORDER BY LOWER(name)
                """, params(companyId), (rs, n) -> new ChannelOption(rs.getObject("id", UUID.class),
                rs.getString("name")));
    }

    @Override
    public Optional<ActiveRule> findActive(UUID companyId, UUID channelId) {
        return jdbc.query("""
                SELECT r.* FROM pipeline_entry_rules r
                  JOIN pipelines p ON p.id = r.pipeline_id AND p.is_active
                 WHERE r.company_id = :companyId
                   AND (cardinality(r.channel_ids) = 0 OR :channelId = ANY (r.channel_ids))
                 ORDER BY p.created_at, p.id LIMIT 1
                """, params(companyId).addValue("channelId", channelId),
                (rs, n) -> new ActiveRule(rs.getObject("pipeline_id", UUID.class), rule(rs))).stream().findFirst();
    }

    @Override
    public Optional<UUID> defaultPipeline(UUID companyId) {
        return jdbc.query("""
                SELECT p.id FROM pipelines p
                 WHERE p.company_id = :companyId AND p.is_active
                 ORDER BY p.created_at, p.id LIMIT 1
                """, params(companyId), (rs, n) -> rs.getObject("id", UUID.class)).stream().findFirst();
    }

    @Override
    public void lockEntry(UUID companyId) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(:key, 0))",
                new MapSqlParameterSource("key", "lead-entry:" + companyId), rs -> { });
    }

    @Override
    public Optional<UUID> findContactByPhone(UUID companyId, String phone) {
        // Muita gente cadastra sem o 55.
        List<String> numbers = IgnoredContact.phoneVariants(phone).stream()
                .flatMap(p -> p.matches("55\\d{10,11}") ? Stream.of(p, p.substring(2)) : Stream.of(p)).toList();
        return jdbc.queryForList("""
                SELECT id FROM contacts
                 WHERE company_id = :companyId AND deleted_at IS NULL
                   AND (regexp_replace(COALESCE(phone, ''), '[^0-9]', '', 'g') IN (:numbers)
                        OR regexp_replace(COALESCE(mobile, ''), '[^0-9]', '', 'g') IN (:numbers))
                 ORDER BY created_at LIMIT 1
                """, params(companyId).addValue("numbers", numbers), UUID.class).stream().findFirst();
    }

    @Override
    public boolean hasOpportunity(UUID companyId, UUID contactId, LocalDateTime closedSince) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM opportunities
                                WHERE company_id = :companyId AND contact_id = :contactId
                                  AND (status = 'OPEN' OR COALESCE(won_at, lost_at) >= :since))
                """, params(companyId).addValue("contactId", contactId)
                .addValue("since", Timestamp.valueOf(closedSince)), Boolean.class));
    }

    @Override
    public void markEntry(UUID companyId, UUID contactId, UUID pipelineId, UUID channelId) {
        jdbc.update("""
                UPDATE leads SET pipeline_id = COALESCE(pipeline_id, :pipelineId),
                                 channel_id = COALESCE(channel_id, :channelId)
                 WHERE company_id = :companyId AND contact_id = :contactId
                """, params(companyId).addValue("contactId", contactId).addValue("pipelineId", pipelineId)
                .addValue("channelId", channelId));
    }

    @Override
    public void linkContact(UUID companyId, UUID conversationId, UUID contactId) {
        jdbc.update("""
                UPDATE omnichannel_conversations SET contact_id = :contactId
                 WHERE id = :conversationId AND company_id = :companyId AND contact_id IS NULL
                """, params(companyId).addValue("contactId", contactId).addValue("conversationId", conversationId));
    }

    @Override
    public NewLeadsResponse newLeads(UUID companyId, UUID pipelineId, int limit) {
        long[] total = {0};
        List<NewLead> leads = jdbc.query("""
                SELECT l.id, l.contact_id, l.status, l.source, l.notes, l.created_at, ch.name AS channel_name,
                       COALESCE(c.mobile, c.phone) AS phone, COUNT(*) OVER () AS total, c.avatar_url,
                       lm.body AS last_message, lm.created_at AS last_message_at,
                       NULLIF(TRIM(CONCAT_WS(' ', c.first_name, c.last_name)), '') AS contact_name,
                       COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email) AS assignee_name
                  FROM leads l
                  JOIN contacts c ON c.id = l.contact_id AND c.deleted_at IS NULL
                  LEFT JOIN omnichannel_channels ch ON ch.id = l.channel_id
                  LEFT JOIN users u ON u.id = l.assigned_to
                  LEFT JOIN LATERAL (SELECT m.body, m.created_at FROM omnichannel_conversations cv
                                       JOIN omnichannel_messages m ON m.conversation_id = cv.id
                                      WHERE cv.company_id = l.company_id AND cv.contact_id = l.contact_id
                                      ORDER BY m.created_at DESC LIMIT 1) lm ON TRUE
                 WHERE l.company_id = :companyId AND l.status IN %s
                   AND (l.pipeline_id IS NULL OR l.pipeline_id = :pipelineId)
                   AND NOT EXISTS (SELECT 1 FROM opportunities o
                                    WHERE o.company_id = l.company_id AND o.contact_id = l.contact_id
                                      AND (o.status = 'OPEN' OR o.created_at >= l.created_at))
                 ORDER BY l.created_at DESC, l.id LIMIT :limit
                """.formatted(WAITING), params(companyId).addValue("pipelineId", pipelineId)
                .addValue("limit", limit), (rs, n) -> {
                    total[0] = rs.getLong("total");
                    return new NewLead(rs.getObject("id", UUID.class), rs.getObject("contact_id", UUID.class),
                            rs.getString("contact_name"), rs.getString("phone"),
                            LeadStatus.valueOf(rs.getString("status")), LeadSource.valueOf(rs.getString("source")),
                            rs.getString("channel_name"), rs.getString("assignee_name"), rs.getString("notes"),
                            rs.getTimestamp("created_at").toLocalDateTime(), rs.getString("avatar_url"),
                            rs.getString("last_message"),
                            rs.getTimestamp("last_message_at") == null ? null
                                    : rs.getTimestamp("last_message_at").toLocalDateTime());
                });
        return new NewLeadsResponse(total[0], leads);
    }

    @Override
    public Optional<WaitingLead> lockWaiting(UUID companyId, UUID leadId) {
        return jdbc.query("SELECT contact_id, assigned_to, notes FROM leads"
                        + " WHERE company_id = :companyId AND id = :id AND status IN " + WAITING + " FOR UPDATE",
                params(companyId).addValue("id", leadId), (rs, n) -> new WaitingLead(
                        rs.getObject("contact_id", UUID.class), rs.getObject("assigned_to", UUID.class),
                        rs.getString("notes"))).stream().findFirst();
    }

    private static EntryRule rule(ResultSet rs) throws SQLException {
        return new EntryRule(rs.getBoolean("enabled"), EntryRule.Target.valueOf(rs.getString("target")),
                List.of((UUID[]) rs.getArray("channel_ids").getArray()), rs.getBoolean("only_new"),
                rs.getInt("repeat_days"), rs.getBigDecimal("default_value"), rs.getObject("assigned_to", UUID.class));
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }
}
