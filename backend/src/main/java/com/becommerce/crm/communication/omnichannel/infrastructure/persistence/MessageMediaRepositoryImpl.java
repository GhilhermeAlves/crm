package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.MediaStatus;
import com.becommerce.crm.communication.omnichannel.application.dto.MessageMedia;
import com.becommerce.crm.communication.omnichannel.application.port.output.MessageMediaRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppWebhookParser;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MessageMediaRepositoryImpl implements MessageMediaRepository {

    private static final int FILE_NAME_MAX = 255;
    private static final int MIME_MAX = 120;

    private final NamedParameterJdbcTemplate jdbc;

    public MessageMediaRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void register(UUID companyId, UUID messageId, WhatsAppWebhookParser.MediaRef ref) {
        jdbc.update("""
                INSERT INTO omnichannel_message_media
                    (message_id, company_id, provider_media_id, file_name, mime_type, size_bytes)
                VALUES (:messageId, :companyId, :providerId, :fileName, :mimeType, :size)
                ON CONFLICT (message_id) DO NOTHING
                """, keys(companyId, messageId).addValue("providerId", ref.id())
                .addValue("fileName", cut(ref.fileName(), FILE_NAME_MAX))
                .addValue("mimeType", cut(ref.mimeType(), MIME_MAX)).addValue("size", ref.sizeBytes()));
    }

    @Override
    public Optional<String> findProviderMediaId(UUID companyId, UUID messageId) {
        return jdbc.query("SELECT provider_media_id FROM omnichannel_message_media"
                        + " WHERE company_id = :companyId AND message_id = :messageId"
                        + " AND provider_media_id IS NOT NULL",
                keys(companyId, messageId), (rs, n) -> rs.getString(1)).stream().findFirst();
    }

    @Override
    @Transactional
    public void store(UUID companyId, UUID messageId, MediaFile file, UUID userId) {
        UUID storageId = UUID.randomUUID();
        String fileName = cut(file.fileName(), FILE_NAME_MAX);
        MapSqlParameterSource params = keys(companyId, messageId).addValue("storageId", storageId)
                .addValue("key", storageId.toString()).addValue("fileName", fileName)
                .addValue("storedName", fileName == null ? "arquivo" : fileName)
                .addValue("mimeType", cut(file.mimeType(), MIME_MAX))
                .addValue("size", (long) file.data().length).addValue("data", file.data())
                .addValue("caption", file.caption()).addValue("userId", userId)
                .addValue("now", Timestamp.valueOf(LocalDateTime.now()));
        jdbc.update("""
                INSERT INTO storage_objects (id, company_id, object_key, file_name, content_type, size_bytes,
                                             data, created_by, created_at, conversation_media)
                VALUES (:storageId, :companyId, :key, :storedName, :mimeType, :size, :data, :userId, :now, TRUE)
                """, params);
        jdbc.update("""
                INSERT INTO omnichannel_message_media AS m
                    (message_id, company_id, storage_object_id, file_name, mime_type, size_bytes, caption, status)
                VALUES (:messageId, :companyId, :storageId, :fileName, :mimeType, :size, :caption, 'STORED')
                ON CONFLICT (message_id) DO UPDATE
                   SET storage_object_id = EXCLUDED.storage_object_id,
                       file_name = COALESCE(EXCLUDED.file_name, m.file_name),
                       mime_type = COALESCE(EXCLUDED.mime_type, m.mime_type),
                       size_bytes = EXCLUDED.size_bytes, status = 'STORED'
                """, params);
    }

    @Override
    public void markStatus(UUID companyId, UUID messageId, MediaStatus status) {
        jdbc.update("""
                INSERT INTO omnichannel_message_media (message_id, company_id, status)
                VALUES (:messageId, :companyId, :status)
                ON CONFLICT (message_id) DO UPDATE SET status = EXCLUDED.status
                """, keys(companyId, messageId).addValue("status", status.name()));
    }

    @Override
    public Optional<MessageMedia> find(UUID companyId, UUID messageId) {
        return Optional.ofNullable(findByMessages(companyId, List.of(messageId)).get(messageId));
    }

    @Override
    public Map<UUID, MessageMedia> findByMessages(UUID companyId, Collection<UUID> messageIds) {
        Map<UUID, MessageMedia> found = new HashMap<>();
        if (messageIds.isEmpty()) {
            return found;
        }
        jdbc.query("""
                SELECT message_id, file_name, mime_type, size_bytes,
                       CASE WHEN status = 'STORED' AND storage_object_id IS NULL THEN 'UNAVAILABLE'
                            ELSE status END AS status
                  FROM omnichannel_message_media
                 WHERE company_id = :companyId AND message_id IN (:ids)
                """, new MapSqlParameterSource("companyId", companyId).addValue("ids", messageIds),
                (ResultSet rs) -> {
                    found.put(rs.getObject("message_id", UUID.class), media(rs));
                });
        return found;
    }

    @Override
    public Optional<MediaFile> load(UUID companyId, UUID conversationId, UUID messageId) {
        return jdbc.query("""
                SELECT s.data, m.mime_type, m.file_name, m.caption
                  FROM omnichannel_message_media m
                  JOIN omnichannel_messages msg ON msg.id = m.message_id AND msg.company_id = m.company_id
                  JOIN storage_objects s ON s.id = m.storage_object_id AND s.company_id = m.company_id
                 WHERE m.company_id = :companyId AND m.message_id = :messageId
                   AND msg.conversation_id = :conversationId
                """, keys(companyId, messageId).addValue("conversationId", conversationId),
                (rs, n) -> new MediaFile(rs.getBytes("data"), rs.getString("mime_type"),
                        rs.getString("file_name"), rs.getString("caption"))).stream().findFirst();
    }

    @Override
    public boolean existsOutboundAfter(UUID companyId, UUID conversationId, LocalDateTime after) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM omnichannel_message_media m
                                 JOIN omnichannel_messages msg ON msg.id = m.message_id
                                WHERE m.company_id = :companyId AND msg.conversation_id = :conversationId
                                  AND msg.direction = 'OUTBOUND'
                                  AND (msg.status = 'PENDING' OR msg.updated_at > :after))
                """, new MapSqlParameterSource("companyId", companyId).addValue("conversationId", conversationId)
                .addValue("after", Timestamp.valueOf(after)), Boolean.class));
    }

    private static MessageMedia media(ResultSet rs) throws SQLException {
        long size = rs.getLong("size_bytes");
        Long sizeBytes = rs.wasNull() ? null : size;
        return new MessageMedia(rs.getString("file_name"), rs.getString("mime_type"), sizeBytes,
                MediaStatus.valueOf(rs.getString("status")));
    }

    private static MapSqlParameterSource keys(UUID companyId, UUID messageId) {
        return new MapSqlParameterSource("companyId", companyId).addValue("messageId", messageId);
    }

    private static String cut(String value, int max) {
        return value != null && value.length() > max ? value.substring(0, max) : value;
    }
}
