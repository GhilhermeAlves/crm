package com.becommerce.crm.sales.task.web;

import com.becommerce.crm.communication.omnichannel.application.dto.AgentOption;
import com.becommerce.crm.sales.task.application.dto.CreateTaskRequest;
import com.becommerce.crm.sales.task.application.dto.TaskBoardFilter;
import com.becommerce.crm.sales.task.application.dto.TaskBoardResponse;
import com.becommerce.crm.sales.task.application.dto.TaskSummaryResponse;
import com.becommerce.crm.sales.task.application.service.TaskBoardService;
import com.becommerce.crm.sales.task.domain.TaskBucket;
import com.becommerce.crm.sales.task.domain.TaskType;
import com.becommerce.crm.sales.task.application.dto.TaskResponse;
import com.becommerce.crm.sales.task.application.dto.UpdateTaskRequest;
import com.becommerce.crm.sales.task.application.port.in.TaskUseCase;
import com.becommerce.crm.sales.task.domain.TaskStatus;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Tasks/Follow-up (Sprint 12). Crud scoped à empresa ativa; transições de
 * estado via POST /status/{status}. Relacionamentos (contact/opportunity)
 * opcionais e validados pelo serviço.
 */
@RestController
public class TaskController {

    private final TaskUseCase taskUseCase;
    private final TaskBoardService board;

    public TaskController(TaskUseCase taskUseCase, TaskBoardService board) {
        this.board = board;
        this.taskUseCase = taskUseCase;
    }

    @PostMapping("/api/v1/companies/{companyId}/tasks")
    @PreAuthorize("hasAuthority('task:create')")
    public ResponseEntity<TaskResponse> create(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @Valid @RequestBody CreateTaskRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        board.checkLinks(companyId, null, request.assigneeId(), request.conversationId());
        TaskResponse response = taskUseCase.create(companyId, request, principal.userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/api/v1/companies/{companyId}/tasks")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<List<TaskResponse>> list(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @RequestParam(required = false) TaskStatus status) {
        return ResponseEntity.ok(taskUseCase.listByCompany(companyId, status));
    }

    /** Uma das listas da tela (atrasadas, para hoje, próximas ou concluídas), com os contadores. */
    @GetMapping("/api/v1/companies/{companyId}/tasks/board")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<TaskBoardResponse> board(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @RequestParam TaskBucket bucket,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) TaskType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int pageSize,
            @AuthenticationPrincipal CurrentUser principal) {
        TaskBoardFilter filter = new TaskBoardFilter(mine ? principal.userId() : null, assigneeId, type);
        return ResponseEntity.ok(board.board(companyId, filter, bucket, Math.max(page, 0),
                Math.min(Math.max(pageSize, 1), 100)));
    }

    /** Visão do time. */
    @GetMapping("/api/v1/companies/{companyId}/tasks/summary")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<TaskSummaryResponse> summary(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(board.summary(companyId, allowed(principal, "omnichannel:read"),
                allowed(principal, "opportunity:read")));
    }

    /** Pessoas que podem receber uma atividade. */
    @GetMapping("/api/v1/companies/{companyId}/tasks/assignees")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<List<AgentOption>> assignees(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(board.assignees(companyId));
    }

    private static boolean allowed(CurrentUser principal, String permission) {
        return principal.permissions().contains(permission) || principal.roles().contains("CRM_ADMIN")
                || principal.roles().contains("SUPER_ADMIN");
    }

    @GetMapping("/api/v1/companies/{companyId}/tasks/due-today")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<List<TaskResponse>> listDueToday(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(taskUseCase.listDueToday(companyId));
    }

    @GetMapping("/api/v1/companies/{companyId}/opportunities/{opportunityId}/tasks")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<List<TaskResponse>> listByOpportunity(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @PathVariable UUID opportunityId) {
        return ResponseEntity.ok(taskUseCase.listByOpportunity(companyId, opportunityId));
    }

    @GetMapping("/api/v1/companies/{companyId}/tasks/{taskId}")
    @PreAuthorize("hasAuthority('task:read')")
    public ResponseEntity<TaskResponse> getById(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @PathVariable UUID taskId) {
        return ResponseEntity.ok(taskUseCase.getById(companyId, taskId));
    }

    @PutMapping("/api/v1/companies/{companyId}/tasks/{taskId}")
    @PreAuthorize("hasAuthority('task:update')")
    public ResponseEntity<TaskResponse> update(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @PathVariable UUID taskId,
            @Valid @RequestBody UpdateTaskRequest request) {
        board.checkLinks(companyId, taskId, request.assigneeId(), null);
        return ResponseEntity.ok(taskUseCase.update(companyId, taskId, request));
    }

    @PostMapping("/api/v1/companies/{companyId}/tasks/{taskId}/status/{status}")
    @PreAuthorize("hasAuthority('task:update')")
    public ResponseEntity<TaskResponse> changeStatus(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @PathVariable UUID taskId,
            @PathVariable TaskStatus status) {
        return ResponseEntity.ok(taskUseCase.changeStatus(companyId, taskId, status));
    }

    @DeleteMapping("/api/v1/companies/{companyId}/tasks/{taskId}")
    @PreAuthorize("hasAuthority('task:delete')")
    public ResponseEntity<Void> delete(
            @CurrentCompanyId("Você só pode acessar tarefas da sua própria empresa.") UUID companyId,
            @PathVariable UUID taskId) {
        taskUseCase.delete(companyId, taskId);
        return ResponseEntity.noContent().build();
    }
}