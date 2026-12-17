package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.CloseReasonRepository;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class CloseReasonRepositoryImpl implements CloseReasonRepository {

    private static final RowMapper<CloseReasonResponse> MAPPER =
            (rs, n) -> new CloseReasonResponse(rs.getObject("id", UUID.class), rs.getString("name"));

    private final NamedParameterJdbcTemplate jdbc;

    public CloseReasonRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean existsAny(UUID companyId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM omnichannel_close_reasons WHERE company_id = :companyId)",
                params(companyId), Boolean.class));
    }

    @Override
    public List<CloseReasonResponse> findActive(UUID companyId) {
        return jdbc.query("""
                SELECT id, name FROM omnichannel_close_reasons
                 WHERE company_id = :companyId AND active ORDER BY LOWER(name)
                """, params(companyId), MAPPER);
    }

    @Override
    public Optional<CloseReasonResponse> findActive(UUID companyId, UUID id) {
        return jdbc.query("""
                SELECT id, name FROM omnichannel_close_reasons
                 WHERE company_id = :companyId AND id = :id AND active
                """, params(companyId).addValue("id", id), MAPPER).stream().findFirst();
    }

    @Override
    public Optional<CloseReasonResponse> add(UUID companyId, String name) {
        return jdbc.query("""
                INSERT INTO omnichannel_close_reasons (id, company_id, name)
                VALUES (:id, :companyId, :name)
                ON CONFLICT (company_id, segment, LOWER(name)) DO UPDATE
                   SET active = TRUE, name = EXCLUDED.name, updated_at = CURRENT_TIMESTAMP
                 WHERE NOT omnichannel_close_reasons.active
                RETURNING id, name
                """, params(companyId).addValue("id", UUID.randomUUID()).addValue("name", name), MAPPER)
                .stream().findFirst();
    }

    @Override
    public boolean existsOtherActive(UUID companyId, String name, UUID exceptId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM omnichannel_close_reasons
                                WHERE company_id = :companyId AND LOWER(name) = LOWER(:name) AND id <> :exceptId
                                  AND active)
                """, params(companyId).addValue("name", name).addValue("exceptId", exceptId, Types.OTHER),
                Boolean.class));
    }

    @Override
    public void rename(UUID companyId, UUID id, String name) {
        // Um motivo removido com o mesmo nome prenderia o índice único: ele cede o nome.
        jdbc.update("""
                UPDATE omnichannel_close_reasons SET name = LEFT(name, 40) || ' ' || id
                 WHERE company_id = :companyId AND LOWER(name) = LOWER(:name) AND id <> :id AND NOT active
                """, params(companyId).addValue("id", id).addValue("name", name));
        jdbc.update("""
                UPDATE omnichannel_close_reasons SET name = :name, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, params(companyId).addValue("id", id).addValue("name", name));
    }

    @Override
    public void deactivate(UUID companyId, UUID id) {
        jdbc.update("""
                UPDATE omnichannel_close_reasons SET active = FALSE, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, params(companyId).addValue("id", id));
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }
}
