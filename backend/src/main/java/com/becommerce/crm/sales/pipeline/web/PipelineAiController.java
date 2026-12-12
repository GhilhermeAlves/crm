package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.sales.pipeline.application.dto.NextStepSuggestion;
import com.becommerce.crm.sales.pipeline.application.dto.PipelineAiGuide;
import com.becommerce.crm.sales.pipeline.application.service.PipelineAiService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import com.becommerce.crm.sales.pipeline.application.service.PlaybookAiService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Léo do pipeline: documentação por pipeline e próximo passo de cada negócio. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}")
public class PipelineAiController {

    private static final String DENIED = "Você só pode acessar pipelines da sua própria empresa.";

    private final PipelineAiService service;
    private final PlaybookAiService playbookAi;

    public PipelineAiController(PipelineAiService service, PlaybookAiService playbookAi) {
        this.service = service;
        this.playbookAi = playbookAi;
    }

    @GetMapping("/pipelines/{pipelineId}/ai-guide")
    @PreAuthorize("hasAuthority('pipeline:view')")
    public PipelineAiGuide guide(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId) {
        return service.guide(companyId, pipelineId);
    }

    @PutMapping("/pipelines/{pipelineId}/ai-guide")
    @PreAuthorize("hasAuthority('pipeline:update')")
    public PipelineAiGuide saveGuide(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                                     @Valid @RequestBody PipelineAiGuide request,
                                     @AuthenticationPrincipal CurrentUser principal) {
        return service.saveGuide(companyId, pipelineId, request.content(), principal.userId());
    }

    @PostMapping("/pipelines/{pipelineId}/playbook/ai-draft")
    @PreAuthorize("hasAuthority('pipeline:update')")
    public PlaybookAiService.Draft playbookDraft(
            @CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
            @RequestBody PlaybookAiService.DraftRequest request,
            @AuthenticationPrincipal CurrentUser principal) {
        return playbookAi.draft(companyId, principal.userId(), pipelineId, request);
    }

    @PostMapping("/opportunities/{opportunityId}/next-step")
    @PreAuthorize("hasAuthority('opportunity:read')")
    public NextStepSuggestion nextStep(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId,
                                       @AuthenticationPrincipal CurrentUser principal) {
        return service.nextStep(companyId, principal.userId(), opportunityId,
                principal.permissions().contains("omnichannel:read") || principal.roles().contains("CRM_ADMIN")
                        || principal.roles().contains("SUPER_ADMIN"));
    }
}
