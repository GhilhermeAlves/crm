package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProfileRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class WhatsAppProfileRepositoryImpl implements WhatsAppProfileRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public WhatsAppProfileRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean isFirstInbound(UUID companyId, UUID conversationId) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (SELECT 1 FROM omnichannel_messages
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND direction = 'INBOUND'
                 LIMIT 2) m
                """, new MapSqlParameterSource("companyId", companyId).addValue("conversationId", conversationId),
                Integer.class);
        return count != null && count == 1;
    }

    @Override
    public void setAvatarIfMissing(UUID companyId, UUID contactId, String avatarUrl) {
        jdbc.update("""
                UPDATE contacts SET avatar_url = :avatarUrl, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :contactId AND (avatar_url IS NULL OR avatar_url = '')
                """, new MapSqlParameterSource("companyId", companyId).addValue("contactId", contactId)
                .addValue("avatarUrl", avatarUrl));
    }

    @Override
    public void setNameIfPlaceholder(UUID companyId, UUID contactId, String firstName, String lastName) {
        jdbc.update("""
                UPDATE contacts SET first_name = :firstName, last_name = :lastName, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :companyId AND id = :contactId
                   AND (TRIM(first_name) = '' OR first_name = 'Contato' OR first_name ~ '^[+0-9 ()-]+$')
                """, new MapSqlParameterSource("companyId", companyId).addValue("contactId", contactId)
                .addValue("firstName", firstName).addValue("lastName", lastName));
    }
}
