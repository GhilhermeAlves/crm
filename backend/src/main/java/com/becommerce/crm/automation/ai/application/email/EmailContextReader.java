package com.becommerce.crm.automation.ai.application.email;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Lê contato, negócio, últimas mensagens do WhatsApp e catálogo para o e-mail. Tenant já setado. */
@Component
public class EmailContextReader {

    static final int MESSAGES = 10;
    static final int CATALOG = 20;

    private static final String COMPANY_NAME =
            "SELECT COALESCE(NULLIF(trading_name, ''), legal_name) FROM companies WHERE id = :c";

    private final NamedParameterJdbcTemplate jdbc;

    public EmailContextReader(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public EmailContext read(UUID companyId, UUID contactId, UUID opportunityId) {
        MapSqlParameterSource p = new MapSqlParameterSource().addValue("c", companyId).addValue("id", contactId)
                .addValue("opp", opportunityId);
        List<String[]> person = jdbc.query("""
                SELECT c.first_name, TRIM(CONCAT_WS(' ', c.first_name, c.last_name)) AS full_name, c.email
                  FROM contacts c WHERE c.company_id = :c AND c.id = :id AND c.deleted_at IS NULL""", p,
                (rs, n) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)});
        if (person.isEmpty()) {
            throw new EmailDraftException("Contato não encontrado.");
        }
        String company = jdbc.query(COMPANY_NAME, p, (rs, n) -> rs.getString(1)).stream().findFirst().orElse(null);
        String opportunity = jdbc.query("""
                SELECT o.title || ' · ' || s.name || COALESCE(' · R$ ' || to_char(o.value, 'FM999G999G990D00'), '')
                  FROM opportunities o JOIN stages s ON s.id = o.stage_id
                 WHERE o.company_id = :c
                   AND (o.id = CAST(:opp AS uuid) OR (CAST(:opp AS uuid) IS NULL AND o.contact_id = :id AND o.status = 'OPEN'))
                 ORDER BY o.updated_at DESC LIMIT 1""", p, (rs, n) -> rs.getString(1))
                .stream().findFirst().orElse(null);
        List<String> messages = new ArrayList<>(jdbc.query("""
                SELECT CASE WHEN m.direction = 'INBOUND' THEN 'cliente: ' ELSE 'empresa: ' END || m.body
                  FROM omnichannel_messages m
                  JOIN omnichannel_conversations cv ON cv.id = m.conversation_id
                 WHERE cv.company_id = :c AND cv.contact_id = :id AND m.body IS NOT NULL AND m.body <> ''
                 ORDER BY m.created_at DESC LIMIT %d""".formatted(MESSAGES), p, (rs, n) -> rs.getString(1)));
        Collections.reverse(messages);
        List<String> catalog = jdbc.query("""
                SELECT name || COALESCE(' · R$ ' || to_char(price, 'FM999G999G990D00'), '')
                       || COALESCE(' · ' || LEFT(description, 120), '')
                  FROM catalog_items WHERE company_id = :c AND active ORDER BY name LIMIT %d""".formatted(CATALOG),
                p, (rs, n) -> rs.getString(1));
        String[] r = person.get(0);
        return new EmailContext(r[0], r[1], r[2], company, opportunity, messages, catalog, null);
    }

    /** Amostra sem cliente real: mostra o tom e o formato. */
    public EmailContext sample(UUID companyId) {
        String company = jdbc.query(COMPANY_NAME, new MapSqlParameterSource("c", companyId),
                (rs, n) -> rs.getString(1)).stream().findFirst().orElse(null);
        return new EmailContext("Maria", "Maria (exemplo)", "maria@exemplo.com", company,
                "Pedido de exemplo · Orçamento enviado", List.of("cliente: queria saber o valor"), List.of(), null);
    }
}
