package com.becommerce.crm.automation.workflow.web;

import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.automation.workflow.application.dto.CreateWorkflowRequest;
import com.becommerce.crm.automation.workflow.application.dto.DryRunRequest;
import com.becommerce.crm.automation.workflow.application.dto.DryRunResponse;
import com.becommerce.crm.automation.workflow.application.dto.UpdateWorkflowRequest;
import com.becommerce.crm.automation.workflow.application.dto.WorkflowExecutionResponse;
import com.becommerce.crm.automation.workflow.application.dto.WorkflowResponse;
import com.becommerce.crm.automation.workflow.application.dto.WorkflowRunDetailResponse;
import com.becommerce.crm.automation.workflow.application.dto.WorkflowRunResponse;
import com.becommerce.crm.automation.workflow.application.dto.WorkflowRunSummary;
import com.becommerce.crm.automation.workflow.application.port.input.WorkflowUseCase;
import com.becommerce.crm.automation.ai.application.email.AiEmailService;
import com.becommerce.crm.automation.workflow.application.service.WorkflowService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Workflows (Sprint 14). CRUD scoped à empresa ativa; ativação/desativação via
 * endpoints dedicados; histórico de execução (Item 7). Nenhuma lógica de
 * execução aqui — o executor roda automaticamente ao consumir eventos.
 */
@RestController
public class WorkflowController {

    private final WorkflowUseCase workflowUseCase;

    private final WorkflowService workflowService;

    public WorkflowController(WorkflowUseCase workflowUseCase, WorkflowService workflowService) {
        this.workflowUseCase = workflowUseCase;
        this.workflowService = workflowService;
    }

    @PostMapping("/api/v1/companies/{companyId}/workflows")
    @PreAuthorize("hasAuthority('workflow:create')")
    public ResponseEntity<WorkflowResponse> create(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @Valid @RequestBody CreateWorkflowRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(workflowUseCase.create(companyId, request));
    }

    @PostMapping("/api/v1/companies/{companyId}/workflows/email-preview")
    @PreAuthorize("hasAuthority('workflow:create')")
    public ResponseEntity<AiEmailService.Sample> emailPreview(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @RequestBody WorkflowService.EmailPreviewRequest request) {
        return ResponseEntity.ok(workflowService.emailPreview(companyId, request));
    }

    @GetMapping("/api/v1/companies/{companyId}/workflows")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<List<WorkflowResponse>> list(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(workflowUseCase.listByCompany(companyId));
    }

    @GetMapping("/api/v1/companies/{companyId}/workflows/{workflowId}")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<WorkflowResponse> getById(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId) {
        return ResponseEntity.ok(workflowUseCase.getById(companyId, workflowId));
    }

    @PutMapping("/api/v1/companies/{companyId}/workflows/{workflowId}")
    @PreAuthorize("hasAuthority('workflow:update')")
    public ResponseEntity<WorkflowResponse> update(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId,
            @Valid @RequestBody UpdateWorkflowRequest request) {
        return ResponseEntity.ok(workflowUseCase.update(companyId, workflowId, request));
    }

    @PostMapping("/api/v1/companies/{companyId}/workflows/{workflowId}/activate")
    @PreAuthorize("hasAuthority('workflow:update')")
    public ResponseEntity<WorkflowResponse> activate(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId) {
        return ResponseEntity.ok(workflowUseCase.activate(companyId, workflowId));
    }

    @PostMapping("/api/v1/companies/{companyId}/workflows/{workflowId}/deactivate")
    @PreAuthorize("hasAuthority('workflow:update')")
    public ResponseEntity<WorkflowResponse> deactivate(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId) {
        return ResponseEntity.ok(workflowUseCase.deactivate(companyId, workflowId));
    }

    @DeleteMapping("/api/v1/companies/{companyId}/workflows/{workflowId}")
    @PreAuthorize("hasAuthority('workflow:delete')")
    public ResponseEntity<Void> delete(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId) {
        workflowUseCase.delete(companyId, workflowId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/companies/{companyId}/workflows/{workflowId}/executions")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<List<WorkflowExecutionResponse>> executions(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId) {
        return ResponseEntity.ok(workflowUseCase.listExecutions(companyId, workflowId));
    }

    @GetMapping("/api/v1/companies/{companyId}/workflow-executions/recent")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<List<WorkflowExecutionResponse>> recentExecutions(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(workflowUseCase.listRecentExecutions(companyId));
    }

    @GetMapping("/api/v1/companies/{companyId}/workflows/{workflowId}/runs")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<PageResponse<WorkflowRunResponse>> runs(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ResponseEntity.ok(workflowUseCase.listRuns(companyId, workflowId, status, eventType,
                from, to, page, pageSize));
    }

    @GetMapping("/api/v1/companies/{companyId}/workflows/{workflowId}/runs/{runId}")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<WorkflowRunDetailResponse> runDetail(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId,
            @PathVariable UUID runId) {
        return ResponseEntity.ok(workflowUseCase.getRun(companyId, workflowId, runId));
    }

    @PostMapping("/api/v1/companies/{companyId}/workflows/{workflowId}/dry-run")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<DryRunResponse> dryRun(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId,
            @PathVariable UUID workflowId,
            @Valid @RequestBody DryRunRequest request) {
        return ResponseEntity.ok(workflowUseCase.dryRun(companyId, workflowId, request));
    }

    @GetMapping("/api/v1/companies/{companyId}/workflow-executions/summary")
    @PreAuthorize("hasAuthority('workflow:read')")
    public ResponseEntity<List<WorkflowRunSummary>> summary(
            @CurrentCompanyId("Você só pode gerenciar workflows da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(workflowUseCase.workflowSummaries(companyId));
    }
}