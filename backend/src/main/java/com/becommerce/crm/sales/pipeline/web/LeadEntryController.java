package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.sales.pipeline.application.dto.ConvertLeadRequest;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRule;
import com.becommerce.crm.sales.pipeline.application.dto.EntryRuleResponse;
import com.becommerce.crm.sales.pipeline.application.dto.NewLeadsResponse;
import com.becommerce.crm.sales.pipeline.application.dto.OpportunityResponse;
import com.becommerce.crm.sales.pipeline.application.service.LeadEntryService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Entrada automática e novos leads do funil. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/pipelines/{pipelineId}")
public class LeadEntryController {

    private static final String DENIED = "Você só pode acessar pipelines da sua própria empresa.";
    private static final int MAX_LEADS = 500;

    private final LeadEntryService service;

    public LeadEntryController(LeadEntryService service) {
        this.service = service;
    }

    @GetMapping("/entry-rules")
    @PreAuthorize("hasAuthority('pipeline:update')")
    public EntryRuleResponse rule(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId) {
        return service.rule(companyId, pipelineId);
    }

    @PutMapping("/entry-rules")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('pipeline:update')")
    public void saveRule(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                         @Valid @RequestBody EntryRule rule, @AuthenticationPrincipal CurrentUser principal) {
        service.saveRule(companyId, pipelineId, rule, principal.userId());
    }

    @GetMapping("/leads")
    @PreAuthorize("hasAuthority('lead:read')")
    public NewLeadsResponse leads(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                                  @RequestParam(defaultValue = "50") int limit) {
        return service.newLeads(companyId, pipelineId, Math.clamp(limit, 1, MAX_LEADS));
    }

    @PostMapping("/leads/{leadId}/convert")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('opportunity:create') and hasAuthority('lead:read')")
    public OpportunityResponse convert(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                                       @PathVariable UUID leadId, @Valid @RequestBody ConvertLeadRequest request,
                                       @AuthenticationPrincipal CurrentUser principal) {
        return service.convert(companyId, pipelineId, leadId, request, principal.userId());
    }
}
