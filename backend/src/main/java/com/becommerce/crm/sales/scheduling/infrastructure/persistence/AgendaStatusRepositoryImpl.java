package com.becommerce.crm.sales.scheduling.infrastructure.persistence;

import com.becommerce.crm.sales.scheduling.application.port.out.AgendaStatusRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class AgendaStatusRepositoryImpl implements AgendaStatusRepository {

    private static final String SQL = """
            WITH hosts AS (
                SELECT h.user_id
                  FROM appointment_types t
                  JOIN appointment_type_hosts h ON h.appointment_type_id = t.id
                  JOIN memberships m ON m.user_id = h.user_id AND m.company_id = t.company_id
                  JOIN users u ON u.id = h.user_id
                 WHERE t.company_id = :companyId AND t.active AND m.status = 'ACTIVE'
                   AND u.status = 'ACTIVE' AND u.deleted_at IS NULL
            )
            SELECT EXISTS (SELECT 1 FROM appointment_types WHERE company_id = :companyId AND active) AS has_types,
                   EXISTS (SELECT 1 FROM hosts) AS has_hosts,
                   EXISTS (SELECT 1 FROM availability_rules r JOIN hosts h ON h.user_id = r.user_id
                            WHERE r.company_id = :companyId)
                   OR EXISTS (SELECT 1 FROM availability_overrides o JOIN hosts h ON h.user_id = o.user_id
                               WHERE o.company_id = :companyId AND o.start_time IS NOT NULL) AS has_hours,
                   EXISTS (SELECT 1 FROM appointments WHERE company_id = :companyId)
                   OR EXISTS (SELECT 1 FROM schedule_blocks WHERE company_id = :companyId) AS in_use
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public AgendaStatusRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Status find(UUID companyId) {
        return jdbc.queryForObject(SQL, new MapSqlParameterSource("companyId", companyId),
                (rs, n) -> new Status(rs.getBoolean("has_types"), rs.getBoolean("has_hosts"),
                        rs.getBoolean("has_hours"), rs.getBoolean("in_use")));
    }
}
