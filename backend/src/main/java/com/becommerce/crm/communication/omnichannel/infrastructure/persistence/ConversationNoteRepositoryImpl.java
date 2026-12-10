package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationNoteRepository;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ConversationNoteRepositoryImpl implements ConversationNoteRepository {

    private static final RowMapper<Note> MAPPER = (rs, n) -> new Note(rs.getObject("id", UUID.class),
            rs.getString("body"), rs.getObject("author_id", UUID.class), rs.getString("author_name"),
            rs.getTimestamp("created_at").toLocalDateTime());

    private final NamedParameterJdbcTemplate jdbc;

    public ConversationNoteRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Note> findRecent(UUID companyId, UUID conversationId, int limit) {
        return jdbc.query("""
                SELECT * FROM (SELECT * FROM omnichannel_conversation_notes
                                WHERE company_id = :companyId AND conversation_id = :conversationId
                                ORDER BY created_at DESC, id LIMIT :limit) recent
                 ORDER BY created_at, id
                """, params(companyId).addValue("conversationId", conversationId).addValue("limit", limit), MAPPER);
    }

    @Override
    public Optional<Note> find(UUID companyId, UUID conversationId, UUID noteId) {
        return jdbc.query("""
                SELECT * FROM omnichannel_conversation_notes
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND id = :id
                """, params(companyId).addValue("conversationId", conversationId).addValue("id", noteId), MAPPER)
                .stream().findFirst();
    }

    @Override
    public void add(UUID companyId, UUID conversationId, Note note) {
        jdbc.update("""
                INSERT INTO omnichannel_conversation_notes
                    (id, company_id, conversation_id, body, author_id, author_name, created_at)
                VALUES (:id, :companyId, :conversationId, :body, :authorId, :authorName, :createdAt)
                """, params(companyId).addValue("id", note.id()).addValue("conversationId", conversationId)
                .addValue("body", note.body()).addValue("authorId", note.authorId(), Types.OTHER)
                .addValue("authorName", note.authorName())
                .addValue("createdAt", Timestamp.valueOf(note.createdAt())));
    }

    @Override
    public void delete(UUID companyId, UUID noteId) {
        jdbc.update("DELETE FROM omnichannel_conversation_notes WHERE company_id = :companyId AND id = :id",
                params(companyId).addValue("id", noteId));
    }

    private static MapSqlParameterSource params(UUID companyId) {
        return new MapSqlParameterSource("companyId", companyId);
    }
}
