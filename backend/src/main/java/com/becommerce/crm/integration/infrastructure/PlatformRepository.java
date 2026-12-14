package com.becommerce.crm.integration.infrastructure;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Fase 3 de Conexões: avisos de saída, chaves de API e servidor MCP (V207). */
@Repository
public class PlatformRepository {

    public record OutboundRow(UUID id, UUID companyId, String url, List<UUID> channelIds, String description,
                              Map<String, String> filters, List<String> events, String encryptedSecret,
                              boolean active, LocalDateTime createdAt) {
    }

    public record ApiKeyRow(UUID id, String name, String keyPrefix, List<String> scopes, UUID createdBy,
                            LocalDateTime lastUsedAt, LocalDateTime revokedAt, LocalDateTime createdAt) {
    }

    public record ResolvedKey(UUID keyId, UUID companyId, UUID createdBy, List<String> scopes) {
    }

    public record McpSettings(boolean enabled, List<String> enabledTools) {
    }

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public PlatformRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    // ---- Avisos de saída ----

    private static final String OUTBOUND_COLUMNS = """
            id, company_id, url, channel_ids, description, filters::text AS filters, events,
            signing_secret_encrypted, active, created_at
            """;

    public List<OutboundRow> listOutbound(UUID companyId) {
        return jdbc.query("SELECT " + OUTBOUND_COLUMNS + " FROM integration_outbound_webhooks "
                + "WHERE company_id = :c ORDER BY created_at", new MapSqlParameterSource("c", companyId), this::outbound);
    }

    public List<OutboundRow> activeOutboundFor(UUID companyId, String eventType) {
        return jdbc.query("SELECT " + OUTBOUND_COLUMNS + " FROM integration_outbound_webhooks "
                        + "WHERE company_id = :c AND active AND :t = ANY(events)",
                new MapSqlParameterSource("c", companyId).addValue("t", eventType), this::outbound);
    }

    public Optional<OutboundRow> findOutbound(UUID companyId, UUID id) {
        return jdbc.query("SELECT " + OUTBOUND_COLUMNS + " FROM integration_outbound_webhooks "
                        + "WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id), this::outbound).stream().findFirst();
    }

    public long countOutbound(UUID companyId) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM integration_outbound_webhooks WHERE company_id = :c",
                new MapSqlParameterSource("c", companyId), Long.class);
        return n == null ? 0 : n;
    }

    public void insertOutbound(OutboundRow row, UUID userId) {
        jdbc.update("""
                INSERT INTO integration_outbound_webhooks (id, company_id, url, channel_ids, description, filters,
                       events, signing_secret_encrypted, active, created_by)
                VALUES (:id, :c, :url, CAST(:channels AS uuid[]), :description, CAST(:filters AS jsonb),
                        CAST(:events AS text[]), :secret, :active, :userId)
                """, params(row).addValue("userId", userId).addValue("secret", row.encryptedSecret()));
    }

    public boolean updateOutbound(OutboundRow row) {
        return jdbc.update("""
                UPDATE integration_outbound_webhooks
                   SET url = :url, channel_ids = CAST(:channels AS uuid[]), description = :description,
                       filters = CAST(:filters AS jsonb), events = CAST(:events AS text[]), active = :active,
                       updated_at = now()
                 WHERE company_id = :c AND id = :id
                """, params(row)) > 0;
    }

    public boolean rotateOutboundSecret(UUID companyId, UUID id, String encryptedSecret) {
        return jdbc.update("""
                UPDATE integration_outbound_webhooks SET signing_secret_encrypted = :s, updated_at = now()
                 WHERE company_id = :c AND id = :id
                """, new MapSqlParameterSource("c", companyId).addValue("id", id).addValue("s", encryptedSecret)) > 0;
    }

    public boolean deleteOutbound(UUID companyId, UUID id) {
        return jdbc.update("DELETE FROM integration_outbound_webhooks WHERE company_id = :c AND id = :id",
                new MapSqlParameterSource("c", companyId).addValue("id", id)) > 0;
    }

    private MapSqlParameterSource params(OutboundRow row) {
        return new MapSqlParameterSource("id", row.id()).addValue("c", row.companyId()).addValue("url", row.url())
                .addValue("channels", pgArray(row.channelIds()))
                .addValue("description", row.description())
                .addValue("filters", write(row.filters() == null ? Map.of() : row.filters()))
                .addValue("events", pgArray(row.events()))
                .addValue("active", row.active());
    }

    private OutboundRow outbound(ResultSet rs, int i) throws SQLException {
        return new OutboundRow(rs.getObject("id", UUID.class), rs.getObject("company_id", UUID.class),
                rs.getString("url"), uuids(rs.getArray("channel_ids")), rs.getString("description"),
                readFilters(rs.getString("filters")), strings(rs.getArray("events")),
                rs.getString("signing_secret_encrypted"), rs.getBoolean("active"), time(rs, "created_at"));
    }

    // ---- Chaves de API ----

    public List<ApiKeyRow> listKeys(UUID companyId) {
        return jdbc.query("""
                SELECT id, name, key_prefix, scopes, created_by, last_used_at, revoked_at, created_at
                  FROM company_api_keys WHERE company_id = :c ORDER BY created_at DESC
                """, new MapSqlParameterSource("c", companyId), (rs, i) -> new ApiKeyRow(
                rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("key_prefix"),
                strings(rs.getArray("scopes")), rs.getObject("created_by", UUID.class), time(rs, "last_used_at"),
                time(rs, "revoked_at"), time(rs, "created_at")));
    }

    public long countActiveKeys(UUID companyId) {
        Long n = jdbc.queryForObject(
                "SELECT count(*) FROM company_api_keys WHERE company_id = :c AND revoked_at IS NULL",
                new MapSqlParameterSource("c", companyId), Long.class);
        return n == null ? 0 : n;
    }

    public void insertKey(UUID companyId, UUID id, String name, String prefix, String hash, List<String> scopes,
                          UUID createdBy) {
        jdbc.update("""
                INSERT INTO company_api_keys (id, company_id, name, key_prefix, key_hash, scopes, created_by)
                VALUES (:id, :c, :name, :prefix, :hash, CAST(:scopes AS text[]), :by)
                """, new MapSqlParameterSource("id", id).addValue("c", companyId).addValue("name", name)
                .addValue("prefix", prefix).addValue("hash", hash).addValue("scopes", pgArray(scopes))
                .addValue("by", createdBy));
    }

    public boolean revokeKey(UUID companyId, UUID id) {
        return jdbc.update("""
                UPDATE company_api_keys SET revoked_at = now()
                 WHERE company_id = :c AND id = :id AND revoked_at IS NULL
                """, new MapSqlParameterSource("c", companyId).addValue("id", id)) > 0;
    }

    /** Sem sessão: função SECURITY DEFINER da V207. */
    public Optional<ResolvedKey> resolveKey(String keyHash) {
        return jdbc.query("SELECT key_id, company_id, created_by, scopes FROM app.resolve_api_key_company(:h)",
                new MapSqlParameterSource("h", keyHash), (rs, i) -> new ResolvedKey(
                        rs.getObject("key_id", UUID.class), rs.getObject("company_id", UUID.class),
                        rs.getObject("created_by", UUID.class), strings(rs.getArray("scopes"))))
                .stream().findFirst();
    }

    /** No máximo uma gravação por minuto por chave. */
    public void touchKey(UUID companyId, UUID id) {
        jdbc.update("""
                UPDATE company_api_keys SET last_used_at = now()
                 WHERE company_id = :c AND id = :id
                   AND (last_used_at IS NULL OR last_used_at < now() - interval '1 minute')
                """, new MapSqlParameterSource("c", companyId).addValue("id", id));
    }

    // ---- MCP ----

    public McpSettings mcp(UUID companyId) {
        return jdbc.query("SELECT enabled, enabled_tools FROM company_mcp_settings WHERE company_id = :c",
                new MapSqlParameterSource("c", companyId),
                (rs, i) -> new McpSettings(rs.getBoolean("enabled"), strings(rs.getArray("enabled_tools"))))
                .stream().findFirst().orElse(new McpSettings(false, List.of()));
    }

    public void saveMcp(UUID companyId, boolean enabled, List<String> tools) {
        jdbc.update("""
                INSERT INTO company_mcp_settings (company_id, enabled, enabled_tools, updated_at)
                VALUES (:c, :e, CAST(:t AS text[]), now())
                ON CONFLICT (company_id) DO UPDATE SET enabled = EXCLUDED.enabled,
                       enabled_tools = EXCLUDED.enabled_tools, updated_at = now()
                """, new MapSqlParameterSource("c", companyId).addValue("e", enabled).addValue("t", pgArray(tools)));
    }

    // ---- Apoio ----

    /** Literal de array do Postgres: {"a","b"} (valores entre aspas, sem aspas internas). */
    static String pgArray(Collection<?> values) {
        if (values == null || values.isEmpty()) {
            return "{}";
        }
        return values.stream().map(v -> "\"" + String.valueOf(v).replace("\\", "").replace("\"", "") + "\"")
                .collect(Collectors.joining(",", "{", "}"));
    }

    private static List<UUID> uuids(Array array) throws SQLException {
        if (array == null) {
            return List.of();
        }
        List<UUID> out = new ArrayList<>();
        for (Object o : (Object[]) array.getArray()) {
            out.add(o instanceof UUID u ? u : UUID.fromString(String.valueOf(o)));
        }
        return out;
    }

    private static List<String> strings(Array array) throws SQLException {
        if (array == null) {
            return List.of();
        }
        return Arrays.stream((Object[]) array.getArray()).map(String::valueOf).toList();
    }

    private Map<String, String> readFilters(String raw) {
        try {
            return raw == null ? Map.of() : json.readValue(raw, new TypeReference<Map<String, String>>() { });
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String write(Object value) {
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
