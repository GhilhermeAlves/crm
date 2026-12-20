package com.becommerce.crm.automation.campaign.web;

import com.becommerce.crm.automation.campaign.application.dto.AttachChannelRequest;
import com.becommerce.crm.automation.campaign.application.dto.CampaignMetricsResponse;
import com.becommerce.crm.automation.campaign.application.dto.CampaignResponse;
import com.becommerce.crm.automation.campaign.application.dto.CreateCampaignRequest;
import com.becommerce.crm.automation.campaign.application.dto.ExecutionResponse;
import com.becommerce.crm.automation.campaign.application.dto.ScheduleCampaignRequest;
import com.becommerce.crm.automation.campaign.application.dto.UpdateCampaignRequest;
import com.becommerce.crm.automation.campaign.application.port.input.CampaignUseCase;
import com.becommerce.crm.shared.application.dto.PageResponse;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Campanhas (Sprint 17). Acesso restrito à própria empresa; RLS FORCE (V056)
 * + checagem central de tenant (@CurrentCompanyId) + TenantContext garantem
 * isolamento multi-tenant.
 */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/campaigns")
public class CampaignController {

    private final CampaignUseCase campaignUseCase;

    public CampaignController(CampaignUseCase campaignUseCase) {
        this.campaignUseCase = campaignUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('campaign:read')")
    public ResponseEntity<PageResponse<CampaignResponse>> list(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String audienceType,
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ResponseEntity.ok(campaignUseCase.list(companyId, status, audienceType, name, page, pageSize));
    }

    @GetMapping("/metrics")
    @PreAuthorize("hasAuthority('campaign:read')")
    public ResponseEntity<CampaignMetricsResponse> metrics(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId) {
        return ResponseEntity.ok(campaignUseCase.getMetrics(companyId));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('campaign:create')")
    public ResponseEntity<CampaignResponse> create(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @Valid @RequestBody CreateCampaignRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        CampaignResponse response = campaignUseCase.create(companyId, request, principal.userId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{campaignId}")
    @PreAuthorize("hasAuthority('campaign:read')")
    public ResponseEntity<CampaignResponse> getById(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId) {
        return ResponseEntity.ok(campaignUseCase.getById(companyId, campaignId));
    }

    @PutMapping("/{campaignId}")
    @PreAuthorize("hasAuthority('campaign:update')")
    public ResponseEntity<CampaignResponse> update(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @Valid @RequestBody UpdateCampaignRequest request) {
        return ResponseEntity.ok(campaignUseCase.update(companyId, campaignId, request));
    }

    @DeleteMapping("/{campaignId}")
    @PreAuthorize("hasAuthority('campaign:delete')")
    public ResponseEntity<Void> delete(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId) {
        campaignUseCase.delete(companyId, campaignId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{campaignId}/channel")
    @PreAuthorize("hasAuthority('campaign:update')")
    public ResponseEntity<CampaignResponse> attachChannel(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @Valid @RequestBody AttachChannelRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(campaignUseCase.attachChannel(
                companyId, campaignId, request, principal.userId()));
    }

    @PostMapping("/{campaignId}/schedule")
    @PreAuthorize("hasAuthority('campaign:execute')")
    public ResponseEntity<CampaignResponse> schedule(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @Valid @RequestBody ScheduleCampaignRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(campaignUseCase.schedule(
                companyId, campaignId, request, principal.userId()));
    }

    @PostMapping("/{campaignId}/execute")
    @PreAuthorize("hasAuthority('campaign:execute')")
    public ResponseEntity<ExecutionResponse> executeNow(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(campaignUseCase.executeNow(companyId, campaignId, principal.userId()));
    }

    @PostMapping("/{campaignId}/email-preview")
    @PreAuthorize("hasAuthority('campaign:execute')")
    public ResponseEntity<java.util.List<com.becommerce.crm.automation.ai.application.email.AiEmailService.Sample>> emailPreview(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId) {
        return ResponseEntity.ok(campaignUseCase.emailPreview(companyId, campaignId));
    }

    @PostMapping("/{campaignId}/pause")
    @PreAuthorize("hasAuthority('campaign:execute')")
    public ResponseEntity<CampaignResponse> pause(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(campaignUseCase.pause(companyId, campaignId, principal.userId()));
    }

    @PostMapping("/{campaignId}/resume")
    @PreAuthorize("hasAuthority('campaign:execute')")
    public ResponseEntity<CampaignResponse> resume(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(campaignUseCase.resume(companyId, campaignId, principal.userId()));
    }

    @PostMapping("/{campaignId}/cancel")
    @PreAuthorize("hasAuthority('campaign:execute')")
    public ResponseEntity<CampaignResponse> cancel(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId,
            @AuthenticationPrincipal CurrentUser principal) {
        return ResponseEntity.ok(campaignUseCase.cancel(companyId, campaignId, principal.userId()));
    }

    @GetMapping("/{campaignId}/execution")
    @PreAuthorize("hasAuthority('campaign:view_metrics')")
    public ResponseEntity<ExecutionResponse> getExecution(
            @CurrentCompanyId("Você só pode acessar campanhas da sua própria empresa.") UUID companyId,
            @PathVariable UUID campaignId) {
        return ResponseEntity.ok(campaignUseCase.getExecution(companyId, campaignId));
    }
}
