package com.becommerce.crm.sales.task.application.service;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.communication.omnichannel.application.port.output.InboxAgentRepository;
import com.becommerce.crm.sales.task.application.dto.TaskBoardFilter;
import com.becommerce.crm.sales.task.application.dto.TaskBoardResponse;
import com.becommerce.crm.sales.task.application.dto.TaskSummaryResponse;
import com.becommerce.crm.sales.task.application.port.out.TaskBoardRepository;
import com.becommerce.crm.sales.task.application.port.out.TaskRepository;
import com.becommerce.crm.sales.task.domain.Task;
import com.becommerce.crm.sales.task.domain.TaskBucket;
import com.becommerce.crm.sales.task.domain.exception.TaskValidationException;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Tela de atividades: listas por prazo, contadores e visão do time. */
@Service
public class TaskBoardService {

    private static final ZoneId DEFAULT_ZONE = ZoneId.of("America/Sao_Paulo");
    /** Mesmo limite do painel comercial. */
    private static final int STALE_DAYS = 7;

    private final TaskBoardRepository board;
    private final TaskRepository tasks;
    private final InboxAgentRepository people;
    private final Clock clock;

    @Autowired
    public TaskBoardService(TaskBoardRepository board, TaskRepository tasks, InboxAgentRepository people) {
        this(board, tasks, people, Clock.systemUTC());
    }

    TaskBoardService(TaskBoardRepository board, TaskRepository tasks, InboxAgentRepository people, Clock clock) {
        this.board = board;
        this.tasks = tasks;
        this.people = people;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TaskBoardResponse board(UUID companyId, TaskBoardFilter filter, TaskBucket bucket, int page, int pageSize) {
        return inTenant(companyId, () -> {
            LocalDateTime now = now(companyId);
            return new TaskBoardResponse(board.count(companyId, filter, now),
                    board.find(companyId, filter, bucket, now, pageSize, page * pageSize));
        });
    }

    @Transactional(readOnly = true)
    public TaskSummaryResponse summary(UUID companyId, boolean conversations, boolean opportunities) {
        return inTenant(companyId, () -> {
            LocalDateTime now = now(companyId);
            return new TaskSummaryResponse(board.members(companyId, now),
                    conversations ? board.waitingCustomers(companyId, LocalDateTime.now(clock.withZone(DEFAULT_ZONE)))
                            : null,
                    opportunities ? board.stalledDeals(companyId, now.minusDays(STALE_DAYS)) : null);
        });
    }

    @Transactional(readOnly = true)
    public List<AgentOption> assignees(UUID companyId) {
        return inTenant(companyId, () -> people.findActive(companyId));
    }

    /** Confere responsável e conversa vindos da tela. Responsável que não mudou não é conferido. */
    @Transactional(readOnly = true)
    public void checkLinks(UUID companyId, UUID taskId, UUID assigneeId, UUID conversationId) {
        inTenant(companyId, () -> {
            UUID current = taskId == null ? null : tasks.findById(taskId).map(Task::getAssigneeId).orElse(null);
            if (assigneeId != null && !assigneeId.equals(current)
                    && people.findActive(companyId, assigneeId).isEmpty()) {
                throw new TaskValidationException("Responsável não encontrado na equipe.");
            }
            if (conversationId != null && !board.conversationExists(companyId, conversationId)) {
                throw new TaskValidationException("Conversa não encontrada.");
            }
            return null;
        });
    }

    /** O prazo é o horário do relógio de quem criou, então "hoje" é o dia no fuso da empresa. */
    private LocalDateTime now(UUID companyId) {
        ZoneId zone = DEFAULT_ZONE;
        String configured = board.timezone(companyId);
        if (configured != null) {
            try {
                zone = ZoneId.of(configured);
            } catch (DateTimeException e) {
                // Fuso inválido no cadastro: fica o padrão.
                zone = DEFAULT_ZONE;
            }
        }
        return LocalDateTime.now(clock.withZone(zone));
    }

    private static <T> T inTenant(UUID companyId, Supplier<T> action) {
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            TenantContext.clear();
        }
    }
}
