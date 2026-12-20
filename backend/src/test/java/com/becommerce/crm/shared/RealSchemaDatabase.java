package com.becommerce.crm.shared;

import com.becommerce.crm.shared.tenant.datasource.TenantAwareDataSource;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.UUID;

/**
 * PostgreSQL com TODAS as migrations reais, compartilhado pelos testes de integração
 * (um contêiner por execução). {@link #admin()} ignora o RLS e serve para montar dados;
 * {@link #app()} usa o papel da aplicação, com o RLS valendo.
 */
public final class RealSchemaDatabase {

    private static final String APP_PASSWORD = "crm_app_it";

    private static PostgreSQLContainer<?> postgres;
    private static JdbcTemplate admin;
    private static TenantAwareDataSource appDataSource;

    private RealSchemaDatabase() {
    }

    public static synchronized void start() {
        if (postgres != null) {
            return;
        }
        PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("crm_it_real").withUsername("crm_admin").withPassword("crm_admin");
        container.start();
        DriverManagerDataSource adminDataSource = new DriverManagerDataSource(
                container.getJdbcUrl(), container.getUsername(), container.getPassword());
        admin = new JdbcTemplate(adminDataSource);
        admin.execute("CREATE ROLE crm_app LOGIN PASSWORD '" + APP_PASSWORD + "' NOSUPERUSER NOBYPASSRLS");
        Flyway.configure().dataSource(adminDataSource).locations("classpath:db/migration")
                .baselineOnMigrate(true).load().migrate();
        // Nas instalações reais este acesso é dado fora das migrations, junto com a criação do papel.
        admin.execute("GRANT USAGE ON SCHEMA app TO crm_app");

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(container.getJdbcUrl());
        config.setUsername("crm_app");
        config.setPassword(APP_PASSWORD);
        config.setMaximumPoolSize(8);
        appDataSource = new TenantAwareDataSource(new HikariDataSource(config));
        postgres = container;
    }

    public static JdbcTemplate admin() {
        return admin;
    }

    public static TenantAwareDataSource appDataSource() {
        return appDataSource;
    }

    public static NamedParameterJdbcTemplate app() {
        return new NamedParameterJdbcTemplate(appDataSource);
    }

    public static UUID company(String name) {
        return company(name, "GENERIC");
    }

    /** Empresa já com a especialidade do cadastro: ela nunca muda depois (V217). */
    public static UUID company(String name, String segment) {
        UUID id = UUID.randomUUID();
        admin.update("""
                INSERT INTO companies (id, legal_name, trading_name, cnpj, email, phone,
                    address_zip_code, address_street, address_number, address_neighborhood,
                    address_city, address_state, address_country, plan, status, max_users, max_storage_mb,
                    segment)
                VALUES (?, ?, ?, ?, ?, '0000-0000', '00000-000', 'Rua Teste', '0', 'Centro',
                    'Sao Paulo', 'SP', 'Brasil', 'STARTER', 'ACTIVE', 10, 1024, ?)
                """, id, name, name, id.toString().substring(0, 18), id + "@crm.local", segment);
        return id;
    }

    /** Usuário com vínculo na empresa. */
    public static UUID user(UUID companyId, String firstName, String userStatus, String membershipStatus) {
        UUID id = UUID.randomUUID();
        admin.update("""
                INSERT INTO users (id, company_id, name, first_name, email, password_hash, status)
                VALUES (?, ?, ?, ?, ?, '!', ?)
                """, id, companyId, firstName, firstName, id + "@crm.local", userStatus);
        admin.update("INSERT INTO memberships (user_id, company_id, role, status) VALUES (?, ?, 'AGENT', ?)",
                id, companyId, membershipStatus);
        return id;
    }
}
