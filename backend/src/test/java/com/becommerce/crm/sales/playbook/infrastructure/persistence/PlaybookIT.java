package com.becommerce.crm.sales.playbook.infrastructure.persistence;

import com.becommerce.crm.sales.playbook.application.dto.PlaybookItem;
import com.becommerce.crm.sales.playbook.domain.PlaybookItemKind;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Manual de vendas e passos cumpridos no esquema real. */
@Testcontainers
class PlaybookIT {

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void manual_mantemOsPassosCumpridosAoSalvarDeNovo_eIsolaPorEmpresa() {
        var admin = RealSchemaDatabase.admin();
        UUID company = RealSchemaDatabase.company("Empresa A");
        UUID other = RealSchemaDatabase.company("Empresa B");
        UUID ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        UUID contact = UUID.randomUUID();
        UUID pipeline = UUID.randomUUID();
        UUID stage = UUID.randomUUID();
        UUID deal = UUID.randomUUID();
        admin.update("INSERT INTO contacts (id, company_id, first_name) VALUES (?, ?, 'João')", contact, company);
        admin.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Vendas')", pipeline, company);
        admin.update("INSERT INTO stages (id, pipeline_id, company_id, name, \"order\") VALUES (?, ?, ?, 'Novo', 1)",
                stage, pipeline, company);
        admin.update("INSERT INTO opportunities (id, company_id, title, value, contact_id, pipeline_id, stage_id) "
                + "VALUES (?, ?, 'Negócio', 10, ?, ?, ?)", deal, company, contact, pipeline, stage);
        TenantContext.setCompanyId(company);
        var playbooks = new PlaybookRepositoryImpl(RealSchemaDatabase.app());
        assertEquals(0, playbooks.find(company, pipeline).version());

        LocalDate end = LocalDate.of(2026, 12, 31);
        playbooks.save(company, pipeline, List.of(
                new PlaybookItem(null, PlaybookItemKind.STEP, stage, null, "Confirmar orçamento", true, null, null),
                new PlaybookItem(null, PlaybookItemKind.OFFER, null, "Natal", "10% à vista", false, null, end)));
        var saved = playbooks.find(company, pipeline);
        assertEquals(1, saved.version());
        assertEquals(end, saved.items().get(1).endsOn());
        PlaybookItem step = saved.items().getFirst();

        assertEquals(List.of("Confirmar orçamento"), playbooks.pendingSteps(company, deal, List.of(stage)));
        assertTrue(playbooks.pendingSteps(company, deal, List.of()).isEmpty());
        playbooks.setDone(company, deal, step.id(), true, ana);
        playbooks.setDone(company, deal, step.id(), true, ana);
        assertTrue(playbooks.pendingSteps(company, deal, List.of(stage)).isEmpty());

        playbooks.save(company, pipeline, List.of(step));
        assertEquals(2, playbooks.find(company, pipeline).version());
        assertEquals(1, playbooks.find(company, pipeline).items().size());
        var done = playbooks.steps(company, deal, stage).getFirst();
        assertTrue(done.done());
        assertEquals("Ana", done.doneBy());

        TenantContext.setCompanyId(other);
        assertEquals(0, playbooks.find(company, pipeline).version());
        assertTrue(playbooks.steps(company, deal, stage).isEmpty());
        TenantContext.setCompanyId(company);
        playbooks.setDone(company, deal, step.id(), false, ana);
        assertFalse(playbooks.steps(company, deal, stage).getFirst().done());
        playbooks.save(company, pipeline, List.of());
        assertTrue(playbooks.find(company, pipeline).items().isEmpty());
    }
}
