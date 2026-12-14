package com.becommerce.crm.sales.pipeline.web;

import com.becommerce.crm.sales.pipeline.application.dto.PipelineAutomation;
import com.becommerce.crm.sales.pipeline.application.service.PipelineAutomationService;
import com.becommerce.crm.shared.security.config.CurrentCompanyId;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/** Regras de movimentação automática do funil (agenda, orçamento e financeiro). */
@RestController
@RequestMapping("/api/v1/companies/{companyId}/pipelines/{pipelineId}/automation")
public class PipelineAutomationController {

    private static final String DENIED = "Você só pode acessar pipelines da sua própria empresa.";

    private final PipelineAutomationService service;

    public PipelineAutomationController(PipelineAutomationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('pipeline:update')")
    public PipelineAutomation get(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId) {
        return service.get(companyId, pipelineId);
    }

    @PutMapping
    @PreAuthorize("hasAuthority('pipeline:update')")
    public PipelineAutomation save(@CurrentCompanyId(DENIED) UUID companyId, @PathVariable UUID pipelineId,
                                   @RequestBody PipelineAutomation automation) {
        return service.save(companyId, pipelineId, automation);
    }
}
