package com.becommerce.crm.sales.task.infrastructure.persistence;

import com.becommerce.crm.sales.task.application.dto.TaskBoardFilter;
import com.becommerce.crm.sales.task.application.dto.TaskBoardItem;
import com.becommerce.crm.sales.task.application.dto.TaskBoardResponse.Counts;
import com.becommerce.crm.sales.task.application.dto.TaskSummaryResponse.Member;
import com.becommerce.crm.sales.task.application.port.out.TaskBoardRepository;
import com.becommerce.crm.sales.task.domain.TaskBucket;
import com.becommerce.crm.sales.task.domain.TaskPriority;
import com.becommerce.crm.sales.task.domain.TaskStatus;
import com.becommerce.crm.sales.task.domain.TaskType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class TaskBoardRepositoryImpl implements TaskBoardRepository {

    private static final String OPEN = "t.status IN ('PENDING', 'IN_PROGRESS')";

    /** Os contadores e as listas usam os mesmos critérios. */
    private static final Map<TaskBucket, String> BUCKETS = Map.of(
            TaskBucket.OVERDUE, OPEN + " AND t.due_at < :now",
            TaskBucket.TODAY, OPEN + " AND t.due_at >= :now AND t.due_at < :tomorrow",
            TaskBucket.UPCOMING, OPEN + " AND (t.due_at IS NULL OR t.due_at >= :tomorrow)",
            TaskBucket.DONE, "t.status = 'COMPLETED'");

    private static final String COUNTS = """
            COUNT(*) FILTER (WHERE %s) AS overdue, COUNT(*) FILTER (WHERE %s) AS today,
            COUNT(*) FILTER (WHERE %s) AS upcoming
            """.formatted(BUCKETS.get(TaskBucket.OVERDUE), BUCKETS.get(TaskBucket.TODAY),
            BUCKETS.get(TaskBucket.UPCOMING));

    private static final String PERSON =
            "COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email)";

    private final NamedParameterJdbcTemplate jdbc;

    public TaskBoardRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String timezone(UUID companyId) {
        return jdbc.queryForList("SELECT timezone FROM company_settings WHERE company_id = :companyId",
                new MapSqlParameterSource("companyId", companyId), String.class).stream().findFirst().orElse(null);
    }

    @Override
    public Counts count(UUID companyId, TaskBoardFilter filter, LocalDateTime now) {
        MapSqlParameterSource params = params(companyId, now);
        return jdbc.queryForObject("SELECT " + COUNTS + " FROM tasks t WHERE t.company_id = :companyId"
                        + filterSql(filter, params), params,
                (rs, n) -> new Counts(rs.getLong("overdue"), rs.getLong("today"), rs.getLong("upcoming")));
    }

    @Override
    public List<TaskBoardItem> find(UUID companyId, TaskBoardFilter filter, TaskBucket bucket, LocalDateTime now,
                                    int limit, int offset) {
        MapSqlParameterSource params = params(companyId, now).addValue("limit", limit).addValue("offset", offset);
        String order = bucket == TaskBucket.DONE ? "t.completed_at DESC NULLS LAST"
                : "t.due_at NULLS LAST, CASE t.priority WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END";
        return jdbc.query("SELECT t.*, " + PERSON + " AS assignee_name,"
                + " NULLIF(TRIM(CONCAT_WS(' ', c.first_name, c.last_name)), '') AS contact_name"
                + " FROM tasks t LEFT JOIN contacts c ON c.id = t.contact_id LEFT JOIN users u ON u.id = t.assignee_id"
                + " WHERE t.company_id = :companyId AND " + BUCKETS.get(bucket) + filterSql(filter, params)
                + " ORDER BY " + order + ", t.id LIMIT :limit OFFSET :offset", params, (rs, n) -> item(rs));
    }

    @Override
    public List<Member> members(UUID companyId, LocalDateTime now) {
        return jdbc.query("SELECT t.assignee_id, " + PERSON + " AS name, " + COUNTS
                + " FROM tasks t LEFT JOIN users u ON u.id = t.assignee_id"
                + " WHERE t.company_id = :companyId AND " + OPEN
                + " GROUP BY t.assignee_id, u.first_name, u.last_name, u.email"
                + " ORDER BY overdue DESC, today DESC, name NULLS LAST", params(companyId, now),
                (rs, n) -> new Member(rs.getObject("assignee_id", UUID.class), rs.getString("name"),
                        rs.getLong("overdue"), rs.getLong("today"), rs.getLong("upcoming")));
    }

    @Override
    public long waitingCustomers(UUID companyId, LocalDateTime now) {
        return count("""
                SELECT COUNT(*) FROM omnichannel_conversations c
                 WHERE c.company_id = :companyId AND c.status = 'OPEN' AND NOT c.is_group
                   AND c.waiting_since IS NOT NULL
                   AND (c.snoozed_until IS NULL OR c.snoozed_until <= :now)
                   AND c.handoff_mode = 'HUMAN' AND (c.human_until IS NULL OR c.human_until > :now)
                """, params(companyId, now));
    }

    @Override
    public long stalledDeals(UUID companyId, LocalDateTime since) {
        return count("SELECT COUNT(*) FROM opportunities o WHERE o.company_id = :companyId"
                + " AND o.status = 'OPEN' AND o.updated_at < :now", params(companyId, since));
    }

    @Override
    public boolean conversationExists(UUID companyId, UUID conversationId) {
        return count("SELECT COUNT(*) FROM omnichannel_conversations WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("companyId", companyId).addValue("id", conversationId)) > 0;
    }

    private long count(String sql, MapSqlParameterSource params) {
        Long total = jdbc.queryForObject(sql, params, Long.class);
        return total == null ? 0 : total;
    }

    private static String filterSql(TaskBoardFilter filter, MapSqlParameterSource params) {
        StringBuilder sql = new StringBuilder();
        if (filter.mineOf() != null) {
            sql.append(" AND (t.assignee_id = :me OR (t.assignee_id IS NULL AND t.created_by = :me))");
            params.addValue("me", filter.mineOf());
        }
        if (filter.assigneeId() != null) {
            sql.append(" AND t.assignee_id = :assigneeId");
            params.addValue("assigneeId", filter.assigneeId());
        }
        if (filter.type() != null) {
            sql.append(" AND t.type = :type");
            params.addValue("type", filter.type().name());
        }
        return sql.toString();
    }

    private static MapSqlParameterSource params(UUID companyId, LocalDateTime now) {
        return new MapSqlParameterSource("companyId", companyId)
                .addValue("now", Timestamp.valueOf(now))
                .addValue("tomorrow", Timestamp.valueOf(now.toLocalDate().plusDays(1).atStartOfDay()));
    }

    private static TaskBoardItem item(ResultSet rs) throws SQLException {
        return new TaskBoardItem(rs.getObject("id", UUID.class), rs.getString("title"), rs.getString("description"),
                TaskType.valueOf(rs.getString("type")), TaskPriority.valueOf(rs.getString("priority")),
                TaskStatus.valueOf(rs.getString("status")), time(rs, "due_at"), time(rs, "completed_at"),
                rs.getObject("contact_id", UUID.class), rs.getString("contact_name"),
                rs.getObject("assignee_id", UUID.class), rs.getString("assignee_name"),
                rs.getObject("conversation_id", UUID.class), rs.getObject("opportunity_id", UUID.class));
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
