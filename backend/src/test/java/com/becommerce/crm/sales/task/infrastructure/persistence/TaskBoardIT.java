package com.becommerce.crm.sales.task.infrastructure.persistence;

import com.becommerce.crm.sales.task.application.dto.TaskBoardFilter;
import com.becommerce.crm.sales.task.application.dto.TaskBoardResponse.Counts;
import com.becommerce.crm.sales.task.domain.TaskBucket;
import com.becommerce.crm.sales.task.domain.TaskType;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Listas de atividades no esquema real: limites de data, filtros e isolamento. */
@Testcontainers
class TaskBoardIT {

    private static final TaskBoardFilter ALL = new TaskBoardFilter(null, null, null);
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 10, 15, 0);

    private UUID company;
    private UUID ana;
    private UUID bruno;
    private TaskBoardRepositoryImpl board;

    @BeforeAll
    static void database() {
        RealSchemaDatabase.start();
    }

    @BeforeEach
    void data() {
        company = RealSchemaDatabase.company("Empresa A");
        ana = RealSchemaDatabase.user(company, "Ana", "ACTIVE", "ACTIVE");
        bruno = RealSchemaDatabase.user(company, "Bruno", "ACTIVE", "ACTIVE");
        TenantContext.setCompanyId(company);
        board = new TaskBoardRepositoryImpl(RealSchemaDatabase.app());
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private UUID task(LocalDateTime dueAt, String status, UUID assignee, UUID creator) {
        UUID id = UUID.randomUUID();
        RealSchemaDatabase.admin().update("""
                INSERT INTO tasks (id, company_id, title, due_at, status, assignee_id, created_by)
                VALUES (?, ?, 'Ligar', ?, ?, ?, ?)
                """, id, company, dueAt == null ? null : Timestamp.valueOf(dueAt), status, assignee, creator);
        return id;
    }

    private List<UUID> ids(TaskBoardFilter filter, TaskBucket bucket) {
        return board.find(company, filter, bucket, now, 50, 0).stream().map(item -> item.id()).toList();
    }

    @Test
    void cadaAtividadeAbertaFicaEmUmaListaSo_eOsContadoresBatem() {
        UUID late = task(now.minusSeconds(1), "PENDING", ana, ana);
        UUID justNow = task(now, "IN_PROGRESS", ana, ana);
        UUID lastMinute = task(now.toLocalDate().atTime(23, 59, 59), "PENDING", ana, ana);
        UUID midnight = task(now.toLocalDate().plusDays(1).atStartOfDay(), "PENDING", ana, ana);
        UUID noDate = task(null, "PENDING", ana, ana);
        UUID done = task(now.minusDays(1), "COMPLETED", ana, ana);
        task(now.minusDays(1), "CANCELLED", ana, ana);

        assertEquals(List.of(late), ids(ALL, TaskBucket.OVERDUE));
        assertEquals(List.of(justNow, lastMinute), ids(ALL, TaskBucket.TODAY));
        assertEquals(List.of(midnight, noDate), ids(ALL, TaskBucket.UPCOMING));
        assertEquals(List.of(done), ids(ALL, TaskBucket.DONE));
        assertEquals(new Counts(1, 2, 2), board.count(company, ALL, now));
    }

    @Test
    void minhas_responsavel_eTipo() {
        UUID mine = task(now, "PENDING", ana, bruno);
        UUID createdByMe = task(now.plusHours(1), "PENDING", null, ana);
        UUID delegated = task(now.plusHours(2), "PENDING", bruno, ana);
        RealSchemaDatabase.admin().update("UPDATE tasks SET type = 'CALL' WHERE id = ?", delegated);

        assertEquals(List.of(mine, createdByMe), ids(new TaskBoardFilter(ana, null, null), TaskBucket.TODAY));
        assertEquals(List.of(delegated), ids(new TaskBoardFilter(null, bruno, null), TaskBucket.TODAY));
        assertEquals(List.of(delegated), ids(new TaskBoardFilter(null, null, TaskType.CALL), TaskBucket.TODAY));
        assertEquals(new Counts(0, 1, 0), board.count(company, new TaskBoardFilter(null, null, TaskType.CALL), now));
        // Tarefa criada sem tipo recebe o padrão.
        assertEquals(TaskType.INTERNAL, board.find(company, ALL, TaskBucket.TODAY, now, 1, 0).get(0).type());

        var members = board.members(company, now);
        assertEquals(3, members.size());
        assertTrue(members.stream().anyMatch(m -> bruno.equals(m.userId()) && "Bruno".equals(m.name())
                && m.today() == 1));
    }

    @Test
    void visaoDoTime_eIsolamento() {
        task(now, "PENDING", ana, ana);
        assertEquals(0, board.waitingCustomers(company, now));
        assertEquals(0, board.stalledDeals(company, now));
        assertFalse(board.conversationExists(company, UUID.randomUUID()));
        board.timezone(company);

        TenantContext.setCompanyId(RealSchemaDatabase.company("Empresa B"));
        assertTrue(ids(ALL, TaskBucket.TODAY).isEmpty());
        assertTrue(board.members(company, now).isEmpty());
    }
}
