package com.becommerce.crm.shared;

import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * V219 no Postgres real, como crm_app (RLS valendo): excluir usuário ou empresa libera o e-mail
 * de quem não pertence a mais nenhuma empresa, e só quem pode chama as funções.
 */
class AccountRemovalIT {

    private static JdbcTemplate admin;
    private static NamedParameterJdbcTemplate app;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
        admin = RealSchemaDatabase.admin();
        app = RealSchemaDatabase.app();
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private static String release(UUID user, UUID company) {
        return app.queryForObject("SELECT app.release_user(:u, :c)",
                new MapSqlParameterSource(Map.of("u", user, "c", company)), String.class);
    }

    private static List<String> deleteCompany(UUID company) {
        return app.queryForList("SELECT * FROM app.delete_company(:c)",
                new MapSqlParameterSource("c", company), String.class);
    }

    private static String emailOf(UUID user) {
        return admin.queryForObject("SELECT email FROM users WHERE id = ?", String.class, user);
    }

    /** Dono do CRM logado na própria empresa (SUPER_ADMIN, como na V132). */
    private static UUID platformAdminSession() {
        UUID platform = RealSchemaDatabase.company("Plataforma");
        UUID owner = RealSchemaDatabase.user(platform, "Dono", "ACTIVE", "ACTIVE");
        String sub = "kc-" + owner;
        UUID role = UUID.randomUUID();
        admin.update("UPDATE users SET keycloak_sub = ? WHERE id = ?", sub, owner);
        admin.update("INSERT INTO roles (id, company_id, name) VALUES (?, ?, 'SUPER_ADMIN')", role, platform);
        admin.update("INSERT INTO user_roles (user_id, role_id, company_id) VALUES (?, ?, ?)", owner, role, platform);
        TenantContext.setCompanyId(platform);
        TenantContext.setKeycloakSub(sub);
        return platform;
    }

    @Test
    void userOnlyInThisCompanyHasTheAccountClosedAndTheEmailFreed() {
        UUID company = RealSchemaDatabase.company("Clínica");
        UUID user = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        String email = emailOf(user);
        admin.update("UPDATE users SET keycloak_sub = 'kc-ana' WHERE id = ?", user);
        TenantContext.setCompanyId(company);

        assertEquals("kc-ana", release(user, company));

        assertEquals("excluido-" + user + "@excluido.invalid", emailOf(user));
        assertEquals(email, admin.queryForObject("SELECT deleted_email FROM users WHERE id = ?", String.class, user));
        assertTrue(admin.queryForObject("SELECT deleted_at IS NOT NULL AND NOT is_active AND keycloak_sub IS NULL"
                + " FROM users WHERE id = ?", Boolean.class, user));
        // O e-mail original pode ser usado de novo.
        RealSchemaDatabase.user(company, "Nova", "ACTIVE", "ACTIVE");
        admin.update("UPDATE users SET email = ? WHERE first_name = 'Nova' AND company_id = ?", email, company);
    }

    @Test
    void userStillInAnotherCompanyOnlyLeavesThisOne() {
        UUID first = RealSchemaDatabase.company("Primeira");
        UUID second = RealSchemaDatabase.company("Segunda");
        UUID user = RealSchemaDatabase.user(first, "Bia", "ACTIVE", "ACTIVE");
        String email = emailOf(user);
        admin.update("INSERT INTO memberships (user_id, company_id, role, status) VALUES (?, ?, 'AGENT', 'ACTIVE')",
                user, second);
        TenantContext.setCompanyId(first);

        assertNull(release(user, first));

        assertEquals(email, emailOf(user));
        assertEquals(second, admin.queryForObject("SELECT company_id FROM users WHERE id = ?", UUID.class, user));
        assertEquals("REMOVED", admin.queryForObject(
                "SELECT status FROM memberships WHERE user_id = ? AND company_id = ?", String.class, user, first));
    }

    @Test
    void anotherCompanyCannotRemoveTheUser() {
        UUID company = RealSchemaDatabase.company("Dona");
        UUID intruder = RealSchemaDatabase.company("Intrusa");
        UUID user = RealSchemaDatabase.user(company, "Caio", "ACTIVE", "ACTIVE");
        TenantContext.setCompanyId(intruder);

        assertThrows(RuntimeException.class, () -> release(user, company));
        assertFalse(emailOf(user).startsWith("excluido-"));
    }

    @Test
    void onlyThePlatformOwnerDeletesACompany() {
        UUID company = RealSchemaDatabase.company("Alvo");
        UUID other = RealSchemaDatabase.company("Outra");
        TenantContext.setCompanyId(other);

        assertThrows(RuntimeException.class, () -> deleteCompany(company));
        assertEquals(1, admin.queryForObject("SELECT count(*) FROM companies WHERE id = ?", Integer.class, company));
    }

    @Test
    void deletingACompanyFreesItsEmailsAndKeepsPeopleOfOtherCompanies() {
        UUID platform = platformAdminSession();
        UUID company = RealSchemaDatabase.company("Encerrada", "TRICHOLOGY");
        UUID other = RealSchemaDatabase.company("Continua");
        UUID only = RealSchemaDatabase.user(company, "Davi", "ACTIVE", "ACTIVE");
        UUID shared = RealSchemaDatabase.user(company, "Eva", "ACTIVE", "ACTIVE");
        admin.update("UPDATE users SET keycloak_sub = 'kc-davi' WHERE id = ?", only);
        admin.update("INSERT INTO memberships (user_id, company_id, role, status) VALUES (?, ?, 'AGENT', 'ACTIVE')",
                shared, other);
        admin.update("INSERT INTO trichology_settings (company_id) VALUES (?)", company);

        List<String> closed = deleteCompany(company);

        assertEquals(List.of("kc-davi"), closed);
        assertEquals(0, admin.queryForObject("SELECT count(*) FROM companies WHERE id = ?", Integer.class, company));
        assertTrue(emailOf(only).startsWith("excluido-"));
        assertEquals(other, admin.queryForObject("SELECT company_id FROM users WHERE id = ?", UUID.class, shared));
        assertEquals(1, admin.queryForObject("SELECT count(*) FROM companies WHERE id = ?", Integer.class, platform));
    }

    @Test
    void platformOwnerCannotDeleteTheCompanyTheyAreIn() {
        UUID platform = platformAdminSession();

        assertThrows(RuntimeException.class, () -> deleteCompany(platform));
    }
}
