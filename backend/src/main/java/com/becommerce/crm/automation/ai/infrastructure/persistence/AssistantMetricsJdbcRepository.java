package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/** Consultas do Assistente da conta em SQL nativo (RLS aplicado pela conexão da empresa). */
@Repository
public class AssistantMetricsJdbcRepository implements AssistantMetricsRepository {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** Conversas que a pessoa vê: todas para quem gerencia o Inbox; senão as próprias e as sem responsável. */
    private static final String VISIBLE = """
             c.company_id = :companyId AND NOT c.is_group
             AND (:allConversations OR c.assignee_id = :userId OR c.assignee_id IS NULL)
             AND NOT EXISTS (SELECT 1 FROM omnichannel_ignored_contacts ig
                              WHERE ig.company_id = c.company_id
                                AND ig.phone = regexp_replace(c.external_phone, '\\D', '', 'g'))
            """;

    private static final String WAITING = VISIBLE + """
             AND c.status = 'OPEN' AND c.waiting_since IS NOT NULL
             AND (c.snoozed_until IS NULL OR c.snoozed_until <= :now)
            """;

    private static final String OPEN_TASK = "t.status IN ('PENDING', 'IN_PROGRESS')";
    private static final String PRIORITIZED = "t.priority = 'HIGH'";
    /** Priorizada conta só como priorizada, mesmo vencida. */
    private static final String OVERDUE = "(t.due_at < :now AND NOT " + PRIORITIZED + ")";

    /** Prazo da etapa, senão o do funil, senão o padrão; zero desliga. */
    private static final String STALE_DAYS = "COALESCE(s.stale_days, p.stale_days, " + DEFAULT_STALE_DAYS + ")";
    private static final String ENTERED = "COALESCE(o.stage_entered_at, o.created_at)";
    private static final String STALE = "(" + STALE_DAYS + " > 0 AND " + ENTERED
            + " <= CAST(:now AS TIMESTAMP) - make_interval(days => " + STALE_DAYS + "))";

    private static final String DEALS = """
             FROM opportunities o
             JOIN pipelines p ON p.id = o.pipeline_id
             JOIN stages s ON s.id = o.stage_id
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public AssistantMetricsJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String timezone(UUID companyId) {
        return jdbc.queryForList("SELECT timezone FROM company_settings WHERE company_id = :companyId",
                params(companyId), String.class).stream().findFirst().orElse(null);
    }

    @Override
    public Waiting waiting(AssistantAccess access, LocalDateTime now) {
        long total = count("SELECT COUNT(*) FROM omnichannel_conversations c WHERE " + WAITING, params(access, now));
        if (total == 0) {
            return new Waiting(0, null, null);
        }
        WaitingItem oldest = waitingList(access, now, 1).stream().findFirst().orElse(null);
        return new Waiting(total, oldest == null ? null : oldest.since(),
                oldest == null ? null : oldest.conversationId());
    }

    @Override
    public List<WaitingItem> waitingList(AssistantAccess access, LocalDateTime now, int limit) {
        return jdbc.query("SELECT c.id, c.waiting_since, " + person("u") + " AS assignee,"
                        + " COALESCE(" + customer("ct") + ", c.external_phone) AS customer"
                        + " FROM omnichannel_conversations c"
                        + " LEFT JOIN contacts ct ON ct.id = c.contact_id AND ct.deleted_at IS NULL"
                        + " LEFT JOIN users u ON u.id = c.assignee_id"
                        + " WHERE " + WAITING + " ORDER BY c.waiting_since, c.id LIMIT :limit",
                params(access, now).addValue("limit", limit),
                (rs, i) -> new WaitingItem(rs.getObject("id", UUID.class), rs.getString("customer"),
                        rs.getString("assignee"), time(rs, "waiting_since")));
    }

    @Override
    public List<PersonCount> waitingByAssignee(AssistantAccess access, LocalDateTime now) {
        return jdbc.query("SELECT " + person("u") + " AS name, COUNT(*) AS total"
                        + " FROM omnichannel_conversations c LEFT JOIN users u ON u.id = c.assignee_id"
                        + " WHERE " + WAITING + " GROUP BY c.assignee_id, u.first_name, u.last_name, u.email"
                        + " ORDER BY total DESC, name NULLS LAST",
                params(access, now), (rs, i) -> new PersonCount(rs.getString("name"), rs.getLong("total")));
    }

    @Override
    public Double medianFirstResponse(AssistantAccess access, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject("""
                SELECT percentile_cont(0.5) WITHIN GROUP (
                           ORDER BY EXTRACT(EPOCH FROM (t.first_responded_at - t.opened_at)) / 60.0)
                  FROM omnichannel_tickets t
                  JOIN omnichannel_conversations c ON c.id = t.conversation_id
                 WHERE t.first_responded_at IS NOT NULL AND t.opened_at >= :from AND t.opened_at < :to AND
                """ + VISIBLE, range(access, from, to), Double.class);
    }

    @Override
    public List<TaskMember> tasksByMember(UUID companyId, LocalDateTime now) {
        return jdbc.query("SELECT " + person("u") + " AS name, COUNT(*) AS open,"
                        + " COUNT(*) FILTER (WHERE " + OVERDUE + ") AS overdue,"
                        + " COUNT(*) FILTER (WHERE " + PRIORITIZED + ") AS prioritized"
                        + " FROM tasks t LEFT JOIN users u ON u.id = t.assignee_id"
                        + " WHERE t.company_id = :companyId AND " + OPEN_TASK
                        + " GROUP BY t.assignee_id, u.first_name, u.last_name, u.email"
                        + " ORDER BY overdue DESC, open DESC, name NULLS LAST",
                params(companyId).addValue("now", now),
                (rs, i) -> new TaskMember(rs.getString("name"), rs.getLong("open"), rs.getLong("overdue"),
                        rs.getLong("prioritized")));
    }

    @Override
    public List<TaskItem> openTasks(UUID companyId, LocalDateTime now, boolean onlyOverdue, int limit) {
        return jdbc.query("SELECT t.id, t.title, t.created_at, t.due_at, " + PRIORITIZED + " AS prioritized, "
                        + person("u") + " AS assignee, " + customer("ct") + " AS customer"
                        + " FROM tasks t LEFT JOIN users u ON u.id = t.assignee_id"
                        + " LEFT JOIN contacts ct ON ct.id = t.contact_id AND ct.deleted_at IS NULL"
                        + " WHERE t.company_id = :companyId AND " + OPEN_TASK
                        + (onlyOverdue ? " AND " + OVERDUE : "")
                        + " ORDER BY t.due_at NULLS LAST, t.created_at, t.id LIMIT :limit",
                params(companyId).addValue("now", now).addValue("limit", limit),
                (rs, i) -> new TaskItem(rs.getObject("id", UUID.class), rs.getString("title"),
                        rs.getString("assignee"), rs.getString("customer"), time(rs, "created_at"),
                        time(rs, "due_at"), rs.getBoolean("prioritized")));
    }

    @Override
    public List<StageDeals> dealsByStage(UUID companyId, LocalDateTime now) {
        return jdbc.query("SELECT p.name AS pipeline, s.name AS stage, COUNT(*) AS open,"
                        + " COALESCE(SUM(o.value), 0) AS open_value,"
                        + " COUNT(*) FILTER (WHERE " + STALE + ") AS stale,"
                        + " COALESCE(SUM(o.value) FILTER (WHERE " + STALE + "), 0) AS stale_value"
                        + DEALS + " WHERE o.company_id = :companyId AND o.status = 'OPEN'"
                        + " GROUP BY p.id, p.name, s.id, s.name, s.\"order\" ORDER BY p.name, p.id, s.\"order\"",
                params(companyId).addValue("now", now),
                (rs, i) -> new StageDeals(rs.getString("pipeline"), rs.getString("stage"), rs.getLong("open"),
                        rs.getBigDecimal("open_value"), rs.getLong("stale"), rs.getBigDecimal("stale_value")));
    }

    @Override
    public List<StaleDeal> staleDeals(UUID companyId, LocalDateTime now, int limit) {
        return jdbc.query("SELECT o.id, o.title, o.value, p.name AS pipeline, s.name AS stage, " + ENTERED
                        + " AS since, " + person("u") + " AS assignee, " + customer("ct") + " AS customer" + DEALS
                        + " LEFT JOIN users u ON u.id = o.assigned_to"
                        + " LEFT JOIN contacts ct ON ct.id = o.contact_id AND ct.deleted_at IS NULL"
                        + " WHERE o.company_id = :companyId AND o.status = 'OPEN' AND " + STALE
                        + " ORDER BY since, o.id LIMIT :limit",
                params(companyId).addValue("now", now).addValue("limit", limit),
                (rs, i) -> new StaleDeal(rs.getObject("id", UUID.class), rs.getString("title"),
                        rs.getString("customer"), rs.getString("assignee"), rs.getString("pipeline"),
                        rs.getString("stage"), time(rs, "since"), rs.getBigDecimal("value")));
    }

    /** Resposta de pessoa ou da IA logo depois de mensagem do cliente; fluxo, campanha e sistema não contam. */
    @Override
    public long answeredCustomers(AssistantAccess access, LocalDateTime from, LocalDateTime to) {
        return count("""
                SELECT COUNT(DISTINCT COALESCE(c.contact_id, c.id))
                  FROM omnichannel_messages m
                  JOIN omnichannel_conversations c ON c.id = m.conversation_id
                 WHERE m.direction = 'OUTBOUND' AND m.origin IN ('AGENT', 'AI') AND m.status <> 'FAILED'
                   AND m.created_at >= :from AND m.created_at < :to
                   AND (SELECT b.direction FROM omnichannel_messages b
                         WHERE b.conversation_id = m.conversation_id AND b.created_at < m.created_at
                           AND b.origin IN ('CONTACT', 'AGENT', 'AI')
                         ORDER BY b.created_at DESC LIMIT 1) = 'INBOUND' AND
                """ + VISIBLE, range(access, from, to));
    }

    @Override
    public long resumedDeals(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return count("""
                SELECT COUNT(DISTINCT e.opportunity_id)
                  FROM opportunity_events e
                  JOIN opportunities o ON o.id = e.opportunity_id
                  JOIN stages s ON s.id = e.from_stage_id
                  JOIN pipelines p ON p.id = s.pipeline_id
                 WHERE e.company_id = :companyId AND e.type = 'STAGE'
                   AND e.created_at >= :from AND e.created_at < :to
                   AND %s > 0
                   AND COALESCE((SELECT MAX(x.created_at) FROM opportunity_events x
                                  WHERE x.opportunity_id = e.opportunity_id AND x.type = 'STAGE'
                                    AND x.created_at < e.created_at), o.created_at)
                       <= e.created_at - make_interval(days => %s)
                """.formatted(STALE_DAYS, STALE_DAYS), range(companyId, from, to));
    }

    /**
     * Passada para pessoa: alguém assumiu ou respondeu depois da primeira mensagem do agente no período.
     * Resolvida: o atendimento foi encerrado sem isso acontecer.
     */
    @Override
    public AgentActivity agentActivity(AssistantAccess access, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject("""
                WITH ai AS (
                    SELECT m.conversation_id, MIN(m.created_at) AS first_at
                      FROM omnichannel_messages m
                      JOIN omnichannel_conversations c ON c.id = m.conversation_id
                     WHERE m.origin = 'AI' AND m.created_at >= :from AND m.created_at < :to AND
                """ + VISIBLE + """
                     GROUP BY m.conversation_id),
                outcome AS (
                    SELECT EXISTS (SELECT 1 FROM omnichannel_messages h
                                    WHERE h.conversation_id = ai.conversation_id AND h.origin = 'AGENT'
                                      AND h.created_at > ai.first_at AND h.created_at < :to)
                        OR EXISTS (SELECT 1 FROM omnichannel_conversation_events ev
                                    WHERE ev.conversation_id = ai.conversation_id
                                      AND ev.type IN ('ACCEPTED', 'ASSIGNED')
                                      AND ev.created_at > ai.first_at AND ev.created_at < :to) AS handed,
                           EXISTS (SELECT 1 FROM omnichannel_tickets t
                                    WHERE t.conversation_id = ai.conversation_id
                                      AND t.closed_at >= ai.first_at AND t.closed_at < :to) AS closed
                      FROM ai)
                SELECT COUNT(*) AS total, COUNT(*) FILTER (WHERE handed) AS handed,
                       COUNT(*) FILTER (WHERE closed AND NOT handed) AS resolved
                  FROM outcome
                """, range(access, from, to), (rs, i) -> new AgentActivity(rs.getLong("total"),
                rs.getLong("resolved"), rs.getLong("handed")));
    }

    /** Reabrir a pergunta limpa {@code resolved_at}, então resposta desfeita não conta. */
    @Override
    public long taughtAnswers(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return count("SELECT COUNT(*) FROM ai_unanswered_questions q WHERE q.company_id = :companyId"
                + " AND q.status = 'ANSWERED' AND q.resolved_at >= :fromInstant AND q.resolved_at < :toInstant",
                range(companyId, from, to));
    }

    /** Só ações confirmadas por pessoa e cujo registro ainda vale (não apagado nem cancelado). */
    @Override
    public ConfirmedActions confirmedActions(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FILTER (WHERE a.tool = 'create_task' AND t.id IS NOT NULL) AS tasks,
                       COUNT(*) FILTER (WHERE a.tool = 'create_appointment' AND ap.id IS NOT NULL) AS scheduled,
                       COUNT(*) FILTER (WHERE a.tool = 'reschedule_appointment' AND ap.id IS NOT NULL) AS rescheduled
                  FROM ai_actions a
                  LEFT JOIN tasks t ON a.tool = 'create_task' AND CAST(t.id AS TEXT) = a.result ->> 'id'
                       AND t.status <> 'CANCELLED'
                  LEFT JOIN appointments ap ON a.tool IN ('create_appointment', 'reschedule_appointment')
                       AND CAST(ap.id AS TEXT) = COALESCE(a.result ->> 'id', CAST(a.entity_id AS TEXT))
                       AND ap.status <> 'CANCELED'
                 WHERE a.company_id = :companyId AND a.status = 'EXECUTED'
                   AND a.updated_at >= :from AND a.updated_at < :to
                """, range(companyId, from, to), (rs, i) -> new ConfirmedActions(rs.getLong("tasks"),
                rs.getLong("scheduled"), rs.getLong("rescheduled")));
    }

    @Override
    public List<OpenQuestion> openQuestions(UUID companyId, LocalDateTime from, LocalDateTime to, int limit) {
        return jdbc.query("SELECT q.id, q.question_text, q.created_at FROM ai_unanswered_questions q"
                        + " WHERE q.company_id = :companyId AND q.status = 'OPEN'"
                        + " AND q.created_at >= :fromInstant AND q.created_at < :toInstant"
                        + " ORDER BY q.created_at DESC LIMIT :limit",
                range(companyId, from, to).addValue("limit", limit),
                (rs, i) -> new OpenQuestion(rs.getObject("id", UUID.class), rs.getString("question_text"),
                        rs.getObject("created_at", OffsetDateTime.class).atZoneSameInstant(ZONE).toLocalDateTime()));
    }

    @Override
    public long ticketsOpened(AssistantAccess access, LocalDateTime from, LocalDateTime to) {
        return count("SELECT COUNT(*) FROM omnichannel_tickets t"
                + " JOIN omnichannel_conversations c ON c.id = t.conversation_id"
                + " WHERE t.opened_at >= :from AND t.opened_at < :to AND " + VISIBLE, range(access, from, to));
    }

    @Override
    public long dealsCreated(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return count("SELECT COUNT(*) FROM opportunities o WHERE o.company_id = :companyId"
                + " AND o.created_at >= :from AND o.created_at < :to", range(companyId, from, to));
    }

    @Override
    public long dealsWon(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return count("SELECT COUNT(*) FROM opportunities o WHERE o.company_id = :companyId AND o.status = 'WON'"
                + " AND o.won_at >= :from AND o.won_at < :to", range(companyId, from, to));
    }

    @Override
    public long tasksCompleted(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return count("SELECT COUNT(*) FROM tasks t WHERE t.company_id = :companyId AND t.status = 'COMPLETED'"
                + " AND t.completed_at >= :from AND t.completed_at < :to", range(companyId, from, to));
    }

    @Override
    public long quietCustomers(AssistantAccess access, LocalDateTime before) {
        return count("SELECT COUNT(*) FROM (SELECT c.contact_id FROM omnichannel_conversations c WHERE " + VISIBLE
                + " AND c.contact_id IS NOT NULL GROUP BY c.contact_id HAVING MAX(c.last_message_at) < :now) quiet",
                params(access, before));
    }

    @Override
    public Setup setup(UUID companyId) {
        return jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM omnichannel_channels ch WHERE ch.company_id = :companyId
                                  AND ch.type = 'WHATSAPP' AND ch.status = 'ACTIVE') AS whatsapp,
                       (SELECT COUNT(*) FROM memberships mb WHERE mb.company_id = :companyId
                           AND mb.status = 'ACTIVE') > 1 AS team,
                       EXISTS (SELECT 1 FROM contacts ct WHERE ct.company_id = :companyId
                                  AND ct.deleted_at IS NULL) AS contacts,
                       EXISTS (SELECT 1 FROM opportunities o WHERE o.company_id = :companyId) AS deals,
                       EXISTS (SELECT 1 FROM agent_config ac WHERE ac.company_id = :companyId
                                  AND ac.ai_enabled) AS agent
                """, params(companyId), (rs, i) -> new Setup(rs.getBoolean("whatsapp"), rs.getBoolean("team"),
                rs.getBoolean("contacts"), rs.getBoolean("deals"), rs.getBoolean("agent")));
    }

    private long count(String sql, MapSqlParameterSource params) {
        Long total = jdbc.queryForObject(sql, params, Long.class);
        return total == null ? 0 : total;
    }

    private static String person(String alias) {
        return "COALESCE(NULLIF(TRIM(CONCAT_WS(' ', %1$s.first_name, %1$s.last_name)), ''), %1$s.email)".formatted(alias);
    }

    private static String customer(String alias) {
        return "NULLIF(TRIM(CONCAT_WS(' ', %1$s.first_name, %1$s.last_name)), '')".formatted(alias);
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class);
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }

    private static MapSqlParameterSource params(AssistantAccess access, LocalDateTime now) {
        return params(access.companyId()).addValue("userId", access.userId())
                .addValue("allConversations", access.allConversations()).addValue("now", now);
    }

    private static MapSqlParameterSource range(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return params(companyId).addValue("from", from).addValue("to", to)
                .addValue("fromInstant", from.atZone(ZONE).toOffsetDateTime())
                .addValue("toInstant", to.atZone(ZONE).toOffsetDateTime());
    }

    private static MapSqlParameterSource range(AssistantAccess access, LocalDateTime from, LocalDateTime to) {
        return range(access.companyId(), from, to).addValue("userId", access.userId())
                .addValue("allConversations", access.allConversations());
    }
}
