package com.becommerce.crm.shared;

import com.becommerce.crm.automation.workflow.application.service.WorkflowTemplateSeeder;
import com.becommerce.crm.masterdata.company.application.service.SegmentStarterSeeder;
import com.becommerce.crm.sales.scheduling.application.service.SchedulingTemplateSeeder;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Separação dos dados por especialidade (V210) e especialidade fixa (V217), com todas as migrations reais.
 * A empresa nunca troca de especialidade (só a da plataforma, segment_locked = false); os dados antigos
 * de outra especialidade (anteriores à regra) são simulados gravando a coluna segment da linha.
 */
class SegmentIsolationIT {

    /** Tabelas da empresa inteira. Tabela nova: ou entra aqui, ou usa app.apply_segment_isolation. */
    private static final List<String> SHARED = List.of(
            "users", "user_roles", "user_permissions", "roles", "memberships", "invitations",
            "company_invitations", "company_settings", "company_mail_settings", "company_api_keys",
            "company_mcp_settings", "company_ai_credentials", "company_holidays",
            "company_person_field_settings", "card_fee_rates", "agenda_settings",
            "user_scheduling_settings", "availability_rules", "availability_overrides",
            "birthday_message_settings", "report_suggestions", "trichology_settings",
            "trichology_capture_protocols", "trichology_finding_catalog", "trichology_markers",
            "subscriptions", "billing_accounts", "billing_invoices", "patient_billing_companies",
            "omnichannel_channels", "omnichannel_template_syncs", "message_templates",
            "omnichannel_ignored_contacts", "telegram_bot_config", "telegram_link", "telegram_link_code",
            "telegram_update_seen", "integration_execution_logs", "integration_external_connections",
            "integration_inbound_webhooks", "integration_outbound_webhooks", "agent_presence",
            "team_chats", "team_chat_members", "team_chat_messages", "agent_config", "agent_tool",
            "ai_company_budget", "ai_governance_settings", "ai_usage_ledger", "audit_logs",
            "agent_action_audit", "storage_objects", "opportunity_counters",
            "omnichannel_ticket_counters");

    private static JdbcTemplate app;
    private UUID company;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
        app = new JdbcTemplate(RealSchemaDatabase.appDataSource());
    }

    @BeforeEach
    void dentalCompany() {
        company = RealSchemaDatabase.company("Clínica", "DENTAL");
        TenantContext.setCompanyId(company);
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void everyCompanyTableIsEitherSharedOrSeparated() {
        List<String> unclassified = RealSchemaDatabase.admin().queryForList("""
                SELECT c.relname
                  FROM pg_class c
                  JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'company_id' AND NOT a.attisdropped
                 WHERE c.relnamespace = 'public'::regnamespace AND c.relkind IN ('r', 'p')
                   AND NOT EXISTS (SELECT 1 FROM pg_policy p
                                    WHERE p.polrelid = c.oid AND p.polname = 'segment_isolation_policy')
                """, String.class).stream().filter(table -> !SHARED.contains(table)).toList();
        assertEquals(List.of(), unclassified);
    }

    @Test
    void specialtyNeverChangesAfterSignup() {
        Exception e = assertThrows(Exception.class, () -> RealSchemaDatabase.admin().update(
                "UPDATE companies SET segment = 'TRICHOLOGY' WHERE id = ?", company));
        assertTrue(e.getMessage().contains("não pode ser alterada"), e.getMessage());
        assertDoesNotThrow(() -> RealSchemaDatabase.admin().update(
                "UPDATE companies SET segment = 'DENTAL', enabled_modules = 'CRM' WHERE id = ?", company));
    }

    @Test
    void onlyTheDatabaseAdminUnlocksACompany() {
        try {
            app.update("UPDATE companies SET segment_locked = false WHERE id = ?", company);
        } catch (Exception expected) {
            // o trigger recusa; sem permissão de UPDATE no RLS a linha nem é alcançada
        }
        assertTrue(RealSchemaDatabase.admin().queryForObject(
                "SELECT segment_locked FROM companies WHERE id = ?", Boolean.class, company));
    }

    @Test
    void platformCompanySwitchesSpecialtyAndKeepsEachOnesData() {
        UUID platform = unlockedCompany();
        TenantContext.setCompanyId(platform);
        app.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Funil odonto')",
                UUID.randomUUID(), platform);

        RealSchemaDatabase.admin().update("UPDATE companies SET segment = 'TRICHOLOGY' WHERE id = ?", platform);
        assertEquals(0, count("pipelines"));

        RealSchemaDatabase.admin().update("UPDATE companies SET segment = 'DENTAL' WHERE id = ?", platform);
        assertEquals(List.of("Funil odonto"), app.queryForList("SELECT name FROM pipelines", String.class));
    }

    @Test
    void firstTimeInASpecialtyCreatesTheStarterPipelineOnce() {
        UUID platform = unlockedCompany();
        TenantContext.setCompanyId(platform);
        SegmentStarterSeeder seeder = new SegmentStarterSeeder(app, mock(WorkflowTemplateSeeder.class),
                mock(SchedulingTemplateSeeder.class));
        app.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Funil odonto')",
                UUID.randomUUID(), platform);
        RealSchemaDatabase.admin().update("UPDATE companies SET segment = 'TRICHOLOGY' WHERE id = ?", platform);

        seeder.seed(platform);
        seeder.seed(platform);

        assertEquals(1, count("pipelines"));
        assertEquals(5, count("stages"));
    }

    @Test
    void signupMaySetTheSpecialtyInsideTheSameTransaction() {
        UUID created = UUID.randomUUID();
        RealSchemaDatabase.admin().execute((java.sql.Connection connection) -> {
            connection.setAutoCommit(false);
            try (var insert = connection.prepareStatement("""
                    INSERT INTO companies (id, legal_name, trading_name, cnpj, email, phone,
                        address_zip_code, address_street, address_number, address_neighborhood,
                        address_city, address_state, address_country, plan, status, max_users, max_storage_mb)
                    VALUES (?, 'Nova', 'Nova', ?, ?, '0000-0000', '00000-000', 'Rua', '0', 'Centro',
                        'Sao Paulo', 'SP', 'Brasil', 'STARTER', 'ACTIVE', 10, 1024)
                    """);
                 var update = connection.prepareStatement(
                         "UPDATE companies SET segment = 'TRICHOLOGY' WHERE id = ?")) {
                insert.setObject(1, created);
                insert.setString(2, created.toString().substring(0, 18));
                insert.setString(3, created + "@crm.local");
                insert.executeUpdate();
                update.setObject(1, created);
                update.executeUpdate();
                connection.commit();
            } finally {
                connection.setAutoCommit(true);
            }
            return null;
        });
        assertEquals("TRICHOLOGY", RealSchemaDatabase.admin().queryForObject(
                "SELECT segment FROM companies WHERE id = ?", String.class, created));
    }

    @Test
    void dataOfAnotherSpecialtyStaysHidden() {
        tag("VIP");
        pipeline("Funil odonto");
        UUID legacy = pipeline("Funil capilar antigo");
        RealSchemaDatabase.admin().update("UPDATE pipelines SET segment = 'TRICHOLOGY' WHERE id = ?", legacy);

        assertEquals(List.of("Funil odonto"), app.queryForList("SELECT name FROM pipelines", String.class));
        assertEquals(0, app.update("UPDATE pipelines SET name = 'x' WHERE id = ?", legacy));
        assertEquals(0, app.update("DELETE FROM pipelines WHERE id = ?", legacy));
    }

    @Test
    void sameNameIsUniqueOnlyInsideTheSpecialty() {
        tag("VIP");
        assertThrows(Exception.class, () -> tag("VIP"));
        RealSchemaDatabase.admin().update(
                "UPDATE tags SET segment = 'TRICHOLOGY' WHERE company_id = ? AND name = 'VIP'", company);
        assertDoesNotThrow(() -> tag("VIP"));
    }

    @Test
    void specialtyCannotBeForged() {
        assertThrows(Exception.class, () -> app.update(
                "INSERT INTO pipelines (id, company_id, name, segment) VALUES (?, ?, 'x', 'TRICHOLOGY')",
                UUID.randomUUID(), company));
    }

    @Test
    void overrideReachesTheInactiveSpecialtyAndDoesNotLeak() {
        UUID legacy = pipeline("Funil capilar antigo");
        RealSchemaDatabase.admin().update("UPDATE pipelines SET segment = 'TRICHOLOGY' WHERE id = ?", legacy);
        TenantContext.setSegmentOverride("TRICHOLOGY");
        assertEquals(1, count("pipelines"));
        TenantContext.clearSegmentOverride();
        assertEquals(0, count("pipelines"));
    }

    @Test
    void otherCompaniesStayIsolated() {
        pipeline("Funil odonto");
        UUID other = RealSchemaDatabase.company("Outra", "DENTAL");
        TenantContext.setCompanyId(other);
        assertEquals(0, count("pipelines"));
    }

    @Test
    void uniqueIndexesKeepTheirShape() {
        String definition = RealSchemaDatabase.admin().queryForObject(
                "SELECT pg_get_indexdef('uq_omnichannel_sla_policies_queue'::regclass)", String.class);
        assertTrue(definition.contains("(company_id, segment, queue_id) WHERE"), definition);
    }

    private static UUID unlockedCompany() {
        UUID id = RealSchemaDatabase.company("Plataforma", "DENTAL");
        RealSchemaDatabase.admin().update("UPDATE companies SET segment_locked = false WHERE id = ?", id);
        return id;
    }

    private void tag(String name) {
        app.update("INSERT INTO tags (id, company_id, name, color) VALUES (?, ?, ?, '#000000')",
                UUID.randomUUID(), company, name);
    }

    private UUID pipeline(String name) {
        UUID id = UUID.randomUUID();
        app.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, ?)", id, company, name);
        return id;
    }

    private int count(String table) {
        return app.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
