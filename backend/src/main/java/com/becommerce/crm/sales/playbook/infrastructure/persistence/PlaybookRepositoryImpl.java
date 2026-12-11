package com.becommerce.crm.sales.playbook.infrastructure.persistence;

import com.becommerce.crm.sales.playbook.application.dto.Playbook;
import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide.Step;
import com.becommerce.crm.sales.playbook.application.port.out.PlaybookRepository;
import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Repository
public class PlaybookRepositoryImpl implements PlaybookRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public PlaybookRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Playbook find(UUID companyId, UUID pipelineId) {
        MapSqlParameterSource params = params(companyId).addValue("pipelineId", pipelineId);
        int version = jdbc.queryForList("""
                SELECT version FROM sales_playbooks WHERE company_id = :companyId AND pipeline_id = :pipelineId
                """, params, Integer.class).stream().findFirst().orElse(0);
        return new Playbook(version, jdbc.query("""
                SELECT * FROM playbook_items WHERE company_id = :companyId AND pipeline_id = :pipelineId
                 ORDER BY position, id
                """, params, (rs, n) -> new PlaybookItem(rs.getObject("id", UUID.class),
                PlaybookItemKind.valueOf(rs.getString("kind")), rs.getObject("stage_id", UUID.class),
                rs.getString("title"), rs.getString("body"), rs.getBoolean("required"),
                rs.getObject("starts_on", LocalDate.class), rs.getObject("ends_on", LocalDate.class))));
    }

    @Override
    public void save(UUID companyId, UUID pipelineId, List<PlaybookItem> items) {
        MapSqlParameterSource params = params(companyId).addValue("pipelineId", pipelineId);
        jdbc.update("""
                INSERT INTO sales_playbooks AS p (pipeline_id, company_id) VALUES (:pipelineId, :companyId)
                ON CONFLICT (pipeline_id) DO UPDATE
                   SET version = p.version + 1, updated_at = CURRENT_TIMESTAMP
                """, params);
        List<UUID> kept = items.stream().map(PlaybookItem::id).filter(Objects::nonNull).toList();
        jdbc.update("DELETE FROM playbook_items WHERE company_id = :companyId AND pipeline_id = :pipelineId"
                + (kept.isEmpty() ? "" : " AND id NOT IN (:kept)"), params.addValue("kept", kept));
        MapSqlParameterSource[] rows = new MapSqlParameterSource[items.size()];
        for (int i = 0; i < rows.length; i++) {
            PlaybookItem item = items.get(i);
            rows[i] = params(companyId).addValue("pipelineId", pipelineId)
                    .addValue("id", item.id() == null ? UUID.randomUUID() : item.id())
                    .addValue("kind", item.kind().name()).addValue("stageId", item.stageId(), Types.OTHER)
                    .addValue("title", item.title(), Types.VARCHAR).addValue("body", item.body())
                    .addValue("required", item.required()).addValue("startsOn", item.startsOn(), Types.DATE)
                    .addValue("endsOn", item.endsOn(), Types.DATE).addValue("position", i);
        }
        jdbc.batchUpdate("""
                INSERT INTO playbook_items (id, company_id, pipeline_id, stage_id, kind, title, body, required,
                                            starts_on, ends_on, position)
                VALUES (:id, :companyId, :pipelineId, :stageId, :kind, :title, :body, :required,
                        :startsOn, :endsOn, :position)
                ON CONFLICT (id) DO UPDATE
                   SET stage_id = EXCLUDED.stage_id, kind = EXCLUDED.kind, title = EXCLUDED.title,
                       body = EXCLUDED.body, required = EXCLUDED.required, starts_on = EXCLUDED.starts_on,
                       ends_on = EXCLUDED.ends_on, position = EXCLUDED.position
                """, rows);
    }

    @Override
    public List<Step> steps(UUID companyId, UUID opportunityId, UUID stageId) {
        return jdbc.query("""
                SELECT i.id, i.body, i.required, c.done_at,
                       COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email) AS done_by
                  FROM playbook_items i
                  LEFT JOIN opportunity_checklist c ON c.item_id = i.id AND c.opportunity_id = :opportunityId
                  LEFT JOIN users u ON u.id = c.done_by
                 WHERE i.company_id = :companyId AND i.stage_id = :stageId AND i.kind = 'STEP'
                 ORDER BY i.position, i.id
                """, params(companyId).addValue("opportunityId", opportunityId).addValue("stageId", stageId),
                (rs, n) -> {
                    Timestamp doneAt = rs.getTimestamp("done_at");
                    return new Step(rs.getObject("id", UUID.class), rs.getString("body"), rs.getBoolean("required"),
                            doneAt != null, rs.getString("done_by"), doneAt == null ? null : doneAt.toLocalDateTime());
                });
    }

    @Override
    public void setDone(UUID companyId, UUID opportunityId, UUID itemId, boolean done, UUID userId) {
        jdbc.update(done ? """
                INSERT INTO opportunity_checklist (opportunity_id, item_id, company_id, done_by)
                VALUES (:opportunityId, :itemId, :companyId, :userId) ON CONFLICT DO NOTHING
                """ : """
                DELETE FROM opportunity_checklist
                 WHERE company_id = :companyId AND opportunity_id = :opportunityId AND item_id = :itemId
                """, params(companyId).addValue("opportunityId", opportunityId).addValue("itemId", itemId)
                .addValue("userId", userId, Types.OTHER));
    }

    @Override
    public List<String> pendingSteps(UUID companyId, UUID opportunityId, Collection<UUID> stageIds) {
        if (stageIds.isEmpty()) {
            return List.of();
        }
        return jdbc.queryForList("""
                SELECT i.body FROM playbook_items i
                  JOIN stages s ON s.id = i.stage_id
                 WHERE i.company_id = :companyId AND i.stage_id IN (:stageIds) AND i.kind = 'STEP' AND i.required
                   AND NOT EXISTS (SELECT 1 FROM opportunity_checklist c
                                    WHERE c.item_id = i.id AND c.opportunity_id = :opportunityId)
                 ORDER BY s."order", i.position, i.id
                """, params(companyId).addValue("opportunityId", opportunityId).addValue("stageIds", stageIds),
                String.class);
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }
}
