package com.becommerce.crm.automation.workflow.infrastructure.scheduler;

import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository;
import com.becommerce.crm.automation.workflow.application.port.output.AiEmailFollowUpRepository.FollowUp;
import com.becommerce.crm.automation.workflow.application.service.AiEmailFollowUpService;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiEmailFollowUpScannerTest {

    /** Guarda as tarefas sem rodar: o teste decide quando a rodada "termina". */
    static class HeldExecutor extends AbstractExecutorService {
        final List<Runnable> tasks = new ArrayList<>();

        @Override public void execute(Runnable command) { tasks.add(command); }
        @Override public void shutdown() { }
        @Override public List<Runnable> shutdownNow() { return List.of(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return true; }
    }

    private final AiEmailFollowUpRepository repo = mock(AiEmailFollowUpRepository.class);
    private final AiEmailFollowUpService service = mock(AiEmailFollowUpService.class);
    private final HeldExecutor executor = new HeldExecutor();
    private final AiEmailFollowUpScanner scanner = new AiEmailFollowUpScanner(repo, service, executor);
    private final UUID companyId = UUID.randomUUID();

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private FollowUp due() {
        return new FollowUp(UUID.randomUUID(), companyId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), "Retomar", 0, 2, 72, LocalDateTime.now(), null, 0, "ATIVO", null);
    }

    @Test
    void scheduledMethodOnlySubmitsTheRoundToItsOwnExecutor() {
        scanner.run();

        assertThat(executor.tasks).hasSize(1);
        verify(repo, never()).dueCompanies();
    }

    @Test
    void skipsTheRoundWhileThePreviousOneIsStillRunning() {
        when(repo.dueCompanies()).thenReturn(List.of());

        scanner.run();
        scanner.run();
        assertThat(executor.tasks).hasSize(1);

        executor.tasks.get(0).run();
        scanner.run();
        assertThat(executor.tasks).hasSize(2);
    }

    @Test
    void roundProcessesEachDueFollowUpUnderTheCompanyTenantAndSurvivesFailures() {
        FollowUp a = due();
        FollowUp b = due();
        when(repo.dueCompanies()).thenReturn(List.of(companyId));
        when(repo.due(companyId, AiEmailFollowUpScanner.PER_COMPANY)).thenReturn(List.of(a, b));
        when(service.process(a)).thenThrow(new IllegalStateException("boom"));

        scanner.run();
        executor.tasks.get(0).run();

        verify(service).process(a);
        verify(service).process(b);
        verify(service, times(2)).process(any());
        assertThat(TenantContext.getCompanyId()).isNull();
    }
}
