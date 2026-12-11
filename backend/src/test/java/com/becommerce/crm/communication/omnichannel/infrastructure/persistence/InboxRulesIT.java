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
    void fixadaVemPrimeiro_soParaQuemFixou_eMostraSituacaoDaUltimaMensagem() {
        UUID bruno = RealSchemaDatabase.user(company, "Bruno", "ACTIVE", "ACTIVE");
        UUID older = conversation("OPEN", "HUMAN", ana, null);
        UUID newer = conversation("OPEN", "HUMAN", ana, null);
        RealSchemaDatabase.admin().update(
                "UPDATE omnichannel_conversations SET last_message_at = CURRENT_TIMESTAMP - INTERVAL '1 hour' WHERE id = ?",
                older);
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_messages (id, company_id, conversation_id, channel_id, direction, body,
                    status, client_message_id, created_at)
                VALUES (gen_random_uuid(), ?, ?, ?, 'OUTBOUND', 'Oi', 'FAILED', gen_random_uuid(), CURRENT_TIMESTAMP)
                """, company, older, channel);
        new ConversationPinRepositoryImpl(RealSchemaDatabase.app()).pin(company, ana, older);
        var inbox = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app());

        var forAna = inbox.search(company, ana, InboxFilter.none(), LocalDateTime.now(), 0, 20).content();
        assertEquals(List.of(older, newer), forAna.stream().map(r -> r.id()).toList());
        assertTrue(forAna.get(0).pinned());
        assertEquals("OUTBOUND", forAna.get(0).lastMessageDirection());
        assertEquals("FAILED", forAna.get(0).lastMessageStatus());
        assertEquals(null, forAna.get(1).lastMessageStatus());

        var forBruno = inbox.search(company, bruno, InboxFilter.none(), LocalDateTime.now(), 0, 20).content();
        assertEquals(List.of(newer, older), forBruno.stream().map(r -> r.id()).toList());

        TenantContext.setCompanyId(other);
        assertEquals(0, RealSchemaDatabase.app().getJdbcTemplate().queryForObject(
                "SELECT COUNT(*) FROM omnichannel_pinned_conversations", Integer.class));
        TenantContext.setCompanyId(company);
        new ConversationPinRepositoryImpl(RealSchemaDatabase.app()).unpin(company, ana, older);
        assertEquals(newer, inbox.search(company, ana, InboxFilter.none(), LocalDateTime.now(), 0, 20)
                .content().get(0).id());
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

    @Test
    void protocolo_umAbertoPorConversa_mesmoComMensagensSimultaneas() throws Exception {
        UUID id = conversation("OPEN", "HUMAN", ana, null);
        var tx = new org.springframework.transaction.support.TransactionTemplate(
                new org.springframework.jdbc.datasource.DataSourceTransactionManager(
                        RealSchemaDatabase.appDataSource()));
        var tickets = new TicketRepositoryImpl(RealSchemaDatabase.app());
        java.util.concurrent.Callable<Boolean> open = () -> {
            TenantContext.setCompanyId(company);
            try {
                return tx.execute(s -> tickets.openIfNone(company, id, LocalDateTime.now()).isPresent());
            } finally {
                TenantContext.clear();
            }
        };
        var executor = java.util.concurrent.Executors.newFixedThreadPool(5);
        try {
            long opened = 0;
            for (var f : executor.invokeAll(java.util.Collections.nCopies(5, open))) {
                opened += f.get() ? 1 : 0;
            }
            assertEquals(1, opened);
        } finally {
            executor.shutdownNow();
        }

        tickets.closeOpen(company, id, null, "ok", new Actor(ana, "Ana"), LocalDateTime.now());
        Long second = tx.execute(s -> tickets.openIfNone(company, id, LocalDateTime.now()).orElseThrow());
        assertEquals(Long.valueOf(2), second);
        var history = tickets.findByConversation(company, id, 10);
        assertEquals(List.of(2L, 1L), history.stream().map(h -> h.number()).toList());
        assertEquals("Ana", history.get(1).closedByName());

        TenantContext.setCompanyId(other);
        assertTrue(tickets.findByConversation(company, id, 10).isEmpty());
    }

    @Test
    void motivos_removidoPodeVoltar_eNomeNaoRepete() {
        var reasons = new CloseReasonRepositoryImpl(RealSchemaDatabase.app());
        var first = reasons.add(company, "Venda").orElseThrow();
        assertTrue(reasons.add(company, "venda").isEmpty());

        reasons.deactivate(company, first.id());
        assertTrue(reasons.findActive(company).isEmpty());
        assertTrue(reasons.existsAny(company));
        assertEquals(first.id(), reasons.add(company, "Venda").orElseThrow().id());

        reasons.deactivate(company, first.id());
        var second = reasons.add(company, "Outro").orElseThrow();
        reasons.rename(company, second.id(), "Venda");
        assertEquals(List.of("Venda"), reasons.findActive(company).stream().map(r -> r.name()).toList());
    }

    private void message(UUID conversationId, String body, LocalDateTime at) {
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_messages (id, company_id, conversation_id, channel_id, direction, body,
                    status, client_message_id, created_at)
                VALUES (gen_random_uuid(), ?, ?, ?, 'INBOUND', ?, 'SENT', gen_random_uuid(), ?)
                """, company, conversationId, channel, body, Timestamp.valueOf(at));
    }

    private List<String> find(String text, boolean seeAll) {
        var inbox = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app());
        var query = new com.becommerce.crm.communication.omnichannel.application.dto.InboxMessageQuery(
                text, null, null, null, null, null, seeAll);
        return inbox.searchAllMessages(company, ana, query,
                com.becommerce.crm.communication.omnichannel.application.service.MessageSearchText.parse(text),
                LocalDateTime.now(), 0, 20).content().stream().map(h -> h.body()).toList();
    }

    @Test
    void buscaEmMensagens_palavrasFrasesAcentosEPermissao() {
        LocalDateTime now = LocalDateTime.now();
        UUID mine = conversation("OPEN", "HUMAN", ana, null);
        UUID bruno = RealSchemaDatabase.user(company, "Bruno", "ACTIVE", "ACTIVE");
        UUID his = conversation("OPEN", "HUMAN", bruno, null);
        message(mine, "Quero o orçamento da limpeza de pele", now.minusMinutes(3));
        message(mine, "A pele precisa de limpeza, 100% certo", now.minusMinutes(2));
        message(his, "Orçamento do Bruno", now.minusMinutes(1));

        assertEquals(2, find("limpeza pele", true).size());
        assertEquals(List.of("Quero o orçamento da limpeza de pele"), find("\"LIMPEZA DE PELE\"", true));
        assertEquals(2, find("orcamento", true).size());
        assertEquals(1, find("orcamento", false).size());
        assertEquals(1, find("\"100%\"", true).size());
        assertEquals(2, find("de", true).size());

        TenantContext.setCompanyId(other);
        assertTrue(find("limpeza", true).isEmpty());
    }

    @Test
    void filtrosCombinados() {
        LocalDateTime now = LocalDateTime.now();
        UUID unread = conversation("OPEN", "HUMAN", ana, null);
        conversation("OPEN", "HUMAN", ana, null);
        UUID old = conversation("OPEN", "HUMAN", ana, null);
        RealSchemaDatabase.admin().update("UPDATE omnichannel_conversations SET unread_count = 2 WHERE id = ?", unread);
        RealSchemaDatabase.admin().update("""
                UPDATE omnichannel_conversations SET unread_count = 1, is_group = TRUE, last_message_at = ? WHERE id = ?
                """, Timestamp.valueOf(now.minusDays(10)), old);
        var inbox = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app());
        var today = now.toLocalDate();

        var recent = new InboxFilter(InboxTab.MINE, null, null, null, null, false, ana, false, true,
                today.minusDays(1), today.plusDays(1), null, null);
        assertEquals(List.of(unread), inbox.search(company, ana, recent, now, 0, 20).content().stream()
                .map(c -> c.id()).toList());
        assertEquals(1L, inbox.countByTab(company, ana, recent, now).get(InboxTab.MINE));
        var groups = new InboxFilter(null, null, null, null, null, false, null, true, true, null,
                today.minusDays(10), null, null);
        assertEquals(List.of(old), inbox.search(company, ana, groups, now, 0, 20).content().stream()
                .map(c -> c.id()).toList());
    }

    @Test
    void anotacaoNaoViraMensagem_eFicaNaEmpresa() {
        UUID id = conversation("OPEN", "HUMAN", ana, null);
        var notes = new ConversationNoteRepositoryImpl(RealSchemaDatabase.app());
        var note = new ConversationNoteRepositoryImpl.Note(UUID.randomUUID(), "Prefere manhã", ana, "Ana",
                LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        notes.add(company, id, note);

        assertEquals(List.of(note), notes.findRecent(company, id, 10));
        assertEquals(0, RealSchemaDatabase.admin().queryForObject(
                "SELECT COUNT(*) FROM omnichannel_messages WHERE conversation_id = ?", Integer.class, id));
        assertTrue(find("manhã", true).isEmpty());

        TenantContext.setCompanyId(other);
        assertTrue(notes.findRecent(company, id, 10).isEmpty());
        notes.delete(company, note.id());
        TenantContext.setCompanyId(company);
        assertEquals(1, notes.findRecent(company, id, 10).size());
        notes.delete(company, note.id());
        assertTrue(notes.findRecent(company, id, 10).isEmpty());
    }

    @Test
    void atalhos_saoUnicosPorEmpresa() {
        var replies = new QuickReplyRepositoryImpl(RealSchemaDatabase.app());
        var pix = new com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyResponse(
                UUID.randomUUID(), "pix", "Chave");
        replies.add(company, pix);
        var again = new com.becommerce.crm.communication.omnichannel.application.dto.QuickReplyResponse(
                UUID.randomUUID(), "pix", "Outra");
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.DuplicateKeyException.class,
                () -> replies.add(company, again));
        assertEquals(List.of(pix), replies.findAll(company));

        TenantContext.setCompanyId(other);
        assertTrue(replies.findAll(company).isEmpty());
        replies.add(other, again);
        assertEquals(1, replies.findAll(other).size());
    }

    @Test
    void prazos_politicaRelogioEPrimeiraResposta() {
        LocalDateTime now = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        var sla = new SlaRepositoryImpl(RealSchemaDatabase.app());
        var tickets = new TicketRepositoryImpl(RealSchemaDatabase.app());
        UUID id = conversation("OPEN", "AUTOMATIC", null, null);
        tickets.openIfNone(company, id, now.minusHours(1));

        var policy = new com.becommerce.crm.communication.omnichannel.domain.SlaPolicy(null, true, 5, 15, null, null,
                true, java.time.LocalTime.of(8, 0), java.time.LocalTime.of(18, 30),
                java.util.EnumSet.of(java.time.DayOfWeek.MONDAY, java.time.DayOfWeek.FRIDAY), false);
        sla.savePolicy(company, policy, now.minusDays(2));
        sla.savePolicy(company, policy, now);
        assertEquals(List.of(policy), sla.findPolicies(company));
        assertEquals(now.minusDays(2), sla.activeSince(company).orElseThrow());
        assertEquals(List.of(company), RealSchemaDatabase.app().query(
                "SELECT company_id FROM app.omnichannel_sla_companies() WHERE company_id = '" + company + "'",
                (rs, n) -> rs.getObject(1, UUID.class)));

        var ticket = sla.findOpenTicket(company, id, now).orElseThrow();
        assertTrue(ticket.withAssistant());
        var after = new com.becommerce.crm.communication.omnichannel.domain.SlaClock(ticket.clock().openedAt(), null,
                now, 60, new com.becommerce.crm.communication.omnichannel.domain.SlaClock.Deadlines(
                        now.plusMinutes(5), now.plusMinutes(15), null, null), 1, 0);
        assertTrue(sla.saveClock(company, ticket.id(), ticket.clock(), after));
        // Outra instância, com a leitura antiga, não grava nem avisa de novo.
        assertEquals(false, sla.saveClock(company, ticket.id(), ticket.clock(), after));
        assertEquals(after, sla.findOpenTicket(company, id, now).orElseThrow().clock());

        tickets.markFirstResponse(company, id, now);
        tickets.markFirstResponse(company, id, now.plusHours(1));
        var row = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app())
                .findById(company, id, now).orElseThrow();
        assertEquals(now, row.sla().firstRespondedAt());
        assertTrue(row.sla().paused());

        TenantContext.setCompanyId(other);
        assertTrue(sla.findPolicies(company).isEmpty());
        assertTrue(sla.findOpenTickets(company, now).isEmpty());
    }

    @Test
    void janela24h_soNoCanalOficial_eFiltro() {
        LocalDateTime now = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        UUID qrCode = conversation("OPEN", "AUTOMATIC", null, null);
        message(qrCode, "oi", now.minusHours(1));
        channel = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)
                VALUES (?, ?, 'WHATSAPP', 'META_CLOUD', 'Oficial', ?)
                """, channel, company, channel.toString());
        UUID open = conversation("OPEN", "AUTOMATIC", null, null);
        message(open, "oi", now.minusHours(5));
        UUID closing = conversation("OPEN", "AUTOMATIC", null, null);
        message(closing, "oi", now.minusHours(23));
        UUID closed = conversation("OPEN", "AUTOMATIC", null, null);
        message(closed, "oi", now.minusHours(24));
        UUID never = conversation("OPEN", "AUTOMATIC", null, null);

        var inbox = new OmnichannelInboxQueryRepositoryImpl(RealSchemaDatabase.app());
        assertEquals(null, inbox.findById(company, qrCode, now).orElseThrow().window());
        assertEquals(now.plusHours(19), inbox.findById(company, open, now).orElseThrow().window().expiresAt());
        assertEquals(null, inbox.findById(company, never, now).orElseThrow().window().expiresAt());

        java.util.function.Function<com.becommerce.crm.communication.omnichannel.application.dto.WindowFilter,
                java.util.Set<UUID>> ids = window -> inbox.search(company, ana, new InboxFilter(null, null, null, null,
                        null, false, null, null, false, null, null, window, null), now, 0, 20).content().stream()
                .map(r -> r.id()).collect(java.util.stream.Collectors.toSet());
        assertEquals(java.util.Set.of(open, closing),
                ids.apply(com.becommerce.crm.communication.omnichannel.application.dto.WindowFilter.OPEN));
        assertEquals(java.util.Set.of(closing),
                ids.apply(com.becommerce.crm.communication.omnichannel.application.dto.WindowFilter.CLOSING));
        assertEquals(java.util.Set.of(closed, never),
                ids.apply(com.becommerce.crm.communication.omnichannel.application.dto.WindowFilter.CLOSED));

        var lastInbound = new LastInboundRepositoryImpl(RealSchemaDatabase.app());
        assertEquals(now.minusHours(5), lastInbound.findByConversation(company, open).orElseThrow());
        assertTrue(lastInbound.findByConversation(company, never).isEmpty());
        RealSchemaDatabase.admin().update("UPDATE omnichannel_conversations SET external_phone = '551199998888'"
                + " WHERE id = ?", open);
        assertEquals(now.minusHours(5), lastInbound.findByPhone(company, channel, "+55 11 9 9999-8888").orElseThrow());
    }

    @Test
    void programadas_soUmProcessoAvanca_eIsolamento() {
        LocalDateTime at = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).minusMinutes(1);
        var repo = new ScheduledMessageRepositoryImpl(RealSchemaDatabase.app());
        UUID id = conversation("OPEN", "AUTOMATIC", null, null);
        var schedule = new com.becommerce.crm.communication.omnichannel.domain.SendSchedule(at,
                com.becommerce.crm.communication.omnichannel.domain.SendSchedule.Recurrence.DAILY,
                com.becommerce.crm.communication.omnichannel.domain.SendSchedule.HolidayRule.NEXT_WORKDAY);
        var active = com.becommerce.crm.communication.omnichannel.application.port.output
                .ScheduledMessageRepository.Status.ACTIVE;
        var scheduled = new com.becommerce.crm.communication.omnichannel.application.port.output
                .ScheduledMessageRepository.Scheduled(UUID.randomUUID(), id, "Oi", schedule, 0, at, active, null,
                ana, "Ana");
        repo.insert(company, scheduled);
        assertEquals(List.of(scheduled), repo.findVisible(company, id));
        assertEquals(1, RealSchemaDatabase.app().query(
                "SELECT id FROM app.omnichannel_due_schedules(:now, 1000) WHERE id = :id",
                java.util.Map.of("now", at.plusMinutes(1), "id", scheduled.id()), (rs, n) -> 1).size());

        var next = new com.becommerce.crm.communication.omnichannel.domain.SendSchedule.Run(1, at.plusDays(1));
        assertTrue(repo.advance(company, scheduled, next, active, null, at));
        assertEquals(false, repo.advance(company, scheduled, next, active, null, at));
        assertEquals(at.plusDays(1), repo.find(company, scheduled.id()).orElseThrow().nextRunAt());

        TenantContext.setCompanyId(other);
        assertTrue(repo.find(company, scheduled.id()).isEmpty());
        TenantContext.setCompanyId(company);
        assertTrue(repo.cancel(company, id, scheduled.id()));
        assertTrue(repo.findVisible(company, id).isEmpty());
    }
}
