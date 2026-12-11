package com.becommerce.crm.sales.playbook.web;

import com.becommerce.crm.sales.playbook.application.dto.ChecklistRequest;
import com.becommerce.crm.sales.playbook.application.dto.Playbook;
import com.becommerce.crm.sales.playbook.application.dto.SalesGuide;
import com.becommerce.crm.sales.playbook.application.service.PlaybookService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import com.becommerce.crm.shared.security.filter.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Manual de vendas: todos leem; só quem edita o funil escreve. */
@RestController
@RequestMapping("/api/v1/companies/{companyId}")
public class PlaybookController {

    private static final String DENIED = "Você só pode acessar o manual da sua própria empresa.";

    private final PlaybookService service;

    public PlaybookController(PlaybookService service) {
        this.service = service;
    }

    @GetMapping("/pipelines/{pipelineId}/playbook")
    @PreAuthorize("hasAuthority('opportunity:read')")
    public Playbook find(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId) {
        return service.find(companyId, pipelineId);
    }

    @PutMapping("/pipelines/{pipelineId}/playbook")
    @PreAuthorize("hasAuthority('pipeline:update')")
    public Playbook save(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                         @Valid @RequestBody Playbook playbook, @AuthenticationPrincipal CurrentUser principal) {
        return service.save(companyId, pipelineId, playbook, principal.userId());
    }

    @GetMapping("/opportunities/{opportunityId}/playbook")
    @PreAuthorize("hasAuthority('opportunity:read')")
    public SalesGuide guide(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId) {
        return service.guide(companyId, opportunityId);
    }

    @PutMapping("/opportunities/{opportunityId}/checklist/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyAuthority('opportunity:update', 'opportunity:move')")
    public void check(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID opportunityId,
                      @PathVariable UUID itemId, @Valid @RequestBody ChecklistRequest request,
                      @AuthenticationPrincipal CurrentUser principal) {
        service.check(companyId, opportunityId, itemId, request.done(), principal.userId());
    }
}
