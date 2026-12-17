package com.becommerce.crm.automation.ai.application.assistant;

import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.TaskLine;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.TaskSummary;
import com.becommerce.crm.automation.ai.application.assistant.AssistantDtos.WaitingSummary;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.StaleDeal;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.TaskItem;
import com.becommerce.crm.automation.ai.application.port.output.AssistantMetricsRepository.TaskMember;
import com.becommerce.crm.shared.tenant.context.TenantContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Contagens que o assistente usa para responder no chat, com a visibilidade da pessoa. */
@Service
public class AssistantQueryService {

    /** Teto da contagem de tarefas abertas. */
    public static final int TASK_CAP = 500;
    static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    private static final int LIST_LIMIT = 50;

    private final AssistantMetricsRepository metrics;
    private final Clock clock;

    @Autowired
    public AssistantQueryService(AssistantMetricsRepository metrics) {
        this(metrics, Clock.system(ZONE));
    }

    AssistantQueryService(AssistantMetricsRepository metrics, Clock clock) {
        this.metrics = metrics;
        this.clock = clock;
    }

    public TaskSummary taskSummary(AssistantAccess access) {
        return inTenant(access.companyId(), () -> {
            List<TaskMember> team = metrics.tasksByMember(access.companyId(), companyNow(access.companyId()));
            long open = team.stream().mapToLong(TaskMember::open).sum();
            return new TaskSummary(Math.min(open, TASK_CAP), open > TASK_CAP,
                    team.stream().mapToLong(TaskMember::overdue).sum(),
                    team.stream().mapToLong(TaskMember::prioritized).sum(), team);
        });
    }

    public List<TaskLine> openTasks(AssistantAccess access, boolean onlyOverdue) {
        return inTenant(access.companyId(), () -> {
            LocalDateTime now = companyNow(access.companyId());
            return metrics.openTasks(access.companyId(), now, onlyOverdue, LIST_LIMIT).stream()
                    .map(task -> line(task, now)).toList();
        });
    }

    public WaitingSummary waiting(AssistantAccess access) {
        return inTenant(access.companyId(), () -> {
            LocalDateTime now = LocalDateTime.now(clock.withZone(ZONE));
            return new WaitingSummary(metrics.waiting(access, now).count(), metrics.waitingByAssignee(access, now),
                    metrics.waitingList(access, now, LIST_LIMIT));
        });
    }

    public List<StaleDeal> staleDeals(AssistantAccess access) {
        return inTenant(access.companyId(), () -> metrics.staleDeals(access.companyId(),
                LocalDateTime.now(clock.withZone(ZONE)), LIST_LIMIT));
    }

    private static TaskLine line(TaskItem task, LocalDateTime now) {
        long late = task.dueAt() != null && task.dueAt().isBefore(now)
                ? ChronoUnit.DAYS.between(task.dueAt(), now) : 0;
        return new TaskLine(task.title(), task.assignee(), task.customer(), task.createdAt().toLocalDate(),
                task.dueAt(), late, task.prioritized());
    }

    /** O prazo da tarefa é o relógio da empresa, como na tela de Tarefas. */
    private LocalDateTime companyNow(UUID companyId) {
        return LocalDateTime.now(clock.withZone(zoneOf(metrics.timezone(companyId))));
    }

    private static ZoneId zoneOf(String configured) {
        if (configured == null) {
            return ZONE;
        }
        try {
            return ZoneId.of(configured);
        } catch (DateTimeException e) {
            return ZONE;
        }
    }

    /** Roda com a empresa ativa e devolve o contexto que havia antes (o chat chama isto já dentro de um). */
    static <T> T inTenant(UUID companyId, Supplier<T> action) {
        UUID previous = TenantContext.getCompanyId();
        try {
            TenantContext.setCompanyId(companyId);
            return action.get();
        } finally {
            if (previous == null) {
                TenantContext.clear();
            } else {
                TenantContext.setCompanyId(previous);
            }
        }
    }
}
