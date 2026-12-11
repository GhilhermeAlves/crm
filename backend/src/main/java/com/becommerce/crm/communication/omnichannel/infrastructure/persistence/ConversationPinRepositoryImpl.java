package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.ConversationPinRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class ConversationPinRepositoryImpl implements ConversationPinRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ConversationPinRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void pin(UUID companyId, UUID userId, UUID conversationId) {
        // Fixar de novo não muda a posição: vale a primeira vez.
        jdbc.update("""
                INSERT INTO omnichannel_pinned_conversations (company_id, user_id, conversation_id)
                VALUES (:companyId, :userId, :conversationId)
                ON CONFLICT (user_id, conversation_id) DO NOTHING
                """, params(companyId, userId, conversationId));
    }

    @Override
    public void unpin(UUID companyId, UUID userId, UUID conversationId) {
        jdbc.update("""
                DELETE FROM omnichannel_pinned_conversations
                 WHERE company_id = :companyId AND user_id = :userId AND conversation_id = :conversationId
                """, params(companyId, userId, conversationId));
    }

    private static MapSqlParameterSource params(UUID companyId, UUID userId, UUID conversationId) {
        return new MapSqlParameterSource()
                .addValue("companyId", companyId)
                .addValue("userId", userId)
                .addValue("conversationId", conversationId);
    }
}
