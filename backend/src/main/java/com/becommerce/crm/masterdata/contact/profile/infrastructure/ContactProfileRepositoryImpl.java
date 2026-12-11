package com.becommerce.crm.masterdata.contact.profile.infrastructure;

import com.becommerce.crm.masterdata.contact.profile.application.dto.ConsentEventResponse;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactProfileRequest;
import com.becommerce.crm.masterdata.contact.profile.application.dto.ContactTagResponse;
import com.becommerce.crm.masterdata.contact.profile.application.port.out.ContactProfileRepository;
import com.becommerce.crm.masterdata.contact.profile.domain.MessagingConsent;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ContactProfileRepositoryImpl implements ContactProfileRepository {

    private static final RowMapper<ContactTagResponse> TAG = (rs, n) -> new ContactTagResponse(
            rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("color"));

    private final NamedParameterJdbcTemplate jdbc;

    public ContactProfileRepositoryImpl(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Profile> find(UUID companyId, UUID contactId) {
        return jdbc.query("""
                SELECT p.messaging_consent, p.default_queue_id, q.name AS queue_name, p.default_assignee_id,
                       COALESCE(NULLIF(TRIM(CONCAT_WS(' ', u.first_name, u.last_name)), ''), u.email)
                           AS assignee_name, p.preferred_phone, p.company_name, p.job_title
                  FROM contact_profiles p
                  LEFT JOIN omnichannel_queues q ON q.id = p.default_queue_id
                  LEFT JOIN users u ON u.id = p.default_assignee_id
                 WHERE p.company_id = :companyId AND p.contact_id = :contactId
                """, params(companyId, contactId), (rs, n) -> new Profile(
                MessagingConsent.valueOf(rs.getString("messaging_consent")),
                rs.getObject("default_queue_id", UUID.class), rs.getString("queue_name"),
                rs.getObject("default_assignee_id", UUID.class), rs.getString("assignee_name"),
                rs.getString("preferred_phone"), rs.getString("company_name"), rs.getString("job_title")))
                .stream().findFirst();
    }

    @Override
    public void save(UUID companyId, UUID contactId, ContactProfileRequest profile) {
        jdbc.update("""
                INSERT INTO contact_profiles (contact_id, company_id, messaging_consent, default_queue_id,
                                              default_assignee_id, preferred_phone, company_name, job_title)
                VALUES (:contactId, :companyId, :consent, :queueId, :assigneeId, :phone, :companyName, :jobTitle)
                ON CONFLICT (contact_id) DO UPDATE
                   SET messaging_consent = EXCLUDED.messaging_consent,
                       default_queue_id = EXCLUDED.default_queue_id,
                       default_assignee_id = EXCLUDED.default_assignee_id,
                       preferred_phone = EXCLUDED.preferred_phone,
                       company_name = EXCLUDED.company_name,
                       job_title = EXCLUDED.job_title,
                       updated_at = CURRENT_TIMESTAMP
                """, params(companyId, contactId)
                .addValue("consent", profile.consent().name())
                .addValue("queueId", profile.defaultQueueId(), Types.OTHER)
                .addValue("assigneeId", profile.defaultAssigneeId(), Types.OTHER)
                .addValue("phone", profile.preferredPhone(), Types.VARCHAR)
                .addValue("companyName", blankToNull(profile.companyName()), Types.VARCHAR)
                .addValue("jobTitle", blankToNull(profile.jobTitle()), Types.VARCHAR));
    }

    @Override
    public void appendConsent(UUID companyId, UUID contactId, MessagingConsent consent, UUID actorId,
                              String actorName) {
        jdbc.update("""
                INSERT INTO contact_consent_events (company_id, contact_id, consent, actor_id, actor_name)
                VALUES (:companyId, :contactId, :consent, :actorId, LEFT(:actorName, 160))
                """, params(companyId, contactId).addValue("consent", consent.name())
                .addValue("actorId", actorId, Types.OTHER).addValue("actorName", actorName, Types.VARCHAR));
    }

    @Override
    public List<ConsentEventResponse> consentHistory(UUID companyId, UUID contactId, int limit) {
        return jdbc.query("""
                SELECT consent, actor_name, created_at FROM contact_consent_events
                 WHERE company_id = :companyId AND contact_id = :contactId
                 ORDER BY created_at DESC LIMIT :limit
                """, params(companyId, contactId).addValue("limit", limit),
                (rs, n) -> new ConsentEventResponse(MessagingConsent.valueOf(rs.getString("consent")),
                        rs.getString("actor_name"), rs.getTimestamp("created_at").toLocalDateTime()));
    }

    @Override
    public List<String> phones(UUID companyId, UUID contactId) {
        return jdbc.queryForList("""
                SELECT phone FROM (
                    SELECT phone, 1 AS position FROM contacts WHERE company_id = :companyId AND id = :contactId
                    UNION ALL
                    SELECT mobile, 2 FROM contacts WHERE company_id = :companyId AND id = :contactId
                    UNION ALL
                    SELECT c.external_phone, 3 FROM omnichannel_conversations c
                      JOIN omnichannel_channels ch ON ch.id = c.channel_id
                     WHERE c.company_id = :companyId AND c.contact_id = :contactId
                       AND NOT c.is_group AND ch.type = 'WHATSAPP'
                ) known
                 WHERE phone IS NOT NULL AND TRIM(phone) <> '' AND LENGTH(phone) <= 30
                 GROUP BY phone ORDER BY MIN(position), phone
                """, params(companyId, contactId), String.class);
    }

    @Override
    public Stats stats(UUID companyId, UUID contactId) {
        return jdbc.queryForObject("""
                SELECT (SELECT c.id FROM omnichannel_conversations c
                         WHERE c.company_id = :companyId AND c.contact_id = :contactId AND NOT c.is_group
                         ORDER BY c.last_message_at DESC NULLS LAST LIMIT 1) AS conversation_id,
                       (SELECT COALESCE(SUM(o.value), 0) FROM opportunities o
                         WHERE o.company_id = :companyId AND o.contact_id = :contactId
                           AND o.status = 'WON') AS won_value,
                       COUNT(t.id) AS tickets, COUNT(t.closed_at) AS closed_tickets
                  FROM omnichannel_tickets t
                  JOIN omnichannel_conversations tc ON tc.id = t.conversation_id
                 WHERE t.company_id = :companyId AND tc.contact_id = :contactId
                """, params(companyId, contactId), (rs, n) -> new Stats(
                rs.getObject("conversation_id", UUID.class), rs.getLong("tickets"), rs.getLong("closed_tickets"),
                rs.getBigDecimal("won_value")));
    }

    @Override
    public boolean queueExists(UUID companyId, UUID queueId) {
        return exists("SELECT 1 FROM omnichannel_queues WHERE company_id = :companyId AND id = :id",
                companyId, queueId);
    }

    @Override
    public boolean isActiveMember(UUID companyId, UUID userId) {
        return exists("""
                SELECT 1 FROM memberships m JOIN users u ON u.id = m.user_id
                 WHERE m.company_id = :companyId AND m.user_id = :id AND m.status = 'ACTIVE'
                   AND u.status = 'ACTIVE' AND u.deleted_at IS NULL
                """, companyId, userId);
    }

    private boolean exists(String sql, UUID companyId, UUID id) {
        return !jdbc.queryForList(sql, new MapSqlParameterSource("companyId", companyId).addValue("id", id))
                .isEmpty();
    }

    /**
     * O número é comparado por DDD e 8 últimos dígitos: o mesmo telefone aparece com e sem 55,
     * com e sem o nono dígito.
     */
    @Override
    public boolean denies(UUID companyId, UUID contactId, String phone) {
        String national = phone == null ? "" : phone.replaceAll("\\D", "").replaceFirst("^55(?=\\d{10,11}$)", "");
        boolean comparable = national.length() >= 10;
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM contact_profiles p
                      JOIN contacts c ON c.id = p.contact_id AND c.deleted_at IS NULL
                     CROSS JOIN LATERAL (VALUES (c.phone), (c.mobile), (p.preferred_phone)) AS known (phone)
                     CROSS JOIN LATERAL (SELECT regexp_replace(regexp_replace(known.phone, '\\D', '', 'g'),
                                                '^55(?=\\d{10,11}$)', '') AS digits) n
                     WHERE p.company_id = :companyId AND p.messaging_consent = 'DENIED'
                       AND (p.contact_id = :contactId
                            OR (LENGTH(n.digits) >= 10 AND LEFT(n.digits, 2) = :areaCode
                                AND RIGHT(n.digits, 8) = :ending)))
                """, new MapSqlParameterSource("companyId", companyId)
                .addValue("contactId", contactId, Types.OTHER)
                .addValue("areaCode", comparable ? national.substring(0, 2) : null, Types.VARCHAR)
                .addValue("ending", comparable ? national.substring(national.length() - 8) : null, Types.VARCHAR),
                Boolean.class));
    }

    @Override
    public List<ContactTagResponse> tagsInUse(UUID companyId) {
        return jdbc.query("""
                SELECT t.id, t.name, t.color FROM tags t
                 WHERE t.company_id = :companyId
                   AND EXISTS (SELECT 1 FROM contact_tags ct WHERE ct.tag_id = t.id)
                 ORDER BY LOWER(t.name)
                """, new MapSqlParameterSource("companyId", companyId), TAG);
    }

    @Override
    public List<ContactTagResponse> tags(UUID companyId, UUID contactId) {
        return jdbc.query("""
                SELECT t.id, t.name, t.color FROM contact_tags ct JOIN tags t ON t.id = ct.tag_id
                 WHERE t.company_id = :companyId AND ct.contact_id = :contactId
                 ORDER BY LOWER(t.name)
                """, params(companyId, contactId), TAG);
    }

    @Override
    public void replaceTags(UUID companyId, UUID contactId, List<String> names) {
        MapSqlParameterSource params = params(companyId, contactId);
        jdbc.update("""
                DELETE FROM contact_tags ct USING tags t
                 WHERE t.id = ct.tag_id AND t.company_id = :companyId AND ct.contact_id = :contactId
                """, params);
        for (String name : names) {
            params.addValue("name", name);
            jdbc.update("""
                    INSERT INTO tags (company_id, name)
                    SELECT :companyId, :name
                     WHERE NOT EXISTS (SELECT 1 FROM tags
                                        WHERE company_id = :companyId AND LOWER(name) = LOWER(:name))
                    """, params);
            jdbc.update("""
                    INSERT INTO contact_tags (contact_id, tag_id)
                    SELECT :contactId, id FROM tags
                     WHERE company_id = :companyId AND LOWER(name) = LOWER(:name)
                     ORDER BY created_at, id LIMIT 1
                    ON CONFLICT DO NOTHING
                    """, params);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static MapSqlParameterSource params(UUID companyId, UUID contactId) {
        return new MapSqlParameterSource("companyId", companyId).addValue("contactId", contactId);
    }
}
