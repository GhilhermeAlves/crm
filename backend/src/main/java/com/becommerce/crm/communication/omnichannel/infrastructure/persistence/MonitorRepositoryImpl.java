package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.ConversationResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorArrivalResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.MonitorSummaryResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.MonitorRepository;
import com.becommerce.crm.communication.omnichannel.domain.MessageWindow;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Usa os trechos de SQL da lista do Inbox, para os números baterem com as abas. */
@Repository
public class MonitorRepositoryImpl implements MonitorRepository {

    private static final String LAST_INBOUND = OmnichannelInboxQueryRepositoryImpl.LAST_INBOUND;
    private static final String WAITING = OmnichannelInboxQueryRepositoryImpl.TAB_PREDICATES.get(InboxTab.PENDING);
    private static final String ACTIVE = OmnichannelInboxQueryRepositoryImpl.OPEN + " AND NOT "
            + OmnichannelInboxQueryRepositoryImpl.SNOOZED + " AND " + OmnichannelInboxQueryRepositoryImpl.HUMAN;
    private static final String ASSIGNED = ACTIVE + " AND c.assignee_id IS NOT NULL";

    /** Mesma regra do selo de prazo: vale o da resposta até alguém responder, depois o de finalizar. */
    private static final String OVERDUE = ACTIVE + " AND tk.sla_paused_since IS NULL AND (CASE"
            + " WHEN tk.first_responded_at IS NULL AND tk.first_critical_at IS NOT NULL THEN tk.first_critical_at"
            + " ELSE tk.resolution_critical_at END) <= :now";

    private static final String CONVERSATIONS = """
            SELECT COUNT(*) FILTER (WHERE %s) AS waiting,
                   COUNT(*) FILTER (WHERE %s) AS overdue,
                   COUNT(*) FILTER (WHERE %s AND %s AND %s > :windowStart AND %s <= :closingStart) AS window_closing,
                   COUNT(*) FILTER (WHERE %s AND c.waiting_since IS NOT NULL) AS customer_waiting,
                   COUNT(*) FILTER (WHERE %s AND c.waiting_since IS NULL) AS answered,
                   MIN(c.waiting_since) FILTER (WHERE %s) AS longest_wait_since
            """.formatted(WAITING, OVERDUE, ACTIVE, OmnichannelInboxQueryRepositoryImpl.WINDOWED, LAST_INBOUND,
            LAST_INBOUND, ASSIGNED, ASSIGNED, ACTIVE);

    /** Fora os contatos ignorados, como na lista do Inbox. */
    private static String notIgnored(String conversationId) {
        return """
                NOT EXISTS (SELECT 1 FROM omnichannel_conversations ic
                              JOIN omnichannel_ignored_contacts ig ON ig.company_id = ic.company_id
                               AND ig.phone = regexp_replace(ic.external_phone, '\\D', '', 'g')
                             WHERE ic.id = %s)""".formatted(conversationId);
    }

    /**
     * Primeira resposta do atendimento: de uma pessoa (a do prazo) ou da IA, o que vier antes.
     * Só o tempo médio de espera do painel usa a da IA; o prazo continua contando só a humana.
     */
    private static final String FIRST_REPLY = """
            LEAST(t.first_responded_at,
                  (SELECT MIN(ai.created_at) FROM omnichannel_messages ai
                    WHERE ai.conversation_id = t.conversation_id AND ai.direction = 'OUTBOUND'
                      AND ai.origin = 'AI' AND ai.created_at >= t.opened_at
                      AND (t.closed_at IS NULL OR ai.created_at <= t.closed_at)))""";

    private static final String TODAY = """
            SELECT (SELECT COUNT(*) FROM omnichannel_tickets t
                     WHERE t.company_id = :companyId AND t.closed_at >= :today AND %1$s) AS resolved_today,
                   (SELECT EXTRACT(EPOCH FROM AVG(r.replied_at - r.opened_at))::bigint FROM (
                       SELECT t.opened_at, %2$s AS replied_at FROM omnichannel_tickets t
                        WHERE t.company_id = :companyId AND (t.closed_at IS NULL OR t.closed_at >= :today)
                          AND %1$s) r
                     WHERE r.replied_at >= :today) AS average_wait,
                   (SELECT EXTRACT(EPOCH FROM AVG(t.closed_at - t.opened_at))::bigint FROM omnichannel_tickets t
                     WHERE t.company_id = :companyId AND t.closed_at >= :today AND %1$s) AS average_handle,
                   (SELECT COUNT(*) FROM omnichannel_messages m
                     WHERE m.company_id = :companyId AND m.direction = 'INBOUND' AND m.created_at > :hourAgo
                       AND %3$s) AS messages_last_hour
            """.formatted(notIgnored("t.conversation_id"), FIRST_REPLY, notIgnored("m.conversation_id"));

    private final NamedParameterJdbcTemplate jdbc;

    public MonitorRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public MonitorSummaryResponse summary(UUID companyId, LocalDateTime now) {
        LocalDateTime windowStart = now.minus(MessageWindow.LENGTH);
        MapSqlParameterSource params = params(companyId, now)
                .addValue("windowStart", Timestamp.valueOf(windowStart))
                .addValue("closingStart", Timestamp.valueOf(windowStart.plus(MessageWindow.CLOSING)))
                .addValue("hourAgo", Timestamp.valueOf(now.minusHours(1)));
        String sql = "SELECT * FROM (" + CONVERSATIONS + OmnichannelInboxQueryRepositoryImpl.FROM
                + ") conversations CROSS JOIN (" + TODAY + ") today";
        return jdbc.queryForObject(sql, params, (rs, n) -> new MonitorSummaryResponse(rs.getLong("waiting"),
                rs.getLong("overdue"), rs.getLong("window_closing"), rs.getLong("customer_waiting"),
                rs.getLong("answered"), time(rs, "longest_wait_since"), rs.getLong("resolved_today"),
                seconds(rs, "average_wait"), seconds(rs, "average_handle"), rs.getLong("messages_last_hour"), 0, 0));
    }

    @Override
    public List<ConversationResponse> activeConversations(UUID companyId, LocalDateTime now, int limit) {
        return jdbc.query(OmnichannelInboxQueryRepositoryImpl.SELECT + OmnichannelInboxQueryRepositoryImpl.FROM
                        + " AND " + ACTIVE
                        + " ORDER BY c.waiting_since NULLS LAST, c.last_message_at NULLS LAST, c.id LIMIT :limit",
                params(companyId, now).addValue("limit", limit), OmnichannelInboxQueryRepositoryImpl.MAPPER);
    }

    @Override
    public List<MonitorArrivalResponse> arrivals(UUID companyId, LocalDateTime now, int limit) {
        return jdbc.query("""
                SELECT t.conversation_id, t.number, t.opened_at, t.first_responded_at, t.closed_at, c.external_phone,
                       NULLIF(TRIM(CONCAT_WS(' ', ct.first_name, ct.last_name)), '') AS contact_name,
                       ch.name AS channel_name, q.name AS queue_name,
                       NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), '') AS assignee_name
                  FROM omnichannel_tickets t
                  JOIN omnichannel_conversations c ON c.id = t.conversation_id
                  JOIN omnichannel_channels ch ON ch.id = c.channel_id
                  LEFT JOIN contacts ct ON ct.id = c.contact_id AND ct.deleted_at IS NULL
                  LEFT JOIN omnichannel_queues q ON q.id = c.queue_id
                  LEFT JOIN users u ON u.id = c.assignee_id
                 WHERE t.company_id = :companyId AND t.opened_at >= :today
                   AND \s""" + notIgnored("t.conversation_id") + """

                 ORDER BY t.opened_at DESC, t.number DESC
                 LIMIT :limit
                """, params(companyId, now).addValue("limit", limit), (rs, n) -> new MonitorArrivalResponse(
                rs.getObject("conversation_id", UUID.class), rs.getLong("number"), time(rs, "opened_at"),
                rs.getString("contact_name"), rs.getString("external_phone"), rs.getString("channel_name"),
                rs.getString("queue_name"), rs.getString("assignee_name"), time(rs, "first_responded_at"),
                time(rs, "closed_at")));
    }

    private static MapSqlParameterSource params(UUID companyId, LocalDateTime now) {
        return new MapSqlParameterSource("companyId", companyId)
                .addValue("now", Timestamp.valueOf(now))
                .addValue("today", Timestamp.valueOf(now.toLocalDate().atStartOfDay()));
    }

    private static Long seconds(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
