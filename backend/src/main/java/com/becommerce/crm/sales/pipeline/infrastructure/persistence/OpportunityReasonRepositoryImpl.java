package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.OpportunityReason;
import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityReasonRepository;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class OpportunityReasonRepositoryImpl implements OpportunityReasonRepository {

    private static final RowMapper<OpportunityReason> MAPPER =
            (rs, n) -> new OpportunityReason(rs.getObject("id", UUID.class), rs.getString("name"));

    private final NamedParameterJdbcTemplate jdbc;

    public OpportunityReasonRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existsAny(UUID companyId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM opportunity_reasons WHERE company_id = :companyId)",
                new MapSqlParameterSource("companyId", companyId), Boolean.class));
    }

    @Override
    public List<OpportunityReason> findActive(UUID companyId, ReasonKind kind) {
        return jdbc.query("""
                SELECT id, name FROM opportunity_reasons
                 WHERE company_id = :companyId AND kind = :kind AND active ORDER BY LOWER(name)
                """, params(companyId, kind), MAPPER);
    }

    @Override
    public Optional<OpportunityReason> findActive(UUID companyId, ReasonKind kind, UUID id) {
        return jdbc.query("""
                SELECT id, name FROM opportunity_reasons
                 WHERE company_id = :companyId AND kind = :kind AND id = :id AND active
                """, params(companyId, kind).addValue("id", id), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<OpportunityReason> add(UUID companyId, ReasonKind kind, String name) {
        return jdbc.query("""
                INSERT INTO opportunity_reasons AS r (id, company_id, kind, name)
                VALUES (:id, :companyId, :kind, :name)
                ON CONFLICT (company_id, segment, kind, LOWER(name)) DO UPDATE
                   SET active = TRUE, name = EXCLUDED.name, updated_at = CURRENT_TIMESTAMP
                 WHERE NOT r.active
                RETURNING id, name
                """, params(companyId, kind).addValue("id", UUID.randomUUID()).addValue("name", name), MAPPER)
                .stream().findFirst();
    }

    @Override
    public boolean existsOtherActive(UUID companyId, ReasonKind kind, String name, UUID exceptId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM opportunity_reasons
                                WHERE company_id = :companyId AND kind = :kind AND LOWER(name) = LOWER(:name)
                                  AND id <> :exceptId AND active)
                """, params(companyId, kind).addValue("name", name).addValue("exceptId", exceptId), Boolean.class));
    }

    @Override
    public void rename(UUID companyId, ReasonKind kind, UUID id, String name) {
        MapSqlParameterSource params = params(companyId, kind).addValue("id", id).addValue("name", name);
        // Um motivo removido com o mesmo nome prenderia o índice único: ele cede o nome.
        jdbc.update("""
                UPDATE opportunity_reasons SET name = LEFT(name, 40) || ' ' || id
                 WHERE company_id = :companyId AND kind = :kind AND LOWER(name) = LOWER(:name) AND id <> :id
                   AND NOT active
                """, params);
        jdbc.update("""
                UPDATE opportunity_reasons SET name = :name, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, params);
    }

    @Override
    public void deactivate(UUID companyId, UUID id) {
        jdbc.update("""
                UPDATE opportunity_reasons SET active = FALSE, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, new MapSqlParameterSource("companyId", companyId).addValue("id", id));
    }

    private static MapSqlParameterSource params(UUID companyId, ReasonKind kind) {
        return new MapSqlParameterSource("companyId", companyId).addValue("kind", kind.name());
    }
}
