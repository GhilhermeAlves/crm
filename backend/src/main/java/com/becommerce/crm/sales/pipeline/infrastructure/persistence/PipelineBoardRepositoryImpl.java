package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.BoardCard;
import com.becommerce.crm.sales.pipeline.application.dto.BoardFilter;
import com.becommerce.crm.sales.pipeline.application.dto.BoardSort;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineSettings.StageSettings;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineBoardRepository;
import com.becommerce.crm.sales.pipeline.domain.OpportunityStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Repository
public class PipelineBoardRepositoryImpl implements PipelineBoardRepository {

    /** Ganhas e perdidas não têm posição: as mais recentes primeiro. */
    private static final Map<BoardSort, String> ORDER = Map.of(
            BoardSort.POSITION, "closed_at DESC, board_position, created_at DESC",
            BoardSort.STAGE_AGE, "closed_at DESC, entered_at",
            BoardSort.VALUE, "value DESC",
            BoardSort.NEWEST, "created_at DESC",
            BoardSort.CLOSE_DATE, "expected_close_date NULLS LAST");

    private static final String CARDS = """
            SELECT o.id, o.number, o.title, o.value, o.status, o.stage_id, o.contact_id, o.assigned_to,
                   o.expected_close_date, o.created_at, o.board_position,
                   COALESCE(o.loss_reason, o.reason_name) AS reason,
                   CASE WHEN o.status = 'OPEN' THEN CAST(o.stage_id AS TEXT) ELSE o.status END AS board_column,
                   COALESCE(o.stage_entered_at, o.created_at) AS entered_at,
                   COALESCE(o.won_at, o.lost_at) AS closed_at,
                   NULLIF(TRIM(CONCAT_WS(' ', c.first_name, c.last_name)), '') AS contact_name, c.avatar_url,
                   COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email) AS assignee_name,
                   (o.status = 'OPEN' AND COALESCE(s.stale_days, p.stale_days, 0) > 0
                    AND COALESCE(o.stage_entered_at, o.created_at)
                        <= CAST(:now AS TIMESTAMP) - make_interval(days => COALESCE(s.stale_days, p.stale_days, 0))
                   ) AS is_stale,
                   (SELECT MAX(m.created_at) FROM omnichannel_conversations cv
                      JOIN omnichannel_messages m ON m.conversation_id = cv.id AND m.direction = 'INBOUND'
                     WHERE cv.company_id = o.company_id AND cv.contact_id = o.contact_id) AS last_inbound_at,
                   (SELECT MAX(m.created_at) FROM omnichannel_conversations cv
                      JOIN omnichannel_messages m ON m.conversation_id = cv.id AND m.direction = 'OUTBOUND'
                     WHERE cv.company_id = o.company_id AND cv.contact_id = o.contact_id) AS last_outbound_at
              FROM opportunities o
              JOIN pipelines p ON p.id = o.pipeline_id
              JOIN stages s ON s.id = o.stage_id
              LEFT JOIN contacts c ON c.id = o.contact_id
              LEFT JOIN users u ON u.id = o.assigned_to
             WHERE o.company_id = :companyId AND o.pipeline_id = :pipelineId
               AND (o.status = 'OPEN' OR COALESCE(o.won_at, o.lost_at) >= :closedSince)
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public PipelineBoardRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void lockByOpportunity(UUID companyId, UUID opportunityId) {
        jdbc.queryForList("""
                SELECT id FROM pipelines
                 WHERE company_id = :companyId
                   AND id = (SELECT pipeline_id FROM opportunities WHERE id = :id AND company_id = :companyId)
                   FOR NO KEY UPDATE
                """, params(companyId).addValue("id", opportunityId), UUID.class);
    }

    @Override
    public void lockPipeline(UUID companyId, UUID pipelineId) {
        jdbc.queryForList("SELECT id FROM pipelines WHERE company_id = :companyId AND id = :id FOR NO KEY UPDATE",
                params(companyId).addValue("id", pipelineId), UUID.class);
    }

    @Override
    public void assignNumber(UUID companyId, UUID opportunityId) {
        Long number = jdbc.queryForObject("""
                INSERT INTO opportunity_counters AS n (company_id, last_number) VALUES (:companyId, 1)
                ON CONFLICT (company_id) DO UPDATE SET last_number = n.last_number + 1
                RETURNING last_number
                """, params(companyId), Long.class);
        jdbc.update("UPDATE opportunities SET number = :number WHERE id = :id AND company_id = :companyId",
                params(companyId).addValue("id", opportunityId).addValue("number", number));
    }

    @Override
    public void place(UUID companyId, UUID opportunityId, UUID stageId, UUID afterId, LocalDateTime enteredAt) {
        MapSqlParameterSource params = params(companyId).addValue("id", opportunityId).addValue("stageId", stageId);
        if (enteredAt != null) {
            jdbc.update("UPDATE opportunities SET stage_entered_at = :at WHERE id = :id AND company_id = :companyId",
                    params.addValue("at", Timestamp.valueOf(enteredAt)));
        }
        List<UUID> ids = new ArrayList<>(jdbc.queryForList("""
                SELECT id FROM opportunities
                 WHERE company_id = :companyId AND stage_id = :stageId AND status = 'OPEN' AND id <> :id
                 ORDER BY board_position, created_at DESC, id
                """, params, UUID.class));
        // Cartão de referência que saiu da coluna: vai para o topo (indexOf = -1).
        ids.add(ids.indexOf(afterId) + 1, opportunityId);
        MapSqlParameterSource[] rows = new MapSqlParameterSource[ids.size()];
        for (int i = 0; i < rows.length; i++) {
            rows[i] = params(companyId).addValue("id", ids.get(i)).addValue("position", i + 1);
        }
        jdbc.batchUpdate("""
                UPDATE opportunities SET board_position = :position
                 WHERE id = :id AND company_id = :companyId AND board_position <> :position
                """, rows);
    }

    @Override
    public List<Row> find(UUID companyId, UUID pipelineId, BoardFilter filter, LocalDateTime now,
                          LocalDateTime closedSince, int limit) {
        MapSqlParameterSource params = params(companyId).addValue("pipelineId", pipelineId)
                .addValue("now", Timestamp.valueOf(now)).addValue("closedSince", Timestamp.valueOf(closedSince))
                .addValue("limit", limit);
        String cards = CARDS + filterSql(filter, params);
        return jdbc.query("WITH cards AS (" + cards + "), ranked AS (SELECT cards.*,"
                + " ROW_NUMBER() OVER (PARTITION BY board_column ORDER BY " + ORDER.get(filter.sort()) + ", id) AS rn,"
                + " COUNT(*) OVER (PARTITION BY board_column) AS column_total,"
                + " COALESCE(SUM(value) OVER (PARTITION BY board_column), 0) AS column_value,"
                + " COUNT(*) FILTER (WHERE is_stale) OVER (PARTITION BY board_column) AS column_stale"
                + " FROM cards" + (filter.stale() ? " WHERE is_stale" : "") + ")"
                + " SELECT * FROM ranked WHERE rn <= :limit ORDER BY board_column, rn", params, (rs, n) -> row(rs));
    }

    @Override
    public PipelineSettings settings(UUID companyId, UUID pipelineId) {
        MapSqlParameterSource params = params(companyId).addValue("id", pipelineId);
        List<StageSettings> stages = jdbc.query("""
                SELECT id, name, color, probability, stale_days FROM stages
                 WHERE company_id = :companyId AND pipeline_id = :id ORDER BY "order", created_at
                """, params, (rs, n) -> new StageSettings(rs.getObject("id", UUID.class), rs.getString("name"),
                rs.getString("color"), rs.getInt("probability"), rs.getObject("stale_days", Integer.class)));
        return jdbc.queryForObject("SELECT name, stale_days FROM pipelines WHERE company_id = :companyId AND id = :id",
                params, (rs, n) -> new PipelineSettings(rs.getString("name"),
                        rs.getObject("stale_days", Integer.class), stages));
    }

    @Override
    public void saveSettings(UUID companyId, UUID pipelineId, PipelineSettings settings) {
        jdbc.update("""
                UPDATE pipelines SET name = :name, stale_days = :staleDays, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, params(companyId).addValue("id", pipelineId).addValue("name", settings.name().trim())
                .addValue("staleDays", settings.staleDays()));
        int order = 1;
        for (StageSettings stage : settings.stages()) {
            MapSqlParameterSource params = params(companyId).addValue("pipelineId", pipelineId)
                    .addValue("id", stage.id() == null ? UUID.randomUUID() : stage.id())
                    .addValue("name", stage.name().trim()).addValue("color", stage.color())
                    .addValue("probability", stage.probability()).addValue("staleDays", stage.staleDays())
                    .addValue("order", order++);
            jdbc.update(stage.id() == null ? """
                    INSERT INTO stages (id, pipeline_id, company_id, name, color, "order", probability, stale_days)
                    VALUES (:id, :pipelineId, :companyId, :name, :color, :order, :probability, :staleDays)
                    """ : """
                    UPDATE stages SET name = :name, color = :color, "order" = :order, probability = :probability,
                           stale_days = :staleDays, updated_at = CURRENT_TIMESTAMP
                     WHERE id = :id AND pipeline_id = :pipelineId AND company_id = :companyId
                    """, params);
        }
    }

    private static String filterSql(BoardFilter filter, MapSqlParameterSource params) {
        StringBuilder sql = new StringBuilder();
        if (filter.unassigned()) {
            sql.append(" AND o.assigned_to IS NULL");
        } else if (filter.assignedTo() != null) {
            sql.append(" AND o.assigned_to = :assignedTo");
            params.addValue("assignedTo", filter.assignedTo());
        }
        if (filter.from() != null) {
            sql.append(" AND o.created_at >= :from");
            params.addValue("from", Timestamp.valueOf(filter.from().atStartOfDay()));
        }
        if (filter.to() != null) {
            sql.append(" AND o.created_at < :until");
            params.addValue("until", Timestamp.valueOf(filter.to().plusDays(1).atStartOfDay()));
        }
        if (filter.text() != null && !filter.text().isBlank()) {
            textSql(filter.text().trim(), sql, params);
        }
        return sql.toString();
    }

    /** Título, cliente, telefone ou número. "#12" procura só o número. */
    private static void textSql(String text, StringBuilder sql, MapSqlParameterSource params) {
        if (text.matches("#\\d{1,18}")) {
            sql.append(" AND o.number = :number");
            params.addValue("number", Long.parseLong(text.substring(1)));
            return;
        }
        String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        sql.append(" AND (app.fold_text(o.title) LIKE '%' || app.fold_text(:text) || '%'")
                .append(" OR app.fold_text(CONCAT_WS(' ', c.first_name, c.last_name))")
                .append(" LIKE '%' || app.fold_text(:text) || '%'");
        params.addValue("text", escaped);
        if (text.matches("\\d{1,18}")) {
            sql.append(" OR o.number = :number");
            params.addValue("number", Long.parseLong(text));
        }
        // Telefone digitado com espaços, traço ou parênteses.
        String digits = text.replaceAll("\\D", "");
        if (digits.length() >= 4 && text.matches("[\\d\\s()+.-]+")) {
            sql.append(" OR regexp_replace(CONCAT_WS(' ', c.phone, c.mobile), '[^0-9]', '', 'g') LIKE :phone");
            params.addValue("phone", "%" + digits + "%");
        }
        sql.append(")");
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }

    private static Row row(ResultSet rs) throws SQLException {
        return new Row(rs.getString("board_column"), rs.getLong("column_total"), rs.getBigDecimal("column_value"),
                rs.getLong("column_stale"), new BoardCard(rs.getObject("id", UUID.class),
                rs.getObject("number", Long.class), rs.getString("title"), rs.getBigDecimal("value"),
                OpportunityStatus.valueOf(rs.getString("status")), rs.getObject("stage_id", UUID.class),
                rs.getObject("contact_id", UUID.class), rs.getString("contact_name"),
                rs.getObject("assigned_to", UUID.class), rs.getString("assignee_name"),
                time(rs, "expected_close_date"), time(rs, "entered_at"), time(rs, "closed_at"),
                time(rs, "created_at"), rs.getBoolean("is_stale"), rs.getString("reason"),
                time(rs, "last_inbound_at"), time(rs, "last_outbound_at"), rs.getString("avatar_url")));
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
