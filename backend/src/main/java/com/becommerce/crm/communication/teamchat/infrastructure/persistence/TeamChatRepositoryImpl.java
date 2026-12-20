package com.becommerce.crm.communication.teamchat.infrastructure.persistence;

import com.becommerce.crm.communication.teamchat.application.dto.TeamMessageResponse;
import com.becommerce.crm.communication.teamchat.application.port.output.TeamChatRepository;
import com.becommerce.crm.communication.teamchat.domain.TeamChatKind;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class TeamChatRepositoryImpl implements TeamChatRepository {

    private static final int PREVIEW = 200;

    private static final String CHATS = """
            SELECT c.id, c.kind, c.name, c.created_by, LEFT(last.body, :preview) AS body, last.author_name,
                   last.created_at AS last_at,
                   (SELECT COUNT(*) FROM team_chat_messages n
                     WHERE n.chat_id = c.id AND n.seq > m.last_read_seq
                       AND n.author_id IS DISTINCT FROM m.user_id) AS unread
              FROM team_chat_members m
              JOIN team_chats c ON c.id = m.chat_id
              LEFT JOIN LATERAL (SELECT body, author_name, created_at FROM team_chat_messages x
                                  WHERE x.chat_id = c.id ORDER BY x.seq DESC LIMIT 1) last ON TRUE
             WHERE m.company_id = :companyId AND m.user_id = :userId
            """;

    private static final RowMapper<Chat> CHAT = (rs, n) -> {
        Timestamp last = rs.getTimestamp("last_at");
        return new Chat(rs.getObject("id", UUID.class), TeamChatKind.valueOf(rs.getString("kind")),
                rs.getString("name"), rs.getObject("created_by", UUID.class), rs.getString("body"),
                rs.getString("author_name"), last == null ? null : last.toLocalDateTime(), rs.getLong("unread"));
    };

    private static final RowMapper<TeamMessageResponse> MESSAGE = (rs, n) -> new TeamMessageResponse(
            rs.getObject("id", UUID.class), rs.getLong("seq"), rs.getObject("author_id", UUID.class),
            rs.getString("author_name"), rs.getString("body"), rs.getTimestamp("created_at").toLocalDateTime());

    private final NamedParameterJdbcTemplate jdbc;

    public TeamChatRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Chat> findByMember(UUID companyId, UUID userId) {
        return jdbc.query(CHATS + " ORDER BY COALESCE(last.created_at, c.created_at) DESC",
                company(companyId).addValue("userId", userId).addValue("preview", PREVIEW), CHAT);
    }

    @Override
    public Optional<Chat> findForMember(UUID companyId, UUID chatId, UUID userId) {
        return jdbc.query(CHATS + " AND c.id = :chatId", company(companyId).addValue("userId", userId)
                .addValue("chatId", chatId).addValue("preview", PREVIEW), CHAT).stream().findFirst();
    }

    @Override
    public Map<UUID, List<Member>> findMembers(UUID companyId, Collection<UUID> chatIds) {
        Map<UUID, List<Member>> members = new HashMap<>();
        if (chatIds.isEmpty()) {
            return members;
        }
        jdbc.query("""
                SELECT m.chat_id, u.id,
                       COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email) AS name
                  FROM team_chat_members m JOIN users u ON u.id = m.user_id
                 WHERE m.company_id = :companyId AND m.chat_id IN (:chatIds)
                 ORDER BY LOWER(COALESCE(u.first_name, u.email))
                """, company(companyId).addValue("chatIds", chatIds), rs -> {
                    members.computeIfAbsent(rs.getObject("chat_id", UUID.class), id -> new ArrayList<>())
                            .add(new Member(rs.getObject("id", UUID.class), rs.getString("name")));
                });
        return members;
    }

    @Override
    public UUID openDirect(UUID companyId, UUID userId, UUID otherId, LocalDateTime now) {
        String a = userId.toString();
        String b = otherId.toString();
        String key = a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
        jdbc.update("""
                INSERT INTO team_chats (id, company_id, kind, direct_key, created_by, created_at)
                VALUES (:id, :companyId, 'DIRECT', :key, :userId, :now)
                ON CONFLICT (company_id, direct_key) DO NOTHING
                """, company(companyId).addValue("id", UUID.randomUUID()).addValue("key", key)
                .addValue("userId", userId).addValue("now", Timestamp.valueOf(now)));
        UUID chatId = jdbc.queryForObject(
                "SELECT id FROM team_chats WHERE company_id = :companyId AND direct_key = :key",
                company(companyId).addValue("key", key), UUID.class);
        addMembers(companyId, chatId, List.of(userId, otherId), now);
        return chatId;
    }

    @Override
    public UUID createGroup(UUID companyId, String name, UUID createdBy, LocalDateTime now) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO team_chats (id, company_id, kind, name, created_by, created_at)
                VALUES (:id, :companyId, 'GROUP', :name, :createdBy, :now)
                """, company(companyId).addValue("id", id).addValue("name", name)
                .addValue("createdBy", createdBy).addValue("now", Timestamp.valueOf(now)));
        return id;
    }

    @Override
    public void addMembers(UUID companyId, UUID chatId, Collection<UUID> userIds, LocalDateTime now) {
        for (UUID userId : userIds) {
            jdbc.update("""
                    INSERT INTO team_chat_members (chat_id, user_id, company_id, joined_at, last_read_seq)
                    VALUES (:chatId, :userId, :companyId, :now,
                        COALESCE((SELECT MAX(seq) FROM team_chat_messages WHERE chat_id = :chatId), 0))
                    ON CONFLICT (chat_id, user_id) DO NOTHING
                    """, company(companyId).addValue("chatId", chatId).addValue("userId", userId)
                    .addValue("now", Timestamp.valueOf(now)));
        }
    }

    @Override
    public void removeMember(UUID companyId, UUID chatId, UUID userId) {
        jdbc.update("DELETE FROM team_chat_members"
                        + " WHERE company_id = :companyId AND chat_id = :chatId AND user_id = :userId",
                company(companyId).addValue("chatId", chatId).addValue("userId", userId));
    }

    @Override
    public void rename(UUID companyId, UUID chatId, String name) {
        jdbc.update("UPDATE team_chats SET name = :name WHERE company_id = :companyId AND id = :chatId",
                company(companyId).addValue("chatId", chatId).addValue("name", name));
    }

    @Override
    public void delete(UUID companyId, UUID chatId) {
        // Mensagens e participantes saem junto (ON DELETE CASCADE).
        jdbc.update("DELETE FROM team_chats WHERE company_id = :companyId AND id = :chatId",
                company(companyId).addValue("chatId", chatId));
    }

    @Override
    public List<TeamMessageResponse> findMessages(UUID companyId, UUID chatId, Long before, int limit) {
        List<TeamMessageResponse> found = new ArrayList<>(jdbc.query("""
                SELECT id, seq, author_id, author_name, body, created_at FROM team_chat_messages
                 WHERE company_id = :companyId AND chat_id = :chatId
                   AND (CAST(:before AS BIGINT) IS NULL OR seq < :before)
                 ORDER BY seq DESC LIMIT :limit
                """, company(companyId).addValue("chatId", chatId).addValue("before", before, Types.BIGINT)
                .addValue("limit", limit), MESSAGE));
        Collections.reverse(found);
        return found;
    }

    @Override
    public TeamMessageResponse addMessage(UUID companyId, UUID chatId, UUID authorId, String authorName,
                                          String body, LocalDateTime now) {
        return jdbc.queryForObject("""
                INSERT INTO team_chat_messages (id, company_id, chat_id, author_id, author_name, body, created_at)
                VALUES (:id, :companyId, :chatId, :authorId, LEFT(:authorName, 200), :body, :now)
                RETURNING id, seq, author_id, author_name, body, created_at
                """, company(companyId).addValue("id", UUID.randomUUID()).addValue("chatId", chatId)
                .addValue("authorId", authorId).addValue("authorName", authorName).addValue("body", body)
                .addValue("now", Timestamp.valueOf(now)), MESSAGE);
    }

    @Override
    public void markRead(UUID companyId, UUID chatId, UUID userId, long upTo) {
        // Nunca volta atrás nem passa da última mensagem existente.
        jdbc.update("""
                UPDATE team_chat_members
                   SET last_read_seq = GREATEST(last_read_seq, LEAST(:upTo,
                       COALESCE((SELECT MAX(seq) FROM team_chat_messages WHERE chat_id = :chatId), 0)))
                 WHERE company_id = :companyId AND chat_id = :chatId AND user_id = :userId
                """, company(companyId).addValue("chatId", chatId).addValue("userId", userId)
                .addValue("upTo", upTo));
    }

    private static MapSqlParameterSource company(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }
}
