package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.PipelineAiGuide;
import com.becommerce.crm.sales.pipeline.application.port.out.PipelineAiGuideRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class PipelineAiGuideRepositoryImpl implements PipelineAiGuideRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public PipelineAiGuideRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<PipelineAiGuide> find(UUID companyId, UUID pipelineId) {
        return jdbc.query("""
                SELECT content, updated_at FROM pipeline_ai_guides
                 WHERE company_id = :companyId AND pipeline_id = :pipelineId
                """, params(companyId, pipelineId), (rs, n) -> new PipelineAiGuide(rs.getString("content"),
                rs.getTimestamp("updated_at").toLocalDateTime())).stream().findFirst();
    }

    @Override
    public void save(UUID companyId, UUID pipelineId, String content, UUID userId) {
        jdbc.update("""
                INSERT INTO pipeline_ai_guides (pipeline_id, company_id, content, updated_by)
                VALUES (:pipelineId, :companyId, :content, :userId)
                ON CONFLICT (pipeline_id) DO UPDATE
                   SET content = EXCLUDED.content, updated_by = EXCLUDED.updated_by,
                       updated_at = CURRENT_TIMESTAMP
                """, params(companyId, pipelineId).addValue("content", content).addValue("userId", userId));
    }

    private static MapSqlParameterSource params(UUID companyId, UUID pipelineId) {
        return new MapSqlParameterSource("companyId", companyId).addValue("pipelineId", pipelineId);
    }
}
