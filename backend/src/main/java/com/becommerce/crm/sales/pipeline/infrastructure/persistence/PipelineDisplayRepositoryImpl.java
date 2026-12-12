package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.PipelineDisplay;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineDisplayRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class PipelineDisplayRepositoryImpl implements PipelineDisplayRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public PipelineDisplayRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<PipelineDisplay> find(UUID companyId, UUID pipelineId) {
        return jdbc.query("""
                SELECT group_name, kind, item_label, item_plural, show_won, won_name, won_color,
                       show_lost, lost_name, lost_color
                  FROM pipeline_display WHERE company_id = :companyId AND pipeline_id = :pipelineId
                """, params(companyId, pipelineId), (rs, n) -> new PipelineDisplay(rs.getString("group_name"),
                rs.getString("kind"), rs.getString("item_label"), rs.getString("item_plural"),
                rs.getBoolean("show_won"), rs.getString("won_name"), rs.getString("won_color"),
                rs.getBoolean("show_lost"), rs.getString("lost_name"), rs.getString("lost_color")))
                .stream().findFirst();
    }

    @Override
    public void save(UUID companyId, UUID pipelineId, PipelineDisplay d) {
        jdbc.update("""
                INSERT INTO pipeline_display (pipeline_id, company_id, group_name, kind, item_label, item_plural,
                    show_won, won_name, won_color, show_lost, lost_name, lost_color)
                VALUES (:pipelineId, :companyId, :groupName, :kind, :itemLabel, :itemPlural,
                    :showWon, :wonName, :wonColor, :showLost, :lostName, :lostColor)
                ON CONFLICT (pipeline_id) DO UPDATE SET group_name = EXCLUDED.group_name, kind = EXCLUDED.kind,
                    item_label = EXCLUDED.item_label, item_plural = EXCLUDED.item_plural,
                    show_won = EXCLUDED.show_won, won_name = EXCLUDED.won_name, won_color = EXCLUDED.won_color,
                    show_lost = EXCLUDED.show_lost, lost_name = EXCLUDED.lost_name,
                    lost_color = EXCLUDED.lost_color, updated_at = CURRENT_TIMESTAMP
                """, params(companyId, pipelineId).addValue("groupName", d.groupName()).addValue("kind", d.kind())
                .addValue("itemLabel", d.itemLabel()).addValue("itemPlural", d.itemPlural())
                .addValue("showWon", d.showWon()).addValue("wonName", d.wonName())
                .addValue("wonColor", d.wonColor()).addValue("showLost", d.showLost())
                .addValue("lostName", d.lostName()).addValue("lostColor", d.lostColor()));
    }

    private static MapSqlParameterSource params(UUID companyId, UUID pipelineId) {
        return new MapSqlParameterSource("companyId", companyId).addValue("pipelineId", pipelineId);
    }
}
