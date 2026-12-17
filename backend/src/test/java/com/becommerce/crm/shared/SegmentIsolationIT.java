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

/** Separação dos dados por especialidade (V210), com todas as migrations reais. */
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
        company = RealSchemaDatabase.company("Clínica");
        switchTo("DENTAL");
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
    void switchingSpecialtyHidesTheDataAndComingBackRestoresIt() {
        tag("VIP");
        pipeline("Funil odonto");

        switchTo("TRICHOLOGY");
        assertEquals(0, count("tags"));
        assertEquals(0, count("pipelines"));
        assertEquals(0, app.update("UPDATE pipelines SET name = 'x' WHERE company_id = ?", company));
        assertEquals(0, app.update("DELETE FROM pipelines WHERE company_id = ?", company));
        pipeline("Funil capilar");

        switchTo("DENTAL");
        assertEquals(1, count("tags"));
        assertEquals(List.of("Funil odonto"),
                app.queryForList("SELECT name FROM pipelines", String.class));
    }

    @Test
    void sameNameIsUniqueOnlyInsideTheSpecialty() {
        tag("VIP");
        assertThrows(Exception.class, () -> tag("VIP"));
        switchTo("TRICHOLOGY");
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
        pipeline("Funil odonto");
        switchTo("TRICHOLOGY");
        TenantContext.setSegmentOverride("DENTAL");
        assertEquals(1, count("pipelines"));
        TenantContext.clearSegmentOverride();
        assertEquals(0, count("pipelines"));
    }

    @Test
    void otherCompaniesStayIsolated() {
        pipeline("Funil odonto");
        UUID other = RealSchemaDatabase.company("Outra");
        RealSchemaDatabase.admin().update("UPDATE companies SET segment = 'DENTAL' WHERE id = ?", other);
        TenantContext.setCompanyId(other);
        assertEquals(0, count("pipelines"));
    }

    @Test
    void uniqueIndexesKeepTheirShape() {
        String definition = RealSchemaDatabase.admin().queryForObject(
                "SELECT pg_get_indexdef('uq_omnichannel_sla_policies_queue'::regclass)", String.class);
        assertTrue(definition.contains("(company_id, segment, queue_id) WHERE"), definition);
    }

    @Test
    void firstTimeInASpecialtyCreatesTheStarterPipelineOnce() {
        SegmentStarterSeeder seeder = new SegmentStarterSeeder(app, mock(WorkflowTemplateSeeder.class),
                mock(SchedulingTemplateSeeder.class));
        pipeline("Funil odonto");
        switchTo("TRICHOLOGY");

        seeder.seed(company);
        seeder.seed(company);

        assertEquals(1, count("pipelines"));
        assertEquals(5, count("stages"));
    }

    private void switchTo(String segment) {
        RealSchemaDatabase.admin().update("UPDATE companies SET segment = ? WHERE id = ?", segment, company);
    }

    private void tag(String name) {
        app.update("INSERT INTO tags (id, company_id, name, color) VALUES (?, ?, ?, '#000000')",
                UUID.randomUUID(), company, name);
    }

    private void pipeline(String name) {
        app.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, ?)",
                UUID.randomUUID(), company, name);
    }

    private int count(String table) {
        return app.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
