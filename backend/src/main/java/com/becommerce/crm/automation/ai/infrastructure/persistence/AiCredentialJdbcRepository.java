package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.port.output.AiCredentialRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** company_ai_credentials via JDBC; uma linha por empresa (upsert). */
@Repository
public class AiCredentialJdbcRepository implements AiCredentialRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public AiCredentialJdbcRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<StoredCredential> find(UUID companyId) {
        return jdbc.query("""
                SELECT api_key_encrypted, key_last4, validated_at, platform_key_allowed, updated_at
                  FROM company_ai_credentials WHERE company_id = :c
                """, new MapSqlParameterSource("c", companyId),
                (rs, i) -> new StoredCredential(
                        rs.getString("api_key_encrypted"),
                        rs.getString("key_last4"),
                        instant(rs.getTimestamp("validated_at")),
                        rs.getBoolean("platform_key_allowed"),
                        instant(rs.getTimestamp("updated_at"))))
                .stream().findFirst();
    }

    @Override
    public void saveKey(UUID companyId, String encryptedKey, String last4, UUID userId) {
        jdbc.update("""
                INSERT INTO company_ai_credentials (company_id, api_key_encrypted, key_last4, validated_at,
                                                    updated_by, updated_at)
                VALUES (:c, :k, :l, now(), :u, now())
                ON CONFLICT (company_id) DO UPDATE
                   SET api_key_encrypted = EXCLUDED.api_key_encrypted, key_last4 = EXCLUDED.key_last4,
                       validated_at = now(), updated_by = EXCLUDED.updated_by, updated_at = now()
                """, params(companyId, userId).addValue("k", encryptedKey).addValue("l", last4));
    }

    @Override
    public void removeKey(UUID companyId, UUID userId) {
        jdbc.update("""
                UPDATE company_ai_credentials
                   SET api_key_encrypted = NULL, key_last4 = NULL, validated_at = NULL,
                       updated_by = :u, updated_at = now()
                 WHERE company_id = :c
                """, params(companyId, userId));
    }

    @Override
    public void setPlatformKeyAllowed(UUID companyId, boolean allowed, UUID userId) {
        jdbc.update("""
                INSERT INTO company_ai_credentials (company_id, platform_key_allowed, updated_by, updated_at)
                VALUES (:c, :a, :u, now())
                ON CONFLICT (company_id) DO UPDATE
                   SET platform_key_allowed = EXCLUDED.platform_key_allowed,
                       updated_by = EXCLUDED.updated_by, updated_at = now()
                """, params(companyId, userId).addValue("a", allowed));
    }

    private static MapSqlParameterSource params(UUID companyId, UUID userId) {
        return new MapSqlParameterSource("c", companyId).addValue("u", userId);
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
