package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class InboxAgentRepositoryImpl implements InboxAgentRepository {

    private static final String SELECT = """
            SELECT u.id, COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email) AS name
              FROM memberships m
              JOIN users u ON u.id = m.user_id
             WHERE m.company_id = :companyId AND m.status = 'ACTIVE'
               AND u.status = 'ACTIVE' AND u.deleted_at IS NULL
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public InboxAgentRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<AgentOption> findActive(UUID companyId) {
        return query(SELECT + " ORDER BY LOWER(COALESCE(u.first_name, u.email))",
                new MapSqlParameterSource("companyId", companyId));
    }

    @Override
    public Optional<AgentOption> findActive(UUID companyId, UUID userId) {
        return query(SELECT + " AND u.id = :userId",
                new MapSqlParameterSource("companyId", companyId).addValue("userId", userId)).stream().findFirst();
    }

    private List<AgentOption> query(String sql, MapSqlParameterSource params) {
        return jdbc.query(sql, params,
                (rs, n) -> new AgentOption(rs.getObject("id", UUID.class), rs.getString("name")));
    }
}
