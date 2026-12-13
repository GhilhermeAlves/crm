package com.becommerce.crm.integration.infrastructure;

import com.becommerce.crm.integration.application.IntegrationDtos.ExecutionLog;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Tabelas de Integrações (V206), sempre sob RLS pela empresa do TenantContext. */
@Repository
public class IntegrationRepository {

    public record InboundRow(UUID id, UUID companyId, String name, String tokenPrefix, String status,
                             String samplePayload, LocalDateTime sampleReceivedAt, String fieldMapping,
                             UUID flowId, LocalDateTime createdAt) {
    }

    public record ConnectionRow(UUID id, UUID companyId, String name, String method, String url,
                                String queryParams, String encryptedAuth, String encryptedHeaders,
                                String bodyTemplate, boolean showInConversation,
                                LocalDateTime createdAt, LocalDateTime updatedAt) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public IntegrationRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    // ---- Receber dados ----

    private static final String INBOUND_COLUMNS = """
            id, company_id, name, token_prefix, status, sample_payload::text AS sample_payload,
            sample_received_at, field_mapping::text AS field_mapping, flow_id, created_at
            """;

    public List<InboundRow> listInbound(UUID companyId) {
        return jdbc.query("SELECT " + INBOUND_COLUMNS + " FROM integration_inbound_webhooks WHERE company_id = :c ORDER BY created_at DESC",
                new MapSqlParameterSource("c", companyId), this::inbound);
    }

    public Optional<InboundRow> findInbound(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + INBOUND_COLUMNS + " FROM integration_inbound_webhooks WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id), this::inbound).stream().findFirst();
    }

    public Optional<InboundRow> findInboundByHash(UUID companyId, String tokenHash) {
        return jdbc.query("SELECT " + INBOUND_COLUMNS + " FROM integration_inbound_webhooks WHERE company_id = :c AND token_hash = :h",
                new MapSqlParameterSource("c", companyId).addValue("h", tokenHash), this::inbound).stream().findFirst();
    }

    public void insertInbound(UUID companyId, UUID id, String name, String tokenHash, String tokenPrefix,
                              String status, String fieldMapping, UUID flowId, UUID createdBy) {
        jdbc.update("""
                INSERT INTO integration_inbound_webhooks (id, company_id, name, token_hash, token_prefix, status,
                    field_mapping, flow_id, created_by)
                VALUES (:id, :c, :name, :hash, :prefix, :status, CAST(:mapping AS jsonb), :flow, :by)
                """, new MapSqlParameterSource("id", id).addValue("c", companyId).addValue("name", name)
                .addValue("hash", tokenHash).addValue("prefix", tokenPrefix).addValue("status", status)
                .addValue("mapping", fieldMapping).addValue("flow", flowId).addValue("by", createdBy));
    }

    public boolean updateInbound(UUID companyId, UUID id, String name, String status, String fieldMapping, UUID flowId) {
        return jdbc.update("""
                UPDATE integration_inbound_webhooks SET name = :name, status = :status,
                    field_mapping = CAST(:mapping AS jsonb), flow_id = :flow, updated_at = CURRENT_TIMESTAMP
                 WHERE company_id = :c AND id = :id
                """, new MapSqlParameterSource("id", id).addValue("c", companyId).addValue("name", name)
                .addValue("status", status).addValue("mapping", fieldMapping).addValue("flow", flowId)) > 0;
    }

    public boolean rotateInboundToken(UUID companyId, UUID id, String tokenHash, String tokenPrefix) {
        return jdbc.update("""
                UPDATE integration_inbound_webhooks SET token_hash = :hash, token_prefix = :prefix,
                    updated_at = CURRENT_TIMESTAMP WHERE company_id = :c AND id = :id
                """, new MapSqlParameterSource("id", id).addValue("c", companyId)
                .addValue("hash", tokenHash).addValue("prefix", tokenPrefix)) > 0;
    }

    public void saveSample(UUID companyId, UUID id, String samplePayload) {
        jdbc.update("""
                UPDATE integration_inbound_webhooks SET sample_payload = CAST(:p AS jsonb),
                    sample_received_at = CURRENT_TIMESTAMP WHERE company_id = :c AND id = :id
                """, new MapSqlParameterSource("id", id).addValue("c", companyId).addValue("p", samplePayload));
    }

    public boolean deleteInbound(UUID companyId, UUID id) {
        return jdbc.update("DELETE FROM integration_inbound_webhooks WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("id", id).addValue("c", companyId)) > 0;
    }

    /** Sem sessão: acha a empresa do link pelo token (função SECURITY DEFINER da V206). */
    public Optional<UUID> resolveInboundCompany(String token) {
        return jdbc.query("SELECT app.resolve_inbound_webhook_company(:t)", new MapSqlParameterSource("t", token),
                (rs, i) -> rs.getObject(1, UUID.class)).stream().filter(java.util.Objects::nonNull).findFirst();
    }

    private InboundRow inbound(ResultSet rs, int i) throws SQLException {
        return new InboundRow(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class),
                rs.getString("name"), rs.getString("token_prefix"), rs.getString("status"),
                rs.getString("sample_payload"), time(rs, "sample_received_at"), rs.getString("field_mapping"),
                rs.getObject("flow_id", UUID.class), time(rs, "created_at"));
    }

    // ---- Conexões ----

    private static final String CONNECTION_COLUMNS = """
            id, company_id, name, method, url, query_params::text AS query_params, encrypted_auth,
            encrypted_headers, body_template, show_in_conversation, created_at, updated_at
            """;

    public List<ConnectionRow> listConnections(UUID companyId) {
        return jdbc.query("SELECT " + CONNECTION_COLUMNS + " FROM integration_external_connections WHERE company_id = :c ORDER BY name",
                new MapSqlParameterSource("c", companyId), this::connection);
    }

    public Optional<ConnectionRow> findConnection(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + CONNECTION_COLUMNS + " FROM integration_external_connections WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id), this::connection).stream().findFirst();
    }

    public void upsertConnection(ConnectionRow row, UUID userId) {
        jdbc.update("""
                INSERT INTO integration_external_connections (id, company_id, name, method, url, query_params,
                    encrypted_auth, encrypted_headers, body_template, show_in_conversation, created_by)
                VALUES (:id, :c, :name, :method, :url, CAST(:query AS jsonb), :auth, :headers, :body, :show, :by)
                ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, method = EXCLUDED.method, url = EXCLUDED.url,
                    query_params = EXCLUDED.query_params, encrypted_auth = EXCLUDED.encrypted_auth,
                    encrypted_headers = EXCLUDED.encrypted_headers, body_template = EXCLUDED.body_template,
                    show_in_conversation = EXCLUDED.show_in_conversation, updated_at = CURRENT_TIMESTAMP
                """, new MapSqlParameterSource("id", row.id()).addValue("c", row.companyId())
                .addValue("name", row.name()).addValue("method", row.method()).addValue("url", row.url())
                .addValue("query", row.queryParams()).addValue("auth", row.encryptedAuth())
                .addValue("headers", row.encryptedHeaders()).addValue("body", row.bodyTemplate())
                .addValue("show", row.showInConversation()).addValue("by", userId));
    }

    public boolean deleteConnection(UUID companyId, UUID id) {
        return jdbc.update("DELETE FROM integration_external_connections WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("id", id).addValue("c", companyId)) > 0;
    }

    private ConnectionRow connection(ResultSet rs, int i) throws SQLException {
        return new ConnectionRow(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class),
                rs.getString("name"), rs.getString("method"), rs.getString("url"), rs.getString("query_params"),
                rs.getString("encrypted_auth"), rs.getString("encrypted_headers"), rs.getString("body_template"),
                rs.getBoolean("show_in_conversation"), time(rs, "created_at"), time(rs, "updated_at"));
    }

    // ---- Histórico ----

    public void insertLog(UUID companyId, String direction, UUID sourceId, String sourceName, String target,
                          Integer httpStatus, boolean success, Integer durationMs, String error, String payload) {
        jdbc.update("""
                INSERT INTO integration_execution_logs (company_id, direction, source_id, source_name, target,
                    http_status, success, duration_ms, error, payload)
                VALUES (:c, :d, :sid, :sname, :target, :status, :ok, :ms, :error, CAST(:payload AS jsonb))
                """, new MapSqlParameterSource("c", companyId).addValue("d", direction).addValue("sid", sourceId)
                .addValue("sname", sourceName).addValue("target", target).addValue("status", httpStatus)
                .addValue("ok", success).addValue("ms", durationMs).addValue("error", error)
                .addValue("payload", payload));
    }

    public List<ExecutionLog> listLogs(UUID companyId, String direction, int limit, int offset) {
        return jdbc.query("""
                SELECT id, direction, source_id, source_name, target, http_status, success, duration_ms, error,
                       payload::text AS payload, created_at
                  FROM integration_execution_logs
                 WHERE company_id = :c AND (CAST(:d AS VARCHAR) IS NULL OR direction = :d)
                 ORDER BY created_at DESC LIMIT :limit OFFSET :offset
                """, new MapSqlParameterSource("c", companyId).addValue("d", direction)
                .addValue("limit", limit).addValue("offset", offset), (rs, i) -> new ExecutionLog(
                rs.getObject("id", UUID.class), rs.getString("direction"), rs.getObject("source_id", UUID.class),
                rs.getString("source_name"), rs.getString("target"), (Integer) rs.getObject("http_status"),
                rs.getBoolean("success"), (Integer) rs.getObject("duration_ms"), rs.getString("error"),
                readJson(rs.getString("payload")), time(rs, "created_at")));
    }

    /** Expurgo para todas as empresas (função SECURITY DEFINER da V206). */
    public int purgeLogs(int outboundDays, int inboundDays) {
        Integer deleted = jdbc.queryForObject("SELECT app.purge_integration_execution_logs(:o, :i)",
                new MapSqlParameterSource("o", outboundDays).addValue("i", inboundDays), Integer.class);
        return deleted == null ? 0 : deleted;
    }

    // ---- Contexto de conversa ----

    /** Nome, telefone e e-mail do contato para {@code {{contato.*}}}. */
    public Map<String, Object> contact(UUID companyId, UUID contactId) {
        if (contactId == null) {
            return Map.of();
        }
        return jdbc.query("""
                SELECT first_name, last_name, email, phone FROM contacts
                 WHERE company_id = :c AND id = :id AND deleted_at IS NULL
                """, new MapSqlParameterSource("c", companyId).addValue("id", contactId), (rs, i) -> {
            Map<String, Object> m = new java.util.HashMap<>();
            String first = rs.getString("first_name");
            String last = rs.getString("last_name");
            m.put("nome", last == null || last.isBlank() ? first : first + " " + last);
            m.put("primeiro_nome", first);
            m.put("email", rs.getString("email"));
            if (rs.getString("phone") != null) {
                m.put("telefone", rs.getString("phone"));
            }
            return m;
        }).stream().findFirst().orElse(Map.of());
    }

    /** Conversa mais recente com este telefone (qualquer canal da empresa). */
    public Optional<UUID> latestConversationByPhone(UUID companyId, List<String> phones) {
        if (phones.isEmpty()) {
            return Optional.empty();
        }
        return jdbc.query("""
                SELECT id FROM omnichannel_conversations
                 WHERE company_id = :c AND external_phone IN (:phones)
                 ORDER BY last_message_at DESC NULLS LAST LIMIT 1
                """, new MapSqlParameterSource("c", companyId).addValue("phones", phones),
                (rs, i) -> rs.getObject(1, UUID.class)).stream().findFirst();
    }

    public Optional<ConversationInfo> conversation(UUID companyId, UUID conversationId) {
        return jdbc.query("""
                SELECT c.contact_id, c.external_phone,
                       (SELECT m.body FROM omnichannel_messages m WHERE m.conversation_id = c.id
                         AND m.direction = 'INBOUND' ORDER BY m.created_at DESC LIMIT 1) AS last_inbound
                  FROM omnichannel_conversations c WHERE c.company_id = :c AND c.id = :id
                """, new MapSqlParameterSource("c", companyId).addValue("id", conversationId),
                (rs, i) -> new ConversationInfo(rs.getObject("contact_id", UUID.class),
                        rs.getString("external_phone"), rs.getString("last_inbound"))).stream().findFirst();
    }

    public record ConversationInfo(UUID contactId, String phone, String lastInbound) {
    }

    // ---- util ----

    public Map<String, Object> readMap(String raw) {
        Object value = readJson(raw);
        if (value instanceof Map<?, ?> map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> cast = (Map<String, Object>) map;
            return cast;
        }
        return Map.of();
    }

    public Object readJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return json.readValue(raw, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    public String writeJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }
}
