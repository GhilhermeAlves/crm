package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.SlaRepository;
import com.becommerce.crm.communication.omnichannel.domain.SlaClock;
import com.becommerce.crm.communication.omnichannel.domain.SlaPolicy;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class SlaRepositoryImpl implements SlaRepository {

    private static final RowMapper<SlaPolicy> POLICY = (rs, n) -> new SlaPolicy(
            rs.getObject("queue_id", UUID.class), rs.getBoolean("enabled"),
            rs.getObject("first_attention_minutes", Integer.class),
            rs.getObject("first_critical_minutes", Integer.class),
            rs.getObject("resolution_attention_minutes", Integer.class),
            rs.getObject("resolution_critical_minutes", Integer.class),
            rs.getBoolean("business_hours"), rs.getTime("work_start").toLocalTime(),
            rs.getTime("work_end").toLocalTime(),
            Arrays.stream(rs.getString("work_days").split(",")).map(d -> DayOfWeek.of(Integer.parseInt(d)))
                    .collect(Collectors.toSet()),
            rs.getBoolean("count_with_assistant"));

    private static final RowMapper<OpenTicket> TICKET = (rs, n) -> new OpenTicket(
            rs.getObject("id", UUID.class), rs.getObject("conversation_id", UUID.class),
            rs.getObject("queue_id", UUID.class), rs.getObject("assignee_id", UUID.class), rs.getString("customer"),
            !rs.getBoolean("human"), local(rs.getTimestamp("snoozed_until")),
            new SlaClock(local(rs.getTimestamp("opened_at")), local(rs.getTimestamp("first_responded_at")),
                    local(rs.getTimestamp("sla_paused_since")), rs.getLong("sla_paused_seconds"),
                    new SlaClock.Deadlines(local(rs.getTimestamp("first_attention_at")),
                            local(rs.getTimestamp("first_critical_at")),
                            local(rs.getTimestamp("resolution_attention_at")),
                            local(rs.getTimestamp("resolution_critical_at"))),
                    rs.getInt("first_level"), rs.getInt("resolution_level")));

    private static final String OPEN_TICKETS = """
            SELECT t.*, c.queue_id, c.assignee_id, c.snoozed_until, %s AS human,
                   COALESCE(NULLIF(TRIM(CONCAT_WS(' ', ct.first_name, ct.last_name)), ''), c.external_phone) AS customer
              FROM omnichannel_tickets t
              JOIN omnichannel_conversations c ON c.id = t.conversation_id
              LEFT JOIN contacts ct ON ct.id = c.contact_id AND ct.deleted_at IS NULL
             WHERE t.company_id = :companyId AND t.closed_at IS NULL
            """.formatted(OmnichannelInboxQueryRepositoryImpl.HUMAN);

    private final NamedParameterJdbcTemplate jdbc;

    public SlaRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SlaPolicy> findPolicies(UUID companyId) {
        return jdbc.query("""
                SELECT * FROM omnichannel_sla_policies WHERE company_id = :companyId
                 ORDER BY queue_id NULLS FIRST
                """, params(companyId), POLICY);
    }

    @Override
    public Optional<LocalDateTime> activeSince(UUID companyId) {
        Timestamp since = jdbc.queryForObject(
                "SELECT MIN(active_since) FROM omnichannel_sla_policies WHERE company_id = :companyId AND enabled",
                params(companyId), Timestamp.class);
        return Optional.ofNullable(local(since));
    }

    @Override
    public void savePolicy(UUID companyId, SlaPolicy p, LocalDateTime now) {
        // O índice único é parcial (com e sem setor): o alvo do ON CONFLICT muda junto.
        String target = p.queueId() == null ? "(company_id, segment) WHERE queue_id IS NULL"
                : "(company_id, segment, queue_id) WHERE queue_id IS NOT NULL";
        jdbc.update("""
                INSERT INTO omnichannel_sla_policies AS cur
                    (id, company_id, queue_id, enabled, first_attention_minutes, first_critical_minutes,
                     resolution_attention_minutes, resolution_critical_minutes, business_hours, work_start,
                     work_end, work_days, count_with_assistant, active_since)
                VALUES (:id, :companyId, :queueId, :enabled, :firstAttention, :firstCritical, :resolutionAttention,
                        :resolutionCritical, :businessHours, :workStart, :workEnd, :workDays,
                        :countWithAssistant, :now)
                ON CONFLICT %s DO UPDATE SET
                    enabled = EXCLUDED.enabled,
                    first_attention_minutes = EXCLUDED.first_attention_minutes,
                    first_critical_minutes = EXCLUDED.first_critical_minutes,
                    resolution_attention_minutes = EXCLUDED.resolution_attention_minutes,
                    resolution_critical_minutes = EXCLUDED.resolution_critical_minutes,
                    business_hours = EXCLUDED.business_hours,
                    work_start = EXCLUDED.work_start,
                    work_end = EXCLUDED.work_end,
                    work_days = EXCLUDED.work_days,
                    count_with_assistant = EXCLUDED.count_with_assistant,
                    active_since = CASE WHEN EXCLUDED.enabled AND NOT cur.enabled
                                        THEN EXCLUDED.active_since ELSE cur.active_since END,
                    updated_at = CURRENT_TIMESTAMP
                """.formatted(target), params(companyId)
                .addValue("id", UUID.randomUUID())
                .addValue("queueId", p.queueId(), Types.OTHER)
                .addValue("enabled", p.enabled())
                .addValue("firstAttention", p.firstAttentionMinutes(), Types.INTEGER)
                .addValue("firstCritical", p.firstCriticalMinutes(), Types.INTEGER)
                .addValue("resolutionAttention", p.resolutionAttentionMinutes(), Types.INTEGER)
                .addValue("resolutionCritical", p.resolutionCriticalMinutes(), Types.INTEGER)
                .addValue("businessHours", p.businessHours())
                .addValue("workStart", Time.valueOf(p.workStart()))
                .addValue("workEnd", Time.valueOf(p.workEnd()))
                .addValue("workDays", p.workDays().stream().map(DayOfWeek::getValue).sorted()
                        .map(String::valueOf).collect(Collectors.joining(",")))
                .addValue("countWithAssistant", p.countWithAssistant())
                .addValue("now", Timestamp.valueOf(now)));
    }

    @Override
    public boolean deleteQueuePolicy(UUID companyId, UUID queueId) {
        return jdbc.update("DELETE FROM omnichannel_sla_policies WHERE company_id = :companyId AND queue_id = :queueId",
                params(companyId).addValue("queueId", queueId)) > 0;
    }

    @Override
    public List<OpenTicket> findOpenTickets(UUID companyId, LocalDateTime now) {
        return jdbc.query(OPEN_TICKETS, params(companyId).addValue("now", Timestamp.valueOf(now)), TICKET);
    }

    @Override
    public Optional<OpenTicket> findOpenTicket(UUID companyId, UUID conversationId, LocalDateTime now) {
        return jdbc.query(OPEN_TICKETS + " AND t.conversation_id = :conversationId", params(companyId)
                .addValue("now", Timestamp.valueOf(now)).addValue("conversationId", conversationId), TICKET)
                .stream().findFirst();
    }

    @Override
    public boolean saveClock(UUID companyId, UUID ticketId, SlaClock before, SlaClock after) {
        SlaClock.Deadlines d = after.deadlines();
        return jdbc.update("""
                UPDATE omnichannel_tickets
                   SET sla_paused_since = :pausedSince, sla_paused_seconds = :pausedSeconds,
                       first_attention_at = :firstAttention, first_critical_at = :firstCritical,
                       resolution_attention_at = :resolutionAttention, resolution_critical_at = :resolutionCritical,
                       first_level = :firstLevel, resolution_level = :resolutionLevel
                 WHERE company_id = :companyId AND id = :id AND closed_at IS NULL
                   AND first_level = :oldFirst AND resolution_level = :oldResolution
                   AND sla_paused_seconds = :oldPausedSeconds
                """, params(companyId).addValue("id", ticketId)
                .addValue("pausedSince", timestamp(after.pausedSince()), Types.TIMESTAMP)
                .addValue("pausedSeconds", after.pausedSeconds())
                .addValue("firstAttention", timestamp(d.firstAttentionAt()), Types.TIMESTAMP)
                .addValue("firstCritical", timestamp(d.firstCriticalAt()), Types.TIMESTAMP)
                .addValue("resolutionAttention", timestamp(d.resolutionAttentionAt()), Types.TIMESTAMP)
                .addValue("resolutionCritical", timestamp(d.resolutionCriticalAt()), Types.TIMESTAMP)
                .addValue("firstLevel", after.firstLevel()).addValue("resolutionLevel", after.resolutionLevel())
                .addValue("oldFirst", before.firstLevel()).addValue("oldResolution", before.resolutionLevel())
                .addValue("oldPausedSeconds", before.pausedSeconds())) > 0;
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }

    private static LocalDateTime local(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static Timestamp timestamp(LocalDateTime at) {
        return at == null ? null : Timestamp.valueOf(at);
    }
}
