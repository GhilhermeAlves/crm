package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityEvent;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.UUID;

@Repository
public class OpportunityEventRepositoryImpl implements OpportunityEventRepository {

    private static final int MAX_EVENTS = 300;
    private static final int MAX_TEXT = 255;
    private static final String PERSON =
            "(SELECT COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email)"
                    + " FROM users u WHERE u.id = :userId)";

    private final NamedParameterJdbcTemplate jdbc;

    public OpportunityEventRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(UUID companyId, UUID opportunityId, UUID actorId, Entry entry) {
        jdbc.update("""
                INSERT INTO opportunity_events (id, company_id, opportunity_id, type, from_value, to_value,
                                                from_stage_id, to_stage_id, note, actor_id, actor_name, created_at)
                VALUES (:id, :companyId, :opportunityId, :type, :from, :to, :fromStage, :toStage, :note, :userId,
                        %s, clock_timestamp())
                """.formatted(PERSON), params(companyId, opportunityId).addValue("id", UUID.randomUUID())
                .addValue("type", entry.type().name()).addValue("from", cut(entry.from()), Types.VARCHAR)
                .addValue("to", cut(entry.to()), Types.VARCHAR)
                .addValue("fromStage", entry.fromStageId(), Types.OTHER)
                .addValue("toStage", entry.toStageId(), Types.OTHER)
                .addValue("note", entry.note(), Types.VARCHAR).addValue("userId", actorId, Types.OTHER));
    }

    @Override
    public List<OpportunityEvent> find(UUID companyId, UUID opportunityId) {
        return jdbc.query("""
                SELECT * FROM opportunity_events
                 WHERE company_id = :companyId AND opportunity_id = :opportunityId
                 ORDER BY created_at DESC, id LIMIT :limit
                """, params(companyId, opportunityId).addValue("limit", MAX_EVENTS), (rs, n) -> new OpportunityEvent(
                rs.getObject("id", UUID.class), OpportunityEventType.valueOf(rs.getString("type")),
                rs.getString("from_value"), rs.getString("to_value"), rs.getString("note"),
                rs.getString("actor_name"), rs.getTimestamp("created_at").toLocalDateTime()));
    }

    @Override
    public String personName(UUID userId) {
        return userId == null ? null : jdbc.queryForObject("SELECT " + PERSON,
                new MapSqlParameterSource("userId", userId), String.class);
    }

    @Override
    public void setReason(UUID companyId, UUID opportunityId, OpportunityReason reason) {
        jdbc.update("""
                UPDATE opportunities SET reason_id = :reasonId, reason_name = :reasonName
                 WHERE id = :opportunityId AND company_id = :companyId
                """, params(companyId, opportunityId)
                .addValue("reasonId", reason == null ? null : reason.id(), Types.OTHER)
                .addValue("reasonName", reason == null ? null : reason.name(), Types.VARCHAR));
    }

    private static MapSqlParameterSource params(UUID companyId, UUID opportunityId) {
        return new MapSqlParameterSource("companyId", companyId).addValue("opportunityId", opportunityId);
    }

    private static String cut(String text) {
        return text == null || text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT);
    }
}
