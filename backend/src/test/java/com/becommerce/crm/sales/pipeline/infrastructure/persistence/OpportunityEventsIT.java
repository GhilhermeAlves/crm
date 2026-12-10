package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.port.out.OpportunityEventRepository.Entry;
import com.becommerce.crm.sales.pipeline.domain.OpportunityEventType;
import com.becommerce.crm.sales.pipeline.domain.ReasonKind;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Motivos e histórico da oportunidade no esquema real. */
@Testcontainers
class OpportunityEventsIT {

    private UUID company;
    private UUID other;
    private UUID ana;
    private UUID deal;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        var admin = RealSchemaDatabase.admin();
        company = RealSchemaDatabase.company("Empresa A");
        other = RealSchemaDatabase.company("Empresa B");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        UUID contact = UUID.randomUUID();
        UUID pipeline = UUID.randomUUID();
        UUID stage = UUID.randomUUID();
        deal = UUID.randomUUID();
        admin.update("INSERT INTO contacts (id, company_id, first_name) VALUES (?, ?, 'João')", contact, company);
        admin.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Vendas')", pipeline, company);
        admin.update("INSERT INTO stages (id, pipeline_id, company_id, name, \"order\") VALUES (?, ?, ?, 'Novo', 1)",
                stage, pipeline, company);
        admin.update("""
                INSERT INTO opportunities (id, company_id, title, value, contact_id, pipeline_id, stage_id)
                VALUES (?, ?, 'Implante', 10, ?, ?, ?)
                """, deal, company, contact, pipeline, stage);
        TenantContext.setCompanyId(company);
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    @Test
    void historicoGuardaNomes_doMaisNovoParaOMaisAntigo_eSoNaEmpresa() {
        var events = new OpportunityEventRepositoryImpl(RealSchemaDatabase.app());
        events.add(company, deal, ana, Entry.change(OpportunityEventType.VALUE, "10.00", "20.00"));
        events.add(company, deal, null, Entry.change(OpportunityEventType.ASSIGNEE, null, events.personName(ana)));

        var found = events.find(company, deal);
        assertEquals(List.of(OpportunityEventType.ASSIGNEE, OpportunityEventType.VALUE),
                found.stream().map(e -> e.type()).toList());
        assertEquals("Ana", found.get(0).to());
        assertNull(found.get(0).actorName());
        assertEquals("Ana", found.get(1).actorName());
        assertNull(events.personName(null));

        TenantContext.setCompanyId(other);
        assertTrue(events.find(company, deal).isEmpty());
    }

    @Test
    void motivos_porTipoEEmpresa_comNomeUnicoEReativacao() {
        var reasons = new OpportunityReasonRepositoryImpl(RealSchemaDatabase.app());
        var events = new OpportunityEventRepositoryImpl(RealSchemaDatabase.app());
        assertFalse(reasons.existsAny(company));
        var price = reasons.add(company, ReasonKind.LOST, "Preço").orElseThrow();
        assertTrue(reasons.add(company, ReasonKind.LOST, "PREÇO").isEmpty());
        assertTrue(reasons.add(company, ReasonKind.WON, "Preço").isPresent());

        events.setReason(company, deal, price);
        reasons.deactivate(company, price.id());
        assertTrue(reasons.findActive(company, ReasonKind.LOST, price.id()).isEmpty());
        assertEquals("Preço", RealSchemaDatabase.admin().queryForObject(
                "SELECT reason_name FROM opportunities WHERE id = ?", String.class, deal));

        var deadline = reasons.add(company, ReasonKind.LOST, "Prazo").orElseThrow();
        reasons.rename(company, ReasonKind.LOST, deadline.id(), "Preço");
        assertEquals(List.of("Preço"), reasons.findActive(company, ReasonKind.LOST).stream().map(r -> r.name())
                .toList());
        events.setReason(company, deal, null);

        TenantContext.setCompanyId(other);
        assertFalse(reasons.existsAny(company));
    }
}
