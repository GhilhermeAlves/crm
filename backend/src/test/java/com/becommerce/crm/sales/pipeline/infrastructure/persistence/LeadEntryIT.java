package com.becommerce.crm.sales.pipeline.infrastructure.persistence;

import com.becommerce.crm.sales.pipeline.application.dto.EntryRule;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRule.Target;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras de entrada e fila de novos leads no esquema real. */
@Testcontainers
class LeadEntryIT {

    private UUID company;
    private UUID other;
    private UUID pipeline;
    private UUID channel;
    private UUID contact;
    private UUID lead;
    private LeadEntryRepositoryImpl entries;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        var admin = RealSchemaDatabase.admin();
        company = RealSchemaDatabase.company("Empresa A");
        other = RealSchemaDatabase.company("Empresa B");
        pipeline = UUID.randomUUID();
        channel = UUID.randomUUID();
        contact = UUID.randomUUID();
        lead = UUID.randomUUID();
        admin.update("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Vendas')", pipeline, company);
        admin.update("INSERT INTO omnichannel_channels (id, company_id, type, provider, name) "
                + "VALUES (?, ?, 'WHATSAPP', 'FAKE', 'Loja')", channel, company);
        admin.update("INSERT INTO contacts (id, company_id, first_name) VALUES (?, ?, 'Ana')", contact, company);
        admin.update("INSERT INTO leads (id, company_id, contact_id, source) VALUES (?, ?, ?, 'WHATSAPP')",
                lead, company, contact);
        TenantContext.setCompanyId(company);
        entries = new LeadEntryRepositoryImpl(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private static EntryRule rule(boolean enabled, List<UUID> channels) {
        return new EntryRule(enabled, Target.OPPORTUNITY, channels, true, 15, new BigDecimal("99.90"), null);
    }

    @Test
    void regra_gravaPorInteiro_eSoValeLigadaENoCanalEscolhido() {
        assertTrue(entries.find(company, pipeline).isEmpty());
        entries.save(company, pipeline, rule(false, List.of()));
        // Regra salva vale mesmo desligada: toda conversa vira lead.
        assertTrue(entries.findActive(company, channel).isPresent());

        entries.save(company, pipeline, rule(true, List.of(channel)));
        var active = entries.findActive(company, channel).orElseThrow();
        assertEquals(pipeline, active.pipelineId());
        assertEquals(rule(true, List.of(channel)), active.rule());
        assertTrue(entries.findActive(company, UUID.randomUUID()).isEmpty());
        entries.save(company, pipeline, rule(true, List.of()));
        assertTrue(entries.findActive(company, UUID.randomUUID()).isPresent());
        assertEquals("Loja", entries.channels(company).getFirst().name());
        entries.lockEntry(company);

        TenantContext.setCompanyId(other);
        assertTrue(entries.find(company, pipeline).isEmpty());
    }

    @Test
    void telefone_reconheceOutrosFormatos_eOCelular() {
        RealSchemaDatabase.admin().update("UPDATE contacts SET mobile = '(11) 99999-8888' WHERE id = ?", contact);
        assertEquals(contact, entries.findContactByPhone(company, "5511999998888").orElseThrow());
        assertEquals(contact, entries.findContactByPhone(company, "551199998888").orElseThrow());
        assertTrue(entries.findContactByPhone(company, "5511999998889").isEmpty());
    }

    @Test
    void fila_mostraOLeadAteVirarOportunidade() {
        entries.markEntry(company, contact, pipeline, channel);
        var waiting = entries.newLeads(company, pipeline, 10);
        assertEquals(1, waiting.total());
        assertEquals("Ana", waiting.leads().getFirst().contactName());
        assertEquals("Loja", waiting.leads().getFirst().channelName());
        assertEquals(0, entries.newLeads(company, UUID.randomUUID(), 10).total());
        assertEquals(contact, entries.lockWaiting(company, lead).orElseThrow().contactId());

        LocalDateTime since = LocalDateTime.now().minusDays(30);
        assertFalse(entries.hasOpportunity(company, contact, since));
        UUID stage = UUID.randomUUID();
        var admin = RealSchemaDatabase.admin();
        admin.update("INSERT INTO stages (id, pipeline_id, company_id, name, \"order\") VALUES (?, ?, ?, 'Novo', 1)",
                stage, pipeline, company);
        admin.update("INSERT INTO opportunities (company_id, title, value, contact_id, pipeline_id, stage_id) "
                + "VALUES (?, 'Negócio', 10, ?, ?, ?)", company, contact, pipeline, stage);
        assertTrue(entries.hasOpportunity(company, contact, since));
        assertEquals(0, entries.newLeads(company, pipeline, 10).total());

        admin.update("UPDATE opportunities SET status = 'LOST', lost_at = NOW() - INTERVAL '40 days' "
                + "WHERE contact_id = ?", contact);
        assertFalse(entries.hasOpportunity(company, contact, since));
        admin.update("UPDATE leads SET status = 'CONVERTED' WHERE id = ?", lead);
        assertTrue(entries.lockWaiting(company, lead).isEmpty());
    }
}
