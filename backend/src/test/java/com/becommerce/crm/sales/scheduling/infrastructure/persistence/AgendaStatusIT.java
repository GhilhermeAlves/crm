package com.becommerce.crm.sales.scheduling.infrastructure.persistence;

import com.becommerce.crm.sales.scheduling.application.port.out.AgendaStatusRepository.Status;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Situação da agenda no esquema real. */
@Testcontainers
class AgendaStatusIT {

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void acompanhaOQueFalta() {
        UUID company = RealSchemaDatabase.company("Empresa A");
        UUID ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        UUID type = UUID.randomUUID();
        var admin = RealSchemaDatabase.admin();
        var repository = new AgendaStatusRepositoryImpl(RealSchemaDatabase.app());
        TenantContext.setCompanyId(company);

        assertEquals(new Status(false, false, false, false), repository.find(company));

        admin.update("INSERT INTO appointment_types (id, company_id, name, slug, duration_minutes) "
                + "VALUES (?, ?, 'Avaliação', 'avaliacao', 30)", type, company);
        assertEquals(new Status(true, false, false, false), repository.find(company));

        admin.update("INSERT INTO appointment_type_hosts (appointment_type_id, user_id, company_id) VALUES (?, ?, ?)",
                type, ana, company);
        assertEquals(new Status(true, true, false, false), repository.find(company));

        admin.update("INSERT INTO availability_rules (company_id, user_id, weekday, start_time, end_time) "
                + "VALUES (?, ?, 1, '08:00', '18:00')", company, ana);
        assertEquals(new Status(true, true, true, false), repository.find(company));

        admin.update("INSERT INTO appointments (company_id, host_id, title, start_at, end_at, public_token) "
                + "VALUES (?, ?, 'Consulta', now(), now() + interval '30 minutes', ?)", company, ana,
                UUID.randomUUID().toString());
        assertEquals(new Status(true, true, true, true), repository.find(company));

        admin.update("UPDATE users SET status = 'INACTIVE' WHERE id = ?", ana);
        assertEquals(new Status(true, false, false, true), repository.find(company));
    }
}
