package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Card;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.Change;
import com.becommerce.crm.automation.ai.application.assistant.AssistantReportService.Period;
import com.becommerce.crm.automation.ai.application.assistant.AssistantReportService.Window;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.Setup;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.StageDeals;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.TaskMember;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.Waiting;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.AskedQuestion;
import com.becommerce.crm.automation.ai.application.port.output.AssistantStoreRepository.DismissKind;
import com.becommerce.crm.automation.ai.domain.AiConversationNotFoundException;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Regras das abas do Assistente da conta. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AssistantTabsTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 16, 15, 0);

    private final UUID company = UUID.randomUUID();
    private final UUID user = UUID.randomUUID();
    private final Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @Mock AssistantMetricsRepository metrics;
    @Mock AssistantStoreRepository store;

    private AssistantTodayService today;
    private AssistantReportService reports;

    @BeforeEach
    void setUp() {
        today = new AssistantTodayService(metrics, store, clock);
        reports = new AssistantReportService(metrics, store, clock);
        when(metrics.setup(company)).thenReturn(new Setup(false, true, true, true, false));
        when(metrics.waiting(any(), any())).thenReturn(new Waiting(0, null, null));
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private AssistantAccess access(String... permissions) {
        return AssistantAccess.of(currentUser(List.of("AGENT"), List.of(permissions)));
    }

    private CurrentUser currentUser(List<String> roles, List<String> permissions) {
        return new CurrentUser(user, "a@b.c", company, company, roles, permissions, "sub", null, "keycloak",
                "Ana", "AGENT");
    }

    @Test
    void crmAdminVeTudoSemPrecisarDePermissao() {
        AssistantAccess admin = AssistantAccess.of(currentUser(List.of("CRM_ADMIN"), List.of()));
        assertTrue(admin.tasks() && admin.conversations() && admin.allConversations() && admin.deals()
                && admin.manage());
        assertFalse(access("omnichannel:read").allConversations());
    }

    @Test
    void semPermissaoNaoConsultaNemMostraNada() {
        var result = today.today(access());

        assertTrue(result.cards().isEmpty());
        assertTrue(result.changes().isEmpty());
        assertEquals(5, result.steps().size());
        verify(metrics, never()).waiting(any(), any());
        verify(metrics, never()).dealsByStage(any(), any());
        assertNull(TenantContext.getCompanyId());
    }

    @Test
    void filaComparaAEsperaComAMediana() {
        UUID conversation = UUID.randomUUID();
        when(metrics.waiting(any(), any())).thenReturn(new Waiting(3, NOW.minusHours(2), conversation));
        when(metrics.medianFirstResponse(any(), any(), any())).thenReturn(30.0);

        Card card = today.today(access("omnichannel:read")).cards().getFirst();

        assertEquals("3 clientes esperando resposta", card.title());
        assertEquals("A espera mais antiga é de 2 horas. A mediana dos últimos 30 dias é de 30 minutos: "
                + "esta espera está acima do normal.", card.description());
        assertEquals("/inbox?conversation=" + conversation, card.actionRoute());
    }

    @Test
    void cartaoEscondidoNaoVolta() {
        when(store.hiddenKeys(eq(company), eq(user), any())).thenReturn(Set.of("WAITING_QUEUE", "STALE_DEALS"));
        assertTrue(today.today(access("omnichannel:read", "opportunity:read")).cards().isEmpty());
    }

    @Test
    void mudancasTrazemPorcentagemESentido() {
        LocalDateTime from = NOW.minusDays(7);
        LocalDateTime before = NOW.minusDays(14);
        when(metrics.ticketsOpened(any(), eq(from), eq(NOW))).thenReturn(12L);
        when(metrics.ticketsOpened(any(), eq(before), eq(from))).thenReturn(10L);
        when(metrics.answeredCustomers(any(), eq(from), eq(NOW))).thenReturn(5L);
        when(metrics.medianFirstResponse(any(), eq(from), eq(NOW))).thenReturn(45.0);
        when(metrics.medianFirstResponse(any(), eq(before), eq(from))).thenReturn(30.0);

        List<Change> changes = today.today(access("omnichannel:read")).changes();

        assertEquals(List.of(new Change("CHANGE_TICKETS", "Atendimentos subiram 20%", 20, true),
                new Change("CHANGE_RESPONSE_TIME", "Tempo até a primeira resposta subiu 50%", 50, false)), changes);
    }

    @Test
    void prazoDeCadaDescarte() {
        today.dismiss(access(), "WAITING_QUEUE", DismissKind.SNOOZE);
        today.dismiss(access(), "STALE_DEALS", DismissKind.MUTE);
        today.dismiss(access(), "CHANGE_TICKETS", DismissKind.DISMISS);

        verify(store).dismiss(company, user, "WAITING_QUEUE", DismissKind.SNOOZE, NOW.plusHours(24));
        verify(store).dismiss(company, user, "STALE_DEALS", DismissKind.MUTE, null);
        verify(store).dismiss(company, user, "CHANGE_TICKETS", DismissKind.DISMISS, NOW.plusDays(7));
    }

    @Test
    void sugestoesSoComSinalSuficiente() {
        when(metrics.openQuestions(any(), any(), any(), anyInt())).thenReturn(List.of());
        when(metrics.quietCustomers(any(), any())).thenReturn(9L, 10L);
        AssistantAccess access = access("omnichannel:read", "campaign:create", "ai:agent-config");

        assertTrue(today.growth(access).isEmpty());
        assertEquals("GROW_QUIET_CUSTOMERS", today.growth(access).getFirst().key());
    }

    @Test
    void janelasDoRelatorio() {
        Window week = AssistantReportService.window(Period.WEEK, 0, NOW);
        assertEquals(LocalDate.of(2026, 12, 10), week.firstDay());
        assertEquals(LocalDate.of(2026, 12, 16), week.lastDay());
        assertEquals(NOW, week.to());
        assertEquals(NOW.minusDays(7), week.previousTo());

        Window lastWeek = AssistantReportService.window(Period.WEEK, 1, NOW);
        assertEquals(LocalDate.of(2026, 12, 9), lastWeek.lastDay());
        assertEquals(LocalDateTime.of(2026, 12, 10, 0, 0), lastWeek.to());

        Window november = AssistantReportService.window(Period.MONTH, 1, NOW);
        assertEquals(LocalDate.of(2026, 11, 1), november.firstDay());
        assertEquals(LocalDate.of(2026, 11, 30), november.lastDay());
        assertEquals(LocalDateTime.of(2026, 10, 1, 0, 0), november.previousFrom());
        assertEquals(LocalDateTime.of(2026, 11, 1, 0, 0), november.previousTo());
    }

    @Test
    void relatorioOmiteOsBlocosSemPermissao() {
        when(metrics.dealsByStage(any(), any())).thenReturn(List.of(
                new StageDeals("Vendas", "Novo", 2, BigDecimal.TEN, 1, BigDecimal.ONE)));

        var report = reports.report(access("opportunity:read"), Period.WEEK, 0);

        assertNull(report.answered());
        assertNull(report.agent());
        assertNull(report.openQuestions());
        assertEquals(0L, report.resumedDeals());
        assertEquals(1, report.deals().size());
    }

    @Test
    void perguntaComArquivoMostraSoOTexto() {
        assertEquals("Resuma", question("Resuma\n\n[Arquivo: laudo.pdf]\nconteúdo sigiloso"));
        assertEquals("Arquivo: laudo.pdf", question("[Arquivo: laudo.pdf]\nconteúdo"));
        assertEquals("Oi", question("Oi"));
    }

    private static String question(String text) {
        return AssistantReportService.withoutFile(
                new AskedQuestion(null, null, text, NOW, false, null)).question();
    }

    @Test
    void naoAvaliaRespostaDeOutraPessoa() {
        assertThrows(AiConversationNotFoundException.class,
                () -> reports.feedback(access(), UUID.randomUUID(), "DISLIKE"));
    }

    @Test
    void resumoDeTarefasRespeitaOTeto() {
        when(metrics.tasksByMember(any(), any())).thenReturn(List.of(
                new TaskMember("Ana", 400, 10, 5), new TaskMember(null, 200, 3, 0)));

        var summary = new AssistantQueryService(metrics, clock).taskSummary(access("task:read"));

        assertEquals(500, summary.open());
        assertTrue(summary.capped());
        assertEquals(13, summary.overdue());
    }
}
