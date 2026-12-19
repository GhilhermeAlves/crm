package com.becommerce.crm.communication.omnichannel.infrastructure.persistence;

import com.becommerce.crm.communication.omnichannel.application.dto.InboxFilter;
import com.becommerce.crm.communication.omnichannel.application.dto.InboxTab;
import com.becommerce.crm.communication.omnichannel.application.port.output.PresenceRepository.Presence;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Painel ao vivo no esquema real: indicadores iguais às abas, presença que expira e isolamento. */
@Testcontainers
class MonitorIT {

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 10, 15, 0);

    private UUID company;
    private UUID ana;
    private UUID channel;
    private MonitorRepositoryImpl monitor;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        channel = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)
                VALUES (?, ?, 'WHATSAPP', 'META_CLOUD', 'WhatsApp', ?)
                """, channel, company, channel.toString());
        TenantContext.setCompanyId(company);
        monitor = new MonitorRepositoryImpl(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private UUID conversation(String mode, UUID assignee, LocalDateTime waitingSince) {
        UUID id = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_conversations (id, company_id, channel_id, external_phone, status,
                    handoff_mode, assignee_id, waiting_since, last_message_at)
                VALUES (?, ?, ?, ?, 'OPEN', ?, ?, ?, CURRENT_TIMESTAMP)
                """, id, company, channel, "55" + id.toString().substring(0, 12), mode, assignee,
                waitingSince == null ? null : Timestamp.valueOf(waitingSince));
        return id;
    }

    private void ticket(UUID conversation, int number, LocalDateTime openedAt, LocalDateTime respondedAt,
                        LocalDateTime closedAt, LocalDateTime firstCriticalAt) {
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_tickets (company_id, conversation_id, number, opened_at, first_responded_at,
                    closed_at, first_critical_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, company, conversation, number, openedAt, respondedAt, closedAt, firstCriticalAt);
    }

    private void message(UUID conversation, String direction, String origin, LocalDateTime at) {
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_messages (id, company_id, conversation_id, channel_id, direction, body,
                    status, client_message_id, created_at, origin)
                VALUES (gen_random_uuid(), ?, ?, ?, ?, 'Oi', 'SENT', gen_random_uuid(), ?, ?)
                """, company, conversation, channel, direction, Timestamp.valueOf(at), origin);
    }

    @Test
    void indicadoresBatemComAsAbas() {
        UUID queued = conversation("HUMAN", null, now.minusMinutes(20));
        UUID waiting = conversation("HUMAN", ana, now.minusMinutes(5));
        UUID answered = conversation("HUMAN", ana, null);
        UUID withAi = conversation("AUTOMATIC", null, now.minusHours(3));
        ticket(queued, 1, now.minusMinutes(20), null, null, now.minusMinutes(1));
        ticket(waiting, 2, now.minusMinutes(30), now.minusMinutes(20), null, now.minusMinutes(1));
        ticket(answered, 3, now.minusHours(2), now.minusMinutes(90), now.minusHours(1), null);
        ticket(answered, 4, now.minusDays(1), null, now.minusDays(1).plusHours(1), null);
        // A IA respondeu em 2 minutos: conta na espera média, sem mexer no prazo.
        ticket(withAi, 5, now.minusMinutes(40), null, null, null);
        message(withAi, "OUTBOUND", "AI", now.minusMinutes(38));
        // Contato ignorado: não entra em nenhum indicador nem nas chegadas.
        UUID ignored = conversation("HUMAN", null, null);
        ticket(ignored, 6, now.minusMinutes(50), now.minusMinutes(49), now.minusMinutes(10), null);
        message(ignored, "INBOUND", "CONTACT", now.minusMinutes(15));
        RealSchemaDatabase.admin().update(
                "UPDATE omnichannel_conversations SET external_phone = '+55 (34) 99999-0000' WHERE id = ?", ignored);
        RealSchemaDatabase.admin().update(
                "INSERT INTO omnichannel_ignored_contacts (company_id, phone) VALUES (?, '5534999990000')", company);
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_messages (id, company_id, conversation_id, channel_id, direction, body,
                    status, client_message_id, created_at)
                VALUES (gen_random_uuid(), ?, ?, ?, 'INBOUND', 'Oi', 'SENT', gen_random_uuid(), ?)
                """, company, answered, channel, Timestamp.valueOf(now.minusHours(23)));

        var summary = monitor.summary(company, now);

        var tabs = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app())
                .countByTab(company, ana, InboxFilter.none(), now);
        assertEquals(tabs.get(InboxTab.PENDING), summary.waiting());
        assertEquals(tabs.get(InboxTab.MINE), summary.customerWaiting() + summary.answered());
        assertEquals(1, summary.overdue());
        assertEquals(1, summary.windowClosing());
        assertEquals(1, summary.customerWaiting());
        assertEquals(now.minusMinutes(20), summary.longestWaitSince());
        assertEquals(1, summary.resolvedToday());
        // Respostas de hoje: 10 e 30 minutos de pessoas, 2 da IA.
        assertEquals(14 * 60L, summary.averageWaitSeconds());
        assertEquals(60 * 60L, summary.averageHandleSeconds());
        assertEquals(0, summary.messagesLastHour());

        assertEquals(List.of(queued, waiting, answered), monitor.activeConversations(company, now, 10).stream()
                .map(c -> c.id()).toList());
        assertEquals(List.of(1L, 2L, 5L, 3L), monitor.arrivals(company, now, 10).stream().map(a -> a.number()).toList());
    }

    @Test
    void outraEmpresaNaoVeNada() {
        conversation("HUMAN", null, now);
        UUID other = RealSchemaDatabase.company("Empresa B");
        TenantContext.setCompanyId(other);
        var summary = monitor.summary(other, now);
        assertEquals(0, summary.waiting());
        assertNull(summary.averageWaitSeconds());
        assertTrue(monitor.activeConversations(company, now, 10).isEmpty());
    }

    @Test
    void presencaGuardaAPausaEExpira() {
        var presence = new PresenceRepositoryImpl(RealSchemaDatabase.app());
        assertFalse(presence.touch(company, ana, null, now));
        assertTrue(presence.touch(company, ana, true, now));
        assertTrue(presence.touch(company, ana, null, now.plusMinutes(1)));
        assertEquals(List.of(new Presence(ana, true)), presence.findSeenAfter(company, now));
        assertTrue(presence.findSeenAfter(company, now.plusMinutes(2)).isEmpty());
        assertFalse(presence.touch(company, ana, false, now.plusMinutes(3)));
    }
}
