package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.ConversationEventResponse;
import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationEventRepository;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class ConversationEventRepositoryImpl implements ConversationEventRepository {

    private static final int NAME_MAX = 160;
    private static final int DETAIL_MAX = 255;

    private final NamedParameterJdbcTemplate jdbc;

    public ConversationEventRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(UUID companyId, UUID conversationId, ConversationEventType type, Actor actor, String detail,
                       LocalDateTime at) {
        jdbc.update("""
                INSERT INTO omnichannel_conversation_events
                    (id, company_id, conversation_id, type, actor_id, actor_name, detail, created_at)
                VALUES (:id, :companyId, :conversationId, :type, :actorId, :actorName, :detail, :createdAt)
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID())
                .addValue("companyId", companyId)
                .addValue("conversationId", conversationId)
                .addValue("type", type.name())
                .addValue("actorId", actor == null ? null : actor.userId(), Types.OTHER)
                .addValue("actorName", actor == null ? null : cut(actor.name(), NAME_MAX), Types.VARCHAR)
                .addValue("detail", cut(detail, DETAIL_MAX), Types.VARCHAR)
                .addValue("createdAt", Timestamp.valueOf(at)));
    }

    @Override
    public java.util.Optional<LocalDateTime> lastAt(UUID companyId, UUID conversationId, ConversationEventType type) {
        Timestamp at = jdbc.queryForObject("""
                SELECT MAX(created_at) FROM omnichannel_conversation_events
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND type = :type
                """, new MapSqlParameterSource("companyId", companyId)
                        .addValue("conversationId", conversationId).addValue("type", type.name()), Timestamp.class);
        return java.util.Optional.ofNullable(at).map(Timestamp::toLocalDateTime);
    }

    @Override
    public List<ConversationEventResponse> findRecent(UUID companyId, UUID conversationId, int limit) {
        return jdbc.query("""
                SELECT * FROM (
                    SELECT id, type, actor_id, actor_name, detail, created_at
                      FROM omnichannel_conversation_events
                     WHERE company_id = :companyId AND conversation_id = :conversationId
                     ORDER BY created_at DESC
                     LIMIT :limit) recent
                 ORDER BY created_at
                """, new MapSqlParameterSource("companyId", companyId)
                        .addValue("conversationId", conversationId).addValue("limit", limit),
                (rs, n) -> new ConversationEventResponse(rs.getObject("id", UUID.class),
                        ConversationEventType.valueOf(rs.getString("type")),
                        rs.getObject("actor_id", UUID.class), rs.getString("actor_name"),
                        rs.getString("detail"), rs.getTimestamp("created_at").toLocalDateTime()));
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
