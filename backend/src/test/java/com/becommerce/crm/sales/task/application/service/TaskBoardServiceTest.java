package com.becommerce.crm.sales.task.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.sales.task.application.dto.TaskBoardFilter;
import com.becommerce.crm.sales.task.application.port.out.TaskBoardRepository;
import com.becommerce.crm.sales.task.application.port.out.TaskRepository;
import com.becommerce.crm.sales.task.domain.Task;
import com.becommerce.crm.sales.task.domain.TaskBucket;
import com.becommerce.crm.sales.task.domain.exception.TaskValidationException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskBoardServiceTest {

    private final TaskBoardRepository board = mock(TaskBoardRepository.class);
    private final TaskRepository tasks = mock(TaskRepository.class);
    private final InboxAgentRepository people = mock(InboxAgentRepository.class);
    /** 02:30 UTC do dia 11: ainda é dia 10 em São Paulo e em Manaus. */
    private final TaskBoardService service = new TaskBoardService(board, tasks, people,
            Clock.fixed(Instant.parse("2026-12-11T02:30:00Z"), ZoneOffset.UTC));
    private final UUID company = UUID.randomUUID();
    private final TaskBoardFilter all = new TaskBoardFilter(null, null, null);

    @Test
    void hojeUsaOFusoDaEmpresa() {
        when(board.timezone(company)).thenReturn("America/Manaus", "fuso-invalido", null);
        service.board(company, all, TaskBucket.TODAY, 2, 50);
        verify(board).find(company, all, TaskBucket.TODAY, LocalDateTime.of(2026, 12, 10, 22, 30), 50, 100);

        service.board(company, all, TaskBucket.TODAY, 0, 50);
        service.board(company, all, TaskBucket.TODAY, 0, 50);
        verify(board, org.mockito.Mockito.times(2))
                .find(company, all, TaskBucket.TODAY, LocalDateTime.of(2026, 12, 10, 23, 30), 50, 0);
    }

    @Test
    void semPermissao_visaoDoTimeNaoTrazConversasNemOportunidades() {
        when(board.members(any(), any())).thenReturn(List.of());
        var summary = service.summary(company, false, false);
        assertNull(summary.waitingCustomers());
        assertNull(summary.stalledDeals());
        verify(board, never()).waitingCustomers(any(), any());
        verify(board, never()).stalledDeals(any(), any());

        when(board.waitingCustomers(any(), any())).thenReturn(3L);
        assertEquals(3L, service.summary(company, true, false).waitingCustomers());
    }

    @Test
    void responsavelPrecisaSerDaEquipe_menosSeNaoMudou() {
        UUID ana = UUID.randomUUID();
        UUID former = UUID.randomUUID();
        when(people.findActive(company, ana)).thenReturn(Optional.of(new AgentOption(ana, "Ana")));
        assertDoesNotThrow(() -> service.checkLinks(company, null, ana, null));
        assertThrows(TaskValidationException.class, () -> service.checkLinks(company, null, former, null));

        Task task = Task.create(company, null, null, "Ligar", null, former, null, null, ana);
        when(tasks.findById(task.getId())).thenReturn(Optional.of(task));
        assertDoesNotThrow(() -> service.checkLinks(company, task.getId(), former, null));
    }

    @Test
    void conversaDeOutraEmpresa_eRecusada() {
        assertThrows(TaskValidationException.class,
                () -> service.checkLinks(company, null, null, UUID.randomUUID()));
    }
}
