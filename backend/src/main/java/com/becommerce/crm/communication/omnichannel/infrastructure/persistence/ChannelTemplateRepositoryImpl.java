package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.becommerce.crm.communication.omnichannel.application.dto.ApprovedTemplate;
import com.becommerce.crm.communication.omnichannel.application.dto.TemplateSyncStatus;
import com.becommerce.crm.communication.omnichannel.application.port.output.ChannelTemplateRepository;
import com.becommerce.crm.communication.omnichannel.application.port.output.TemplateCatalog;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateMessage;
import com.becommerce.crm.communication.omnichannel.application.port.output.WhatsAppProvider.TemplateParameter;
import com.becommerce.crm.communication.omnichannel.domain.TemplateText;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ChannelTemplateRepositoryImpl implements ChannelTemplateRepository {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int ERROR_MAX = 300;

    private final NamedParameterJdbcTemplate jdbc;

    public ChannelTemplateRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<ApprovedTemplate> findApproved(UUID companyId, UUID channelId) {
        return jdbc.query("""
                SELECT id, name, language, category, body FROM message_templates
                 WHERE company_id = :companyId AND channel_id = :channelId
                   AND status = 'ACTIVE' AND meta_status = 'APPROVED' AND sendable
                 ORDER BY name, language
                """, keys(companyId, channelId), (rs, n) -> new ApprovedTemplate(rs.getObject("id", UUID.class),
                rs.getString("name"), rs.getString("language"), rs.getString("category"), rs.getString("body"),
                TemplateText.variables(rs.getString("body"))));
    }

    @Override
    @Transactional
    public void replace(UUID companyId, UUID channelId, List<TemplateCatalog.RemoteTemplate> templates,
                        LocalDateTime now) {
        MapSqlParameterSource base = keys(companyId, channelId).addValue("now", Timestamp.valueOf(now));
        jdbc.update("""
                UPDATE message_templates SET status = 'ARCHIVED', updated_at = :now
                 WHERE company_id = :companyId AND channel_id = :channelId
                """, base);
        for (TemplateCatalog.RemoteTemplate t : templates) {
            jdbc.update("""
                    INSERT INTO message_templates AS m (id, company_id, channel_id, channel_type, name, language,
                        category, meta_status, sendable, body, variables, status, external_template_id,
                        created_at, updated_at)
                    VALUES (gen_random_uuid(), :companyId, :channelId, 'WHATSAPP', :name, :language,
                        :category, :metaStatus, :sendable, :body, '[]', 'ACTIVE', :name, :now, :now)
                    ON CONFLICT (channel_id, name, language) WHERE channel_id IS NOT NULL DO UPDATE
                       SET category = EXCLUDED.category, meta_status = EXCLUDED.meta_status,
                           sendable = EXCLUDED.sendable, body = EXCLUDED.body, status = 'ACTIVE',
                           updated_at = EXCLUDED.updated_at
                    """, keys(companyId, channelId).addValue("now", Timestamp.valueOf(now))
                    .addValue("name", t.name()).addValue("language", t.language())
                    .addValue("category", t.category()).addValue("metaStatus", t.status())
                    .addValue("sendable", t.sendable()).addValue("body", t.body()));
        }
    }

    @Override
    public void requestSync(UUID companyId, UUID channelId, LocalDateTime now) {
        jdbc.update("""
                INSERT INTO omnichannel_template_syncs (channel_id, company_id, state, requested_at)
                VALUES (:channelId, :companyId, 'REQUESTED', :now)
                ON CONFLICT (channel_id) DO UPDATE SET state = 'REQUESTED', requested_at = :now, error = NULL
                """, keys(companyId, channelId).addValue("now", Timestamp.valueOf(now)));
    }

    @Override
    public void finishSync(UUID companyId, UUID channelId, String error, LocalDateTime now) {
        jdbc.update("""
                UPDATE omnichannel_template_syncs
                   SET state = :state, finished_at = :now, error = :error
                 WHERE company_id = :companyId AND channel_id = :channelId
                """, keys(companyId, channelId).addValue("now", Timestamp.valueOf(now))
                .addValue("state", error == null ? "DONE" : "FAILED")
                .addValue("error", error != null && error.length() > ERROR_MAX ? error.substring(0, ERROR_MAX) : error));
    }

    @Override
    public TemplateSyncStatus syncStatus(UUID companyId, UUID channelId) {
        return jdbc.query("""
                SELECT state, finished_at, error FROM omnichannel_template_syncs
                 WHERE company_id = :companyId AND channel_id = :channelId
                """, keys(companyId, channelId), (rs, n) -> {
                    Timestamp finished = rs.getTimestamp("finished_at");
                    return new TemplateSyncStatus(rs.getString("state"),
                            finished == null ? null : finished.toLocalDateTime(), rs.getString("error"));
                }).stream().findFirst().orElse(TemplateSyncStatus.NEVER);
    }

    @Override
    public void attach(UUID companyId, UUID messageId, TemplateMessage template) {
        jdbc.update("""
                INSERT INTO omnichannel_message_templates (message_id, company_id, name, language, parameters)
                VALUES (:messageId, :companyId, :name, :language, :parameters)
                """, new MapSqlParameterSource("companyId", companyId).addValue("messageId", messageId)
                .addValue("name", template.name()).addValue("language", template.language())
                .addValue("parameters", write(template.parameters())));
    }

    @Override
    public Optional<TemplateMessage> findByMessage(UUID companyId, UUID messageId) {
        return jdbc.query("""
                SELECT name, language, parameters FROM omnichannel_message_templates
                 WHERE company_id = :companyId AND message_id = :messageId
                """, new MapSqlParameterSource("companyId", companyId).addValue("messageId", messageId),
                (rs, n) -> new TemplateMessage(rs.getString("name"), rs.getString("language"),
                        read(rs.getString("parameters")))).stream().findFirst();
    }

    private static String write(List<TemplateParameter> parameters) {
        try {
            return JSON.writeValueAsString(parameters);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static List<TemplateParameter> read(String json) {
        try {
            return JSON.readValue(json, new TypeReference<>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static MapSqlParameterSource keys(UUID companyId, UUID channelId) {
        return new MapSqlParameterSource("companyId", companyId).addValue("channelId", channelId);
    }
}
