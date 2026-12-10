package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.CloseReasonResponse;
import com.becommerce.crm.communication.omnichannel.application.dto.TicketResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.TicketRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

@Repository
public class TicketRepositoryImpl implements TicketRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public TicketRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public OptionalLong openIfNone(UUID companyId, UUID conversationId, LocalDateTime at) {
        MapSqlParameterSource params = new MapSqlParameterSource("companyId", companyId)
                .addValue("conversationId", conversationId);
        if (hasOpen(params)) {
            return OptionalLong.empty();
        }
        // A linha do contador fica travada até o fim da transação: quem chegar junto espera
        // aqui e, ao conferir de novo, encontra o protocolo já aberto.
        jdbc.queryForObject("""
                INSERT INTO omnichannel_ticket_counters (company_id) VALUES (:companyId)
                ON CONFLICT (company_id) DO UPDATE SET last_number = omnichannel_ticket_counters.last_number
                RETURNING last_number
                """, params, Long.class);
        if (hasOpen(params)) {
            return OptionalLong.empty();
        }
        Long number = jdbc.queryForObject("""
                UPDATE omnichannel_ticket_counters SET last_number = last_number + 1
                 WHERE company_id = :companyId RETURNING last_number
                """, params, Long.class);
        jdbc.update("""
                INSERT INTO omnichannel_tickets (id, company_id, conversation_id, number, opened_at)
                VALUES (:id, :companyId, :conversationId, :number, :at)
                """, params.addValue("id", UUID.randomUUID()).addValue("number", number)
                .addValue("at", Timestamp.valueOf(at)));
        return OptionalLong.of(number);
    }

    private boolean hasOpen(MapSqlParameterSource params) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM omnichannel_tickets
                                WHERE company_id = :companyId AND conversation_id = :conversationId
                                  AND closed_at IS NULL)
                """, params, Boolean.class));
    }

    @Override
    public void closeOpen(UUID companyId, UUID conversationId, CloseReasonResponse reason, String note,
                          Actor actor, LocalDateTime at) {
        jdbc.update("""
                UPDATE omnichannel_tickets
                   SET closed_at = :at, close_reason_id = :reasonId, close_reason_name = :reasonName,
                       close_note = :note, closed_by = :userId, closed_by_name = LEFT(:userName, 160)
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND closed_at IS NULL
                """, new MapSqlParameterSource("companyId", companyId)
                .addValue("conversationId", conversationId)
                .addValue("at", Timestamp.valueOf(at))
                .addValue("reasonId", reason == null ? null : reason.id(), Types.OTHER)
                .addValue("reasonName", reason == null ? null : reason.name(), Types.VARCHAR)
                .addValue("note", note, Types.VARCHAR)
                .addValue("userId", actor == null ? null : actor.userId(), Types.OTHER)
                .addValue("userName", actor == null ? null : actor.name(), Types.VARCHAR));
    }

    @Override
    public void markFirstResponse(UUID companyId, UUID conversationId, LocalDateTime at) {
        jdbc.update("""
                UPDATE omnichannel_tickets SET first_responded_at = :at
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND closed_at IS NULL
                   AND first_responded_at IS NULL
                """, new MapSqlParameterSource("companyId", companyId)
                .addValue("conversationId", conversationId).addValue("at", Timestamp.valueOf(at)));
    }

    @Override
    public List<TicketResponse> findByConversation(UUID companyId, UUID conversationId, int limit) {
        return jdbc.query("""
                SELECT id, number, opened_at, closed_at, close_reason_name, close_note, closed_by_name,
                       first_responded_at, first_level, resolution_level
                  FROM omnichannel_tickets
                 WHERE company_id = :companyId AND conversation_id = :conversationId
                 ORDER BY number DESC LIMIT :limit
                """, new MapSqlParameterSource("companyId", companyId)
                        .addValue("conversationId", conversationId).addValue("limit", limit),
                (rs, n) -> new TicketResponse(rs.getObject("id", UUID.class), rs.getLong("number"),
                        rs.getTimestamp("opened_at").toLocalDateTime(),
                        rs.getTimestamp("closed_at") == null ? null : rs.getTimestamp("closed_at").toLocalDateTime(),
                        rs.getString("close_reason_name"), rs.getString("close_note"),
                        rs.getString("closed_by_name"),
                        rs.getTimestamp("first_responded_at") == null ? null
                                : rs.getTimestamp("first_responded_at").toLocalDateTime(),
                        rs.getInt("first_level"), rs.getInt("resolution_level")));
    }
}
