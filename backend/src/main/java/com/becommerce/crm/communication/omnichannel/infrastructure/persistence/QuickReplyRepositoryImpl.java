package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.QuickReplyRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public class QuickReplyRepositoryImpl implements QuickReplyRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public QuickReplyRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<QuickReplyResponse> findAll(UUID companyId) {
        return jdbc.query("""
                SELECT id, shortcut, body FROM omnichannel_quick_replies
                 WHERE company_id = :companyId ORDER BY shortcut
                """, new MapSqlParameterSource("companyId", companyId),
                (rs, n) -> new QuickReplyResponse(rs.getObject("id", UUID.class), rs.getString("shortcut"),
                        rs.getString("body")));
    }

    @Override
    public void add(UUID companyId, QuickReplyResponse reply) {
        jdbc.update("""
                INSERT INTO omnichannel_quick_replies (id, company_id, shortcut, body)
                VALUES (:id, :companyId, :shortcut, :body)
                """, params(companyId, reply));
    }

    @Override
    public boolean update(UUID companyId, QuickReplyResponse reply) {
        return jdbc.update("""
                UPDATE omnichannel_quick_replies
                   SET shortcut = :shortcut, body = :body, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :id
                """, params(companyId, reply)) > 0;
    }

    @Override
    public boolean delete(UUID companyId, UUID id) {
        return jdbc.update("DELETE FROM omnichannel_quick_replies WHERE company_id = :companyId AND id = :id",
                new MapSqlParameterSource("companyId", companyId).addValue("id", id)) > 0;
    }

    private static MapSqlParameterSource params(UUID companyId, QuickReplyResponse reply) {
        return new MapSqlParameterSource("companyId", companyId).addValue("id", reply.id())
                .addValue("shortcut", reply.shortcut()).addValue("body", reply.body());
    }
}
