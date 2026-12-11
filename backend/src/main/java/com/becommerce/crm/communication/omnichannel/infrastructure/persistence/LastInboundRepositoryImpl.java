package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.port.output.LastInboundRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public class LastInboundRepositoryImpl implements LastInboundRepository {

    private static final int PHONE_SUFFIX = 8;

    private final NamedParameterJdbcTemplate jdbc;

    public LastInboundRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<LocalDateTime> findByConversation(UUID companyId, UUID conversationId) {
        return max("""
                SELECT MAX(created_at) FROM omnichannel_messages
                 WHERE company_id = :companyId AND conversation_id = :conversationId AND direction = 'INBOUND'
                """, new MapSqlParameterSource("companyId", companyId).addValue("conversationId", conversationId));
    }

    @Override
    public Optional<LocalDateTime> findByPhone(UUID companyId, UUID channelId, String phone) {
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (digits.length() < PHONE_SUFFIX) {
            return Optional.empty();
        }
        return max("""
                SELECT MAX(m.created_at)
                  FROM omnichannel_conversations c
                  JOIN omnichannel_messages m ON m.conversation_id = c.id AND m.direction = 'INBOUND'
                 WHERE c.company_id = :companyId AND c.channel_id = :channelId AND NOT c.is_group
                   AND RIGHT(regexp_replace(c.external_phone, '\\D', '', 'g'), 8) = :suffix
                """, new MapSqlParameterSource("companyId", companyId).addValue("channelId", channelId)
                .addValue("suffix", digits.substring(digits.length() - PHONE_SUFFIX)));
    }

    private Optional<LocalDateTime> max(String sql, MapSqlParameterSource params) {
        return Optional.ofNullable(jdbc.queryForObject(sql, params, Timestamp.class)).map(Timestamp::toLocalDateTime);
    }
}
