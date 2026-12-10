package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.Actor;
import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.domain.ConversationEventType;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Regras da caixa de entrada no esquema real: abas, pessoas disponíveis e registro de eventos. */
@Testcontainers
class InboxRulesIT {

    private UUID company;
    private UUID other;
    private UUID channel;
    private UUID ana;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        other = RealSchemaDatabase.company("Empresa B");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        channel = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)
                VALUES (?, ?, 'WHATSAPP', 'FAKE', 'WhatsApp', ?)
                """, channel, company, channel.toString());
        TenantContext.setCompanyId(company);
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private UUID conversation(String status, String mode, UUID assignee, LocalDateTime snoozedUntil) {
        UUID id = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_conversations (id, company_id, channel_id, external_phone, status,
                    handoff_mode, assignee_id, snoozed_until, last_message_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                """, id, company, channel, "55" + id.toString().substring(0, 12), status, mode, assignee,
                snoozedUntil == null ? null : Timestamp.valueOf(snoozedUntil));
        return id;
    }

    @Test
    void cadaConversaApareceNaAbaCerta() {
        LocalDateTime now = LocalDateTime.now();
        UUID bruno = RealSchemaDatabase.user(company, "Bruno", "ACTIVE", "ACTIVE");
        var expected = java.util.Map.of(
                InboxTab.MINE, conversation("OPEN", "HUMAN", ana, null),
                InboxTab.PENDING, conversation("OPEN", "HUMAN", null, now.minusMinutes(1)),
                InboxTab.AI, conversation("OPEN", "AUTOMATIC", null, null),
                InboxTab.SNOOZED, conversation("OPEN", "HUMAN", null, now.plusHours(1)),
                InboxTab.RESOLVED, conversation("CLOSED", "HUMAN", ana, null));
        conversation("OPEN", "HUMAN", bruno, null);

        var inbox = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app());
        var counts = inbox.countByTab(company, ana, InboxFilter.none(), now);
        expected.forEach((tab, id) -> {
            var page = inbox.search(company, ana, new InboxFilter(tab, null, null, null, null, false), now, 0, 20);
            assertEquals(List.of(id), page.content().stream().map(c -> c.id()).toList(), tab.name());
            assertEquals(1L, counts.get(tab), tab.name());
        });
        assertEquals(6L, counts.get(InboxTab.ALL));
    }

    @Test
    void soPessoasAtivasDaEmpresaPodemReceber() {
        UUID inactive = RealSchemaDatabase.user(company, "Inativo", "INACTIVE", "ACTIVE");
        UUID removed = RealSchemaDatabase.user(company, "Removido", "ACTIVE", "REMOVED");
        UUID stranger = RealSchemaDatabase.user(other, "Outra", "ACTIVE", "ACTIVE");
        var agents = new InboxAgentRepositoryImpl(RealSchemaDatabase.app());

        assertEquals(List.of(new AgentOption(ana, "Ana")), agents.findActive(company));
        for (UUID id : List.of(inactive, removed, stranger)) {
            assertTrue(agents.findActive(company, id).isEmpty());
        }
    }

    @Test
    void registroGuardaAutorEOrdem_eNaoVazaParaOutraEmpresa() {
        UUID id = conversation("OPEN", "HUMAN", ana, null);
        var events = new ConversationEventRepositoryImpl(RealSchemaDatabase.app());
        events.append(company, id, ConversationEventType.ACCEPTED, new Actor(ana, "Ana"), null);
        events.append(company, id, ConversationEventType.ASSIGNED, new Actor(ana, "Ana"), "Bruno");
        events.append(company, id, ConversationEventType.RESOLVED, null, null);

        var found = events.findRecent(company, id, 2);
        assertEquals(List.of(ConversationEventType.ASSIGNED, ConversationEventType.RESOLVED),
                found.stream().map(e -> e.type()).toList());
        assertEquals("Ana", found.get(0).actorName());

        TenantContext.setCompanyId(other);
        assertTrue(events.findRecent(company, id, 10).isEmpty());
    }
}
