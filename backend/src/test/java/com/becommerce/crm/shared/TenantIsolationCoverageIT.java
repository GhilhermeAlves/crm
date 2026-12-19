package com.becommerce.crm.shared;

import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Trava de CI: nenhuma tabela com dados de empresa pode ficar sem isolamento. Todas as empresas
 * dividem o mesmo banco; quem separa uma da outra é o RLS do Postgres. Uma migration nova que crie
 * tabela com company_id e esqueça ENABLE/FORCE ROW LEVEL SECURITY, a política ou o GRANT ao crm_app
 * falha aqui, antes de chegar à produção.
 */
class TenantIsolationCoverageIT {

    private static final String COMPANY_TABLES = """
            SELECT c.oid, c.relname
              FROM pg_class c
              JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'company_id' AND NOT a.attisdropped
             WHERE c.relnamespace = 'public'::regnamespace AND c.relkind IN ('r', 'p')
            """;

    private static JdbcTemplate admin;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
        admin = RealSchemaDatabase.admin();
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void thereAreCompanyTablesToCheck() {
        assertTrue(tablesWhere("true").size() > 100, "a consulta de tabelas parou de encontrar as tabelas");
    }

    @Test
    void everyCompanyTableHasRowLevelSecurityEnabledAndForced() {
        assertEquals(List.of(), tablesWhere("NOT c.relrowsecurity OR NOT c.relforcerowsecurity"),
                "Tabela com company_id sem ENABLE + FORCE ROW LEVEL SECURITY");
    }

    @Test
    void everyCompanyTableHasAPolicy() {
        assertEquals(List.of(), tablesWhere("NOT EXISTS (SELECT 1 FROM pg_policy p WHERE p.polrelid = c.oid)"),
                "Tabela com company_id sem política de RLS (use tenant_isolation_policy)");
    }

    @Test
    void everyCompanyTableIsReachableByTheApplicationRole() {
        assertEquals(List.of(), tablesWhere("NOT has_table_privilege('crm_app', c.oid, 'SELECT')"),
                "Tabela com company_id sem GRANT ao crm_app");
    }

    @Test
    void theApplicationRoleCannotBypassRowLevelSecurity() {
        assertFalse(admin.queryForObject(
                "SELECT rolsuper OR rolbypassrls FROM pg_roles WHERE rolname = 'crm_app'", Boolean.class));
    }

    @Test
    void oneCompanyNeverSeesAnothersRows() {
        UUID a = RealSchemaDatabase.company("Empresa A", "DENTAL");
        UUID b = RealSchemaDatabase.company("Empresa B", "DENTAL");
        admin.update("INSERT INTO tags (id, company_id, name, color) VALUES (?, ?, 'Só da A', '#000000')",
                UUID.randomUUID(), a);
        JdbcTemplate app = new JdbcTemplate(RealSchemaDatabase.appDataSource());

        TenantContext.setCompanyId(b);
        assertEquals(0, app.queryForObject("SELECT COUNT(*) FROM tags WHERE company_id = ?", Integer.class, a));
        assertEquals(0, app.update("UPDATE tags SET name = 'x' WHERE company_id = ?", a));

        TenantContext.setCompanyId(a);
        assertEquals(1, app.queryForObject("SELECT COUNT(*) FROM tags WHERE company_id = ?", Integer.class, a));
    }

    private List<String> tablesWhere(String condition) {
        return admin.queryForList("SELECT relname FROM (" + COMPANY_TABLES + ") t WHERE oid IN ("
                + "SELECT c.oid FROM pg_class c WHERE " + condition + ") ORDER BY relname", String.class);
    }
}
