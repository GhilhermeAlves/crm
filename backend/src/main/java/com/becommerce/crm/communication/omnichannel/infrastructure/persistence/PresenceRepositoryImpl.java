package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.PresenceRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class PresenceRepositoryImpl implements PresenceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public PresenceRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean touch(UUID companyId, UUID userId, Boolean paused, LocalDateTime now) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                INSERT INTO agent_presence AS p (company_id, user_id, paused, last_seen_at)
                VALUES (:companyId, :userId, COALESCE(:paused, FALSE), :now)
                ON CONFLICT (company_id, user_id) DO UPDATE
                   SET paused = COALESCE(:paused, p.paused), last_seen_at = EXCLUDED.last_seen_at
                RETURNING paused
                """, new MapSqlParameterSource("companyId", companyId).addValue("userId", userId)
                .addValue("paused", paused, Types.BOOLEAN).addValue("now", Timestamp.valueOf(now)), Boolean.class));
    }

    @Override
    public List<Presence> findSeenAfter(UUID companyId, LocalDateTime since) {
        return jdbc.query("SELECT user_id, paused FROM agent_presence"
                        + " WHERE company_id = :companyId AND last_seen_at > :since",
                new MapSqlParameterSource("companyId", companyId).addValue("since", Timestamp.valueOf(since)),
                (rs, n) -> new Presence(rs.getObject("user_id", UUID.class), rs.getBoolean("paused")));
    }
}
