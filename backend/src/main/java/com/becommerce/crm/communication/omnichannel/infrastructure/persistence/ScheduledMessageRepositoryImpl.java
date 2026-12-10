package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.ScheduledMessageRepository;
import com.becommerce.crm.communication.omnichannel.domain.SendSchedule;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ScheduledMessageRepositoryImpl implements ScheduledMessageRepository {

    private static final RowMapper<Scheduled> MAPPER = (rs, n) -> new Scheduled(rs.getObject("id", UUID.class),
            rs.getObject("conversation_id", UUID.class), rs.getString("body"),
            new SendSchedule(rs.getTimestamp("start_at").toLocalDateTime(),
                    SendSchedule.Recurrence.valueOf(rs.getString("recurrence")),
                    SendSchedule.HolidayRule.valueOf(rs.getString("holiday_rule"))),
            rs.getInt("occurrence"),
            rs.getTimestamp("next_run_at") == null ? null : rs.getTimestamp("next_run_at").toLocalDateTime(),
            Status.valueOf(rs.getString("status")), rs.getString("last_error"),
            rs.getObject("created_by", UUID.class), rs.getString("created_by_name"));

    private final NamedParameterJdbcTemplate jdbc;

    public ScheduledMessageRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(UUID companyId, Scheduled m) {
        jdbc.update("""
                INSERT INTO omnichannel_scheduled_messages
                    (id, company_id, conversation_id, body, recurrence, holiday_rule, start_at, occurrence,
                     next_run_at, status, created_by, created_by_name)
                VALUES (:id, :companyId, :conversationId, :body, :recurrence, :holidayRule, :startAt, :occurrence,
                        :nextRunAt, :status, :createdBy, :createdByName)
                """, params(companyId, m.id())
                .addValue("conversationId", m.conversationId())
                .addValue("body", m.body())
                .addValue("recurrence", m.schedule().recurrence().name())
                .addValue("holidayRule", m.schedule().holidayRule().name())
                .addValue("startAt", Timestamp.valueOf(m.schedule().startAt()))
                .addValue("occurrence", m.occurrence())
                .addValue("nextRunAt", Timestamp.valueOf(m.nextRunAt()))
                .addValue("status", m.status().name())
                .addValue("createdBy", m.createdBy())
                .addValue("createdByName", m.createdByName()));
    }

    @Override
    public List<Scheduled> findVisible(UUID companyId, UUID conversationId) {
        return jdbc.query("""
                SELECT * FROM omnichannel_scheduled_messages
                 WHERE company_id = :companyId AND conversation_id = :conversationId
                   AND status IN ('ACTIVE', 'FAILED')
                 ORDER BY next_run_at NULLS FIRST, created_at
                """, params(companyId, null).addValue("conversationId", conversationId), MAPPER);
    }

    @Override
    public Optional<Scheduled> find(UUID companyId, UUID id) {
        return jdbc.query("SELECT * FROM omnichannel_scheduled_messages WHERE company_id = :companyId AND id = :id",
                params(companyId, id), MAPPER).stream().findFirst();
    }

    @Override
    public boolean cancel(UUID companyId, UUID conversationId, UUID id) {
        return jdbc.update("""
                UPDATE omnichannel_scheduled_messages SET status = 'CANCELED', next_run_at = NULL
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND id = :id
                   AND status IN ('ACTIVE', 'FAILED')
                """, params(companyId, id).addValue("conversationId", conversationId)) > 0;
    }

    @Override
    public boolean advance(UUID companyId, Scheduled current, SendSchedule.Run next, Status status, String error,
                           LocalDateTime now) {
        return jdbc.update("""
                UPDATE omnichannel_scheduled_messages
                   SET status = :status, occurrence = :occurrence, next_run_at = :nextRunAt, last_run_at = :now,
                       last_error = :error
                 WHERE company_id = :companyId AND id = :id AND status = 'ACTIVE'
                   AND occurrence = :expected AND next_run_at = :expectedRunAt
                """, params(companyId, current.id())
                .addValue("status", status.name())
                .addValue("occurrence", next == null ? current.occurrence() : next.occurrence())
                .addValue("nextRunAt", next == null ? null : Timestamp.valueOf(next.at()), Types.TIMESTAMP)
                .addValue("now", Timestamp.valueOf(now))
                .addValue("error", error, Types.VARCHAR)
                .addValue("expected", current.occurrence())
                .addValue("expectedRunAt", Timestamp.valueOf(current.nextRunAt()))) > 0;
    }

    private static MapSqlParameterSource params(UUID companyId, UUID id) {
        return new MapSqlParameterSource("companyId", companyId).addValue("id", id);
    }
}
