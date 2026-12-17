package com.becommerce.crm.automation.ai.infrastructure.persistence;

import com.becommerce.crm.automation.ai.application.assistant.AssistantAccess;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.AgentActivity;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.TaskMember;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.DismissKind;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.QuestionFilter;
import com.becommerce.crm.shared.RealSchemaDatabase;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Consultas do Assistente da conta no esquema real: contagens, visibilidade e isolamento por empresa. */
@Testcontainers
class AccountAssistantIT {

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 16, 15, 0);
    private final LocalDateTime from = now.minusDays(7);

    private UUID company;
    private UUID ana;
    private UUID bruno;
    private UUID contact;
    private UUID channel;
    private AssistantMetricsJdbcRepository metrics;
    private AssistantStoreJdbcRepository store;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        bruno = RealSchemaDatabase.user(company, "Bruno", "ACTIVE", "ACTIVE");
        contact = UUID.randomUUID();
        channel = UUID.randomUUID();
        admin("INSERT INTO contacts (id, company_id, first_name, last_name, phone)"
                + " VALUES (?, ?, 'Maria', 'Souza', '(11) 99999-8888')", contact, company);
        admin("INSERT INTO omnichannel_channels (id, company_id, type, provider, name, external_id)"
                + " VALUES (?, ?, 'WHATSAPP', 'FAKE', 'WhatsApp', ?)", channel, company, channel.toString());
        TenantContext.setCompanyId(company);
        metrics = new AssistantMetricsJdbcRepository(RealSchemaDatabase.app());
        store = new AssistantStoreJdbcRepository(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private static void admin(String sql, Object... args) {
        RealSchemaDatabase.admin().update(sql, args);
    }

    private static Timestamp at(LocalDateTime time) {
        return time == null ? null : Timestamp.valueOf(time);
    }

    private AssistantAccess access(UUID user, boolean all) {
        return new AssistantAccess(company, user, true, true, all, true, true, true);
    }

    private UUID conversation(UUID assignee, LocalDateTime waitingSince) {
        UUID id = UUID.randomUUID();
        admin("INSERT INTO omnichannel_conversations (id, company_id, channel_id, contact_id, external_phone, status,"
                        + " assignee_id, waiting_since, last_message_at) VALUES (?, ?, ?, ?, ?, 'OPEN', ?, ?, ?)",
                id, company, channel, contact, "55" + Math.abs(id.hashCode()), assignee, at(waitingSince), at(now));
        return id;
    }

    private void message(UUID conversation, String origin, LocalDateTime time) {
        admin("INSERT INTO omnichannel_messages (company_id, conversation_id, channel_id, direction, body, status,"
                        + " client_message_id, origin, created_at) VALUES (?, ?, ?, ?, 'Bom dia', 'SENT', ?, ?, ?)",
                company, conversation, channel, "CONTACT".equals(origin) ? "INBOUND" : "OUTBOUND",
                UUID.randomUUID(), origin, at(time));
    }

    @Test
    void fila_respeitaQuemVe_eComecaPelaMaisAntiga() {
        conversation(bruno, now.minusHours(5));
        UUID mine = conversation(ana, now.minusHours(2));
        conversation(null, now.minusHours(1));
        conversation(ana, null);

        assertEquals(3, metrics.waiting(access(ana, true), now).count());
        var visible = metrics.waiting(access(ana, false), now);
        assertEquals(2, visible.count());
        assertEquals(mine, visible.oldestConversationId());
        assertEquals("Maria Souza", metrics.waitingList(access(ana, false), now, 10).getFirst().customer());
        assertEquals(3, metrics.waitingByAssignee(access(ana, true), now).size());
    }

    @Test
    void respondidos_contamUmaVez_eFluxoNaoConta() {
        UUID answered = conversation(ana, null);
        message(answered, "CONTACT", now.minusDays(2));
        message(answered, "AGENT", now.minusDays(2).plusMinutes(5));
        message(answered, "CONTACT", now.minusDays(1));
        message(answered, "AI", now.minusDays(1).plusMinutes(1));
        assertEquals(1, metrics.answeredCustomers(access(ana, true), from, now));
        assertEquals(new AgentActivity(1, 0, 0), metrics.agentActivity(access(ana, true), from, now));

        message(answered, "AGENT", now.minusHours(1));
        assertEquals(new AgentActivity(1, 0, 1), metrics.agentActivity(access(ana, true), from, now));
        assertEquals(0, metrics.answeredCustomers(access(ana, true), from.minusDays(7), from));
    }

    @Test
    void tarefas_priorizadaVencidaContaSoComoPriorizada() {
        task("MEDIUM", now.minusDays(3));
        task("HIGH", now.minusDays(3));
        task("LOW", null);

        assertEquals(List.of(new TaskMember("Ana", 3, 1, 1)), metrics.tasksByMember(company, now));
        assertEquals(1, metrics.openTasks(company, now, true, 10).size());
        assertEquals(3, metrics.openTasks(company, now, false, 10).size());
    }

    private void task(String priority, LocalDateTime dueAt) {
        admin("INSERT INTO tasks (id, company_id, title, due_at, status, priority, assignee_id, created_by)"
                        + " VALUES (gen_random_uuid(), ?, 'Ligar', ?, 'PENDING', ?, ?, ?)",
                company, at(dueAt), priority, ana, ana);
    }

    @Test
    void negocios_paradosPeloPrazo_eRetomados() {
        UUID pipeline = UUID.randomUUID();
        UUID stage = UUID.randomUUID();
        UUID noLimit = UUID.randomUUID();
        admin("INSERT INTO pipelines (id, company_id, name) VALUES (?, ?, 'Vendas')", pipeline, company);
        admin("INSERT INTO stages (id, pipeline_id, company_id, name, \"order\") VALUES (?, ?, ?, 'Novo', 1)",
                stage, pipeline, company);
        admin("INSERT INTO stages (id, pipeline_id, company_id, name, \"order\", stale_days)"
                + " VALUES (?, ?, ?, 'Espera', 2, 0)", noLimit, pipeline, company);
        UUID old = deal(pipeline, stage, now.minusDays(8));
        deal(pipeline, stage, now.minusDays(2));
        UUID moved = deal(pipeline, noLimit, now.minusDays(30));
        admin("INSERT INTO opportunity_events (company_id, opportunity_id, type, from_stage_id, to_stage_id,"
                + " created_at) VALUES (?, ?, 'STAGE', ?, ?, ?)", company, moved, stage, noLimit, at(now.minusDays(1)));

        var stages = metrics.dealsByStage(company, now);
        assertEquals(List.of(2L, 1L), stages.stream().map(s -> s.open()).toList());
        assertEquals(List.of(1L, 0L), stages.stream().map(s -> s.stale()).toList());
        assertEquals(old, metrics.staleDeals(company, now, 10).getFirst().id());
        assertEquals(1, metrics.resumedDeals(company, from, now));
    }

    private UUID deal(UUID pipeline, UUID stage, LocalDateTime since) {
        UUID id = UUID.randomUUID();
        admin("INSERT INTO opportunities (id, company_id, title, value, contact_id, pipeline_id, stage_id, created_at,"
                        + " stage_entered_at) VALUES (?, ?, 'Plano', 100, ?, ?, ?, ?, ?)",
                id, company, contact, pipeline, stage, at(since), at(since));
        return id;
    }

    @Test
    void demaisConsultasRodamNoEsquemaReal() {
        AssistantAccess access = access(ana, true);
        assertEquals(0, metrics.taughtAnswers(company, from, now));
        assertEquals(0, metrics.confirmedActions(company, from, now).tasks());
        assertTrue(metrics.openQuestions(company, from, now, 10).isEmpty());
        assertEquals(0, metrics.ticketsOpened(access, from, now));
        assertEquals(0, metrics.dealsCreated(company, from, now));
        assertEquals(0, metrics.dealsWon(company, from, now));
        assertEquals(0, metrics.tasksCompleted(company, from, now));
        assertEquals(0, metrics.quietCustomers(access, from));
        assertEquals(null, metrics.medianFirstResponse(access, from, now));
        assertTrue(metrics.setup(company).team());
        assertTrue(metrics.setup(company).contacts());
        assertFalse(metrics.setup(company).deals());
        assertTrue(store.sample(company, from, 10, 40).isEmpty());
    }

    @Test
    void descartes_saoDeCadaPessoa_eVencem() {
        store.dismiss(company, ana, "WAITING_QUEUE", DismissKind.SNOOZE, now.plusHours(24));
        store.dismiss(company, ana, "STALE_DEALS", DismissKind.MUTE, null);

        assertEquals(Set.of("WAITING_QUEUE", "STALE_DEALS"), store.hiddenKeys(company, ana, now));
        assertEquals(Set.of("STALE_DEALS"), store.hiddenKeys(company, ana, now.plusDays(2)));
        assertTrue(store.hiddenKeys(company, bruno, now).isEmpty());
    }

    @Test
    void perguntas_filtros_eAvaliacaoSoDaPropriaPessoa() {
        UUID chat = UUID.randomUUID();
        UUID answer = UUID.randomUUID();
        admin("INSERT INTO ai_conversations (id, company_id, user_id, title) VALUES (?, ?, ?, 'Oi')", chat, company, ana);
        admin("INSERT INTO ai_messages (company_id, conversation_id, role, content, created_at)"
                + " VALUES (?, ?, 'user', 'Qual a meta?', ?)", company, chat, at(now));
        admin("INSERT INTO ai_messages (id, company_id, conversation_id, role, content, unanswered, created_at)"
                + " VALUES (?, ?, ?, 'assistant', 'Não sei', TRUE, ?)", answer, company, chat, at(now.plusSeconds(3)));

        assertEquals(1, store.questions(company, ana, QuestionFilter.UNANSWERED, 10).size());
        assertTrue(store.questions(company, ana, QuestionFilter.DISLIKED, 10).isEmpty());
        assertTrue(store.questions(company, bruno, QuestionFilter.ALL, 10).isEmpty());
        assertFalse(store.feedback(company, bruno, answer, "DISLIKE"));
        assertTrue(store.feedback(company, ana, answer, "DISLIKE"));
        assertEquals(1, store.questions(company, ana, QuestionFilter.DISLIKED, 10).size());
        assertTrue(store.feedback(company, ana, answer, null));
    }

    @Test
    void leituraAntiga_aprovacaoEBusca_ficamNaEmpresa() {
        UUID consent = store.startConsent(company, ana, "Ana", "LGPD", "2026-12", 90, new BigDecimal("0.01"));
        store.addSuggestion(company, consent, "Tem estacionamento?", "Sim, gratuito no subsolo.");
        store.finishConsent(company, consent, "DONE", 4, null);
        UUID suggestion = store.pendingSuggestions(company).getFirst().id();
        assertTrue(store.decide(company, suggestion, ana, true).isPresent());
        assertTrue(store.decide(company, suggestion, ana, true).isEmpty());
        store.addKnowledge(company, ana, suggestion, "Tem estacionamento?", "Sim, gratuito no subsolo.");

        assertEquals(4, store.consents(company, 10).getFirst().conversationsRead());
        assertEquals(1, store.searchKnowledge(company, "o estacionamento é pago?", 5).size());
        assertTrue(store.searchKnowledge(company, "de o a", 5).isEmpty());

        TenantContext.setCompanyId(RealSchemaDatabase.company("Empresa B"));
        assertTrue(store.searchKnowledge(company, "estacionamento", 5).isEmpty());
        assertTrue(store.consents(company, 10).isEmpty());
    }
}
